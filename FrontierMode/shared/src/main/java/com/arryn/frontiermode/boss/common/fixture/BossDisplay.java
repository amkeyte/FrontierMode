package com.arryn.frontiermode.boss.common.fixture;

import com.arryn.satchel.common.util.Ids;

/** Formats a boss record as text for command feedback. */
public final class BossDisplay {

    private BossDisplay() {
    }

    /**
     * The base header {@code /boss info} prints for each subject: what the base record itself knows. A kind's own facts
     * are its Info consumer's line, not this header's (the Keeper's {@code keeper:} line says its layer, border and
     * platform).
     *
     * @param listIndex the record's position in {@code BossFixture.all()} at the moment this is called -- the same
     *                  value a bare number selects by, so a record can be named with {@code /boss <cmd> <n>}. A change
     *                  to any record can renumber them.
     */
    // see wiki frontiermode/architecture/boss/presentation § Commands and the Info report
    public static String header(BossRecord r, int listIndex) {
        // A boss can wait a while for its position, so having none is an ordinary state to show.
        String posText = r.positioned()
                ? r.position().getX() + ", " + r.position().getY() + ", " + r.position().getZ()
                : "(pending -- still looking for a spot)";

        return "idx=" + listIndex
                + " | id=" + r.displayBossId()
                + " | kind=" + r.kind()
                + " | pos: " + posText
                + " | defeated=" + !r.alive()
                + " | spawned=" + r.materialized()
                + (r.materialized() ? " | entity=" + Ids.shortId(r.bossEntityId()) : "");
    }
}
