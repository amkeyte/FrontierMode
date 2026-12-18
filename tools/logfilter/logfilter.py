"""Makes a copy of a game log without the debug spam, so an agent reads less before it reads the part that matters.

    python tools/logfilter/logfilter.py LOG [LOG ...]           filter (this is the default command)
    python tools/logfilter/logfilter.py suggest LOG [-n 25]     what is still loud in LOG after the rules
    python tools/logfilter/logfilter.py list                    the rules, and what each one did in recent runs
    python tools/logfilter/logfilter.py add ID MATCH [options]  add a rule
    python tools/logfilter/logfilter.py disable|enable|remove ID

The rules live in rules.json beside this file and are shared by every agent. The numbers of each run (how many
records each rule removed) go to rules.stats.json, which stays on this machine, so `list` can show what a rule did
over the last runs and call it idle when it has stopped matching. The source log is never changed.

How a log is read
    A record is a header line, `[time] [thread/LEVEL] [logger/marker]: message`, plus the lines under it up to
    the next header (a stack trace, a printed report). Rules work on whole records, so a removed record takes its
    continuation lines with it and no orphan lines are left behind.

How a rule works
    id        short name, used by the commands and in the run numbers
    match     the text to find; a plain substring, or a regular expression with "regex": true
    field     where to look: header (the first line, the default), message, logger, thread, or record (every line)
    levels    the levels the rule may remove; the default is TRACE, DEBUG and INFO. WARN, ERROR and FATAL are never
              removed unless a rule names them, and a record with no level is only touched by "*"
    keep      true makes it a keep rule: a record it matches is never removed, whatever the others say
    enabled   false switches it off without losing it
    note      why the rule exists; write one, the next agent reads it
    The first matching removal rule gets the credit, so the order in rules.json matters. Keep rules are checked first.

The filtered file starts with `## logfilter` lines that say what was removed, so the reader knows it is a copy.
Options for filter: -o PATH (default <name>.filtered.log beside the log; - is stdout), --rules FILE,
--ignore ID (skip a rule for this run only, repeatable), --dry-run (count only: no file, nothing recorded).
A .gz log is read as it is, and - reads standard input.

Nothing outside the standard library is used.
"""
import argparse
import datetime
import gzip
import json
import os
import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
DEFAULT_RULES = HERE / "rules.json"
DEFAULT_LEVELS = ["TRACE", "DEBUG", "INFO"]
FIELDS = ("header", "message", "logger", "thread", "record")
HISTORY_LIMIT = 50      # runs kept in the stats file
IDLE_AFTER = 5          # a rule that removed nothing in this many runs in a row is called idle
MARK = "## logfilter"   # first characters of the lines this tool adds

HEADER = re.compile(
    r"^\[(?P<time>\d{1,2}[A-Za-z]{3}\d{4} [\d:.]+)\] "
    r"\[(?P<thread>[^\]]*?)/(?P<level>[A-Z]+)\] "
    r"\[(?P<logger>[^\]]*?)(?:/(?P<marker>[^\]]*))?\]: ?(?P<message>.*)$")


class Record:
    """One header line and the lines under it."""
    __slots__ = ("lines", "time", "thread", "level", "logger", "message")

    def __init__(self, line, match):
        self.lines = [line]
        self.time = self.thread = self.level = self.logger = self.message = None
        if match:
            self.time, self.thread, self.level = match["time"], match["thread"], match["level"]
            self.logger, self.message = match["logger"], match["message"]

    def text(self, field):
        if field == "header":
            return self.lines[0]
        if field == "record":
            return "\n".join(self.lines)
        return getattr(self, field)      # message, logger, thread: None when the header did not parse


class Rule:
    def __init__(self, d):
        self.id = d["id"]
        self.match = d["match"]
        self.regex = bool(d.get("regex", False))
        self.field = d.get("field", "header")
        self.levels = [x.upper() for x in d.get("levels", DEFAULT_LEVELS)]
        self.keep = bool(d.get("keep", False))
        self.enabled = bool(d.get("enabled", True))
        self.note = d.get("note", "")
        self.added = d.get("added", "")
        if self.field not in FIELDS:
            raise ValueError(f"rule {self.id}: field must be one of {', '.join(FIELDS)}")
        self.pattern = re.compile(self.match) if self.regex else None

    def applies(self, rec):
        if "*" not in self.levels and rec.level not in self.levels:
            return False
        text = rec.text(self.field)
        if text is None:
            return False
        return bool(self.pattern.search(text)) if self.pattern else self.match in text

    def to_dict(self):
        return {"id": self.id, "match": self.match, "regex": self.regex, "field": self.field,
                "levels": self.levels, "keep": self.keep, "enabled": self.enabled,
                "note": self.note, "added": self.added}


# ---------------------------------------------------------------- files

def load_rules(path):
    try:
        data = json.loads(Path(path).read_text(encoding="utf-8"))
    except FileNotFoundError:
        return []
    except json.JSONDecodeError as e:
        sys.exit(f"logfilter: {path} is not valid JSON ({e}). Fix it by hand or restore it from git.")
    rules, seen = [], set()
    for d in data.get("rules", []):
        try:
            rule = Rule(d)
        except (KeyError, ValueError, re.error) as e:
            sys.exit(f"logfilter: bad rule in {path}: {d} ({e!r})")
        if rule.id in seen:
            sys.exit(f"logfilter: two rules named {rule.id} in {path}")
        seen.add(rule.id)
        rules.append(rule)
    return rules


def save_rules(path, rules):
    data = {"about": "Rules for tools/logfilter/logfilter.py. See its --help. Edit by hand or with its add, "
                     "enable, disable and remove commands.",
            "rules": [r.to_dict() for r in rules]}
    Path(path).write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def stats_path(rules_path):
    p = Path(rules_path)
    return p.with_name(p.stem + ".stats.json")


def load_stats(rules_path):
    try:
        return json.loads(stats_path(rules_path).read_text(encoding="utf-8")).get("runs", [])
    except (FileNotFoundError, json.JSONDecodeError):
        return []


def record_run(rules_path, entry):
    """One entry per log: filtering the same log again (it grew, or a rule changed) replaces its entry."""
    runs = [r for r in load_stats(rules_path) if r.get("key") != entry["key"]]
    runs.append(entry)
    runs = runs[-HISTORY_LIMIT:]
    stats_path(rules_path).write_text(json.dumps({"runs": runs}, indent=1) + "\n", encoding="utf-8")


def open_text(path):
    if path == "-":
        return sys.stdin
    if str(path).endswith(".gz"):
        return gzip.open(path, "rt", encoding="utf-8", errors="replace")
    return open(path, "r", encoding="utf-8", errors="replace")


def read_records(path):
    records = []
    with open_text(path) as f:
        for raw in f:
            line = raw.rstrip("\r\n")
            if line.startswith(MARK):
                continue                 # a summary from an earlier pass over this file
            m = HEADER.match(line)
            if m or not records:
                records.append(Record(line, m))
            else:
                records[-1].lines.append(line)
    return records


# ---------------------------------------------------------------- filtering

def apply_rules(records, rules):
    """Returns the kept records, what each removal rule removed, and what each keep rule saved (in records)."""
    keeps = [r for r in rules if r.enabled and r.keep]
    drops = [r for r in rules if r.enabled and not r.keep]
    kept, removed, saved = [], {}, {}
    for rec in records:
        saver = next((r for r in keeps if r.applies(rec)), None)
        if saver:
            saved[saver.id] = saved.get(saver.id, 0) + 1
            kept.append(rec)
            continue
        dropper = next((r for r in drops if r.applies(rec)), None)
        if dropper:
            removed[dropper.id] = removed.get(dropper.id, 0) + 1
        else:
            kept.append(rec)
    return kept, removed, saved


def default_output(path):
    p = Path(path)
    name = p.name[:-3] if p.name.endswith(".gz") else p.name
    stem = name[:-4] if name.endswith(".log") else name
    return p.with_name(stem + ".filtered.log")


def summary_lines(source, records, kept, removed, saved, rules, ignored):
    notes = {r.id: r.note for r in rules}
    removed_total = sum(removed.values())
    lines_before = sum(len(r.lines) for r in records)
    lines_after = sum(len(r.lines) for r in kept)
    warn_plus = sum(1 for r in kept if r.level in ("WARN", "ERROR", "FATAL"))
    out = [f"{MARK}: {source}: kept {len(kept)} of {len(records)} records "
           f"({lines_after} of {lines_before} lines); removed {removed_total}. "
           f"{warn_plus} WARN/ERROR/FATAL records are all still here unless a rule names those levels."]
    for rid, n in sorted(removed.items(), key=lambda kv: -kv[1]):
        note = f"  ({notes[rid]})" if notes.get(rid) else ""
        out.append(f"{MARK}:   removed {n:>6}  {rid}{note}")
    for rid, n in sorted(saved.items(), key=lambda kv: -kv[1]):
        out.append(f"{MARK}:   protected {n:>5}  {rid}  (keep rule)")
    if ignored:
        out.append(f"{MARK}:   ignored for this run: {', '.join(sorted(ignored))}")
    out.append(f"{MARK}: this is a filtered copy. To see what else is loud: logfilter.py suggest <log>. "
               f"To change the rules: logfilter.py list | add | enable | disable | remove.")
    return out


def cmd_filter(args):
    rules = load_rules(args.rules)
    ignored = set(args.ignore or [])
    unknown = ignored - {r.id for r in rules}
    if unknown:
        sys.exit(f"logfilter: no rule named {', '.join(sorted(unknown))}; see: logfilter.py list")
    active = [r for r in rules if r.id not in ignored]
    if args.output and len(args.logs) > 1:
        sys.exit("logfilter: -o names one file, so it takes one log.")
    for log in args.logs:
        records = read_records(log)
        if not records:
            print(f"logfilter: {log} is empty", file=sys.stderr)
            continue
        kept, removed, saved = apply_rules(records, active)
        summary = summary_lines(Path(log).name if log != "-" else "stdin", records, kept, removed, saved,
                                rules, ignored)
        to_stdout = args.output == "-"
        info = sys.stderr if to_stdout else sys.stdout
        if args.dry_run:
            print("\n".join(summary), file=info)
            continue
        body = summary + [line for rec in kept for line in rec.lines]
        if to_stdout:
            sys.stdout.write("\n".join(body) + "\n")
        else:
            out = Path(args.output) if args.output else default_output(log)
            out.write_text("\n".join(body) + "\n", encoding="utf-8")
            print(f"{out}")
        print("\n".join(summary), file=info)
        if not args.no_stats:
            key = f"{Path(log).name if log != '-' else 'stdin'}|{records[0].time or records[0].lines[0][:40]}"
            record_run(args.rules, {
                "key": key, "source": str(log), "at": datetime.datetime.now().isoformat(timespec="seconds"),
                "records": len(records), "kept": len(kept), "removed": removed, "saved": saved})


# ---------------------------------------------------------------- suggest

NUMBER = re.compile(r"\d+(?:\.\d+)?")


def shape(rec):
    """Group key for a record: level, logger's last part and the first two words with numbers folded."""
    words = (rec.message or "").split()[:2]
    return (rec.level, (rec.logger or "").rsplit(".", 1)[-1], NUMBER.sub("#", " ".join(words)))


def cmd_suggest(args):
    rules = load_rules(args.rules)
    records = read_records(args.log)
    kept, removed, _ = apply_rules(records, rules)
    groups = {}
    for rec in kept:
        if rec.level is None or rec.level in ("WARN", "ERROR", "FATAL"):
            continue
        g = groups.setdefault(shape(rec), [0, rec.lines[0]])
        g[0] += 1
    ranked = sorted(groups.items(), key=lambda kv: -kv[1][0])[:args.n]
    print(f"{args.log}: {len(records)} records, {sum(removed.values())} already removed by the rules, "
          f"{len(kept)} left. Loudest below WARN that no rule removes (count, level, logger, first words):")
    for (level, logger, words), (n, sample) in ranked:
        print(f"{n:>7}  {level:<5} {logger:<22} {words}")
        print(f"         e.g. {sample[:150]}")
    print("Remove one with: logfilter.py add ID \"text\" --field message --levels DEBUG --note \"why\"")


# ---------------------------------------------------------------- rule commands

def cmd_list(args):
    rules = load_rules(args.rules)
    runs = load_stats(args.rules)
    print(f"{args.rules}: {len(rules)} rules, {len(runs)} runs on record (newest last: "
          f"{runs[-1]['source'] if runs else 'none'})")
    for r in rules:
        hits = [(run.get("saved") if r.keep else run.get("removed", {})).get(r.id, 0) for run in runs]
        state = "keep" if r.keep else "drop"
        if not r.enabled:
            state += " OFF"
        idle = r.enabled and len(hits) >= IDLE_AFTER and not any(hits[-IDLE_AFTER:])
        last = hits[-1] if hits else 0
        runs_hit = sum(1 for h in hits if h)
        flags = " IDLE" if idle else ""
        how = ("/" + r.match + "/") if r.regex else repr(r.match)
        print(f"{r.id:<24} {state:<9} {r.field:<8} {','.join(r.levels):<16} last {last:>6}  "
              f"total {sum(hits):>7}  ran in {runs_hit}/{len(hits)} runs{flags}")
        print(f"    match {how}" + (f"   -- {r.note}" if r.note else ""))
    if any(r.enabled and len(runs) >= IDLE_AFTER for r in rules):
        print(f"IDLE: removed nothing in the last {IDLE_AFTER} runs; remove it if the noise it matched is gone.")


def cmd_add(args):
    rules = load_rules(args.rules)
    if any(r.id == args.id for r in rules):
        sys.exit(f"logfilter: a rule named {args.id} exists; remove it first or pick another name.")
    levels = [x.strip().upper() for x in args.levels.split(",")] if args.levels else DEFAULT_LEVELS
    try:
        rule = Rule({"id": args.id, "match": args.match, "regex": args.regex, "field": args.field,
                     "levels": levels, "keep": args.keep, "enabled": not args.disabled,
                     "note": args.note or "", "added": datetime.date.today().isoformat()})
    except (ValueError, re.error) as e:
        sys.exit(f"logfilter: {e}")
    if not rule.note:
        print("logfilter: no --note given. Say why the rule exists; the next agent reads it.", file=sys.stderr)
    if {"WARN", "ERROR", "FATAL"} & set(levels) and not rule.keep:
        print("logfilter: this rule can remove WARN/ERROR/FATAL records.", file=sys.stderr)
    rules.append(rule)
    save_rules(args.rules, rules)
    print(f"added {args.id} ({len(rules)} rules)")


def cmd_toggle(args):
    rules = load_rules(args.rules)
    rule = next((r for r in rules if r.id == args.id), None)
    if rule is None:
        sys.exit(f"logfilter: no rule named {args.id}; see: logfilter.py list")
    if args.command == "remove":
        rules.remove(rule)
    else:
        rule.enabled = args.command == "enable"
    save_rules(args.rules, rules)
    print(f"{args.command}d {args.id}" if args.command != "remove" else f"removed {args.id}")


# ---------------------------------------------------------------- command line

COMMANDS = {"filter", "suggest", "list", "add", "enable", "disable", "remove"}


def build_parser():
    p = argparse.ArgumentParser(prog="logfilter.py", description=__doc__,
                                formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--rules", default=os.environ.get("LOGFILTER_RULES", str(DEFAULT_RULES)),
                   help="rules file (default rules.json beside this script, or $LOGFILTER_RULES)")
    sub = p.add_subparsers(dest="command", metavar="command")

    f = sub.add_parser("filter", help="write a filtered copy of each log (the default)")
    f.add_argument("logs", nargs="+", help="log files, .gz allowed, - for stdin")
    f.add_argument("-o", "--output", help="output file (one log only); - for stdout")
    f.add_argument("--ignore", action="append", metavar="ID", help="skip this rule for this run only")
    f.add_argument("--dry-run", action="store_true", help="print the summary only; write and record nothing")
    f.add_argument("--no-stats", action="store_true", help="do not record this run's numbers")
    f.set_defaults(func=cmd_filter)

    s = sub.add_parser("suggest", help="show what is still loud in a log after the rules")
    s.add_argument("log")
    s.add_argument("-n", type=int, default=25, help="how many groups to show")
    s.set_defaults(func=cmd_suggest)

    sub.add_parser("list", help="show the rules and what each did in recent runs").set_defaults(func=cmd_list)

    a = sub.add_parser("add", help="add a rule")
    a.add_argument("id")
    a.add_argument("match", help="text to find (a substring unless --regex)")
    a.add_argument("--regex", action="store_true")
    a.add_argument("--field", choices=FIELDS, default="header")
    a.add_argument("--levels", help="comma list, default TRACE,DEBUG,INFO; * is every level")
    a.add_argument("--keep", action="store_true", help="a keep rule: matching records are never removed")
    a.add_argument("--disabled", action="store_true", help="add it switched off")
    a.add_argument("--note", help="why the rule exists")
    a.set_defaults(func=cmd_add)

    for name in ("enable", "disable", "remove"):
        t = sub.add_parser(name, help=f"{name} a rule")
        t.add_argument("id")
        t.set_defaults(func=cmd_toggle)
    return p


def main(argv):
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8", errors="replace")
        sys.stderr.reconfigure(encoding="utf-8", errors="replace")
    if argv and argv[0] not in COMMANDS and argv[0] not in ("-h", "--help", "--rules"):
        argv = ["filter"] + argv
    elif argv[:1] == ["--rules"] and len(argv) > 2 and argv[2] not in COMMANDS:
        argv = argv[:2] + ["filter"] + argv[2:]
    args = build_parser().parse_args(argv)
    if not getattr(args, "func", None):
        build_parser().print_help()
        return 2
    args.func(args)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
