package com.arryn.satchel.common.tracking;

import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.config.SatchelConfig;
import com.arryn.satchel.common.jig.config.JigPolicies;
import com.arryn.satchel.common.jig.guts.LogicalSide;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.guts.ScopeInfoImpl;
import com.arryn.satchel.common.monitor.ItemTotal;
import com.arryn.satchel.common.monitor.Measure;
import com.arryn.satchel.common.monitor.Monitor;
import com.arryn.satchel.common.monitor.MonitorHook;
import com.arryn.satchel.common.trinket.Order;

import java.util.List;

/**
 * The monitor's probe, see {@link SatchelHealth}: its hooks say nothing when they are not attached, so a probe asks, over
 * the first {@value #CHECK_AT} ticks, whether the monitor was told what it should have been. On both sides a
 * {@link Measure} run from the probe's own Trinket has an item of its own, its count arrived and its answer came back
 * unchanged. On the server the monitor was also told of the game's section {@code levels}, of a chunk lookup and of
 * each tick's end, a tick had idle time or a wait, and the probe's Trinket has one run for each tick. Nothing is
 * checked while the monitor is switched off.
 */
@MonitorHook(why = "reads the monitor's window to check that its hooks were told what they should have been")
final class MonitorHealthCheck {

    private MonitorHealthCheck() {}

    private static final String MODULE = "satchel_health";

    private static final int CHECK_AT = 200;

    private static final Measure MEASURED = Measure.named("satchel_health:monitor probe");

    static void register() {
        Satchel.contributeLevelTrinket(MODULE, JigPolicies.SideApplicability.BOTH, Order.NORMAL,
                Probe.class, Probe::new);
    }

    private static void violation(String message) {
        SatchelHealth.violation("[SatchelHealth] VIOLATION: Monitor " + message);
    }

    /** On each side's level host. */
    static final class Probe extends HostProbe {

        private int ticks;
        private boolean done;
        private int answer;

        Probe() {
            super("MonitorProbe", JigPolicies.SideApplicability.BOTH);
        }

        @Override
        public void onTickAfter(ScopeInfo info) {
            super.onTickAfter(info);
            if (done) return;
            if (!SatchelConfig.MONITOR_ENABLED.get()) {
                done = true;
                SatchelHealth.logOnce("monitor:off:" + side(),
                        "[SatchelHealth] Monitor probe: skipped on the " + side() + ", the monitor is switched off");
                return;
            }
            if (++ticks == 1) {
                answer = MEASURED.get(() -> 42);
                MEASURED.count(3);
            }
            if (ticks < CHECK_AT) return;

            done = true;
            var jigInfo = ScopeInfoImpl.of(info).jigInfo();
            check(jigInfo.foundation().monitor(), jigInfo.key.name + " " + Monitor.nameOf(Probe.class));
        }

        private void check(Monitor monitor, String ownItem) {
            LogicalSide side = side();
            List<ItemTotal> items = monitor.window().topItems(Integer.MAX_VALUE);

            if (answer != 42) violation("a Measure on the " + side + " gave " + answer + " where its work answered 42");
            ItemTotal measured = find(items, "satchel_health:monitor probe");
            if (measured == null || measured.runs() < 1 || measured.counted() < 3) {
                violation("a Measure run from the probe on the " + side + " has no item with its run and its count of 3: "
                        + measured);
            }

            boolean ok = measured != null && measured.counted() >= 3 && answer == 42;
            if (side == LogicalSide.SERVER) ok &= checkServer(monitor, items, ownItem);
            if (ok) {
                SatchelHealth.logOnce("monitor:" + side, "[SatchelHealth] Monitor probe: the " + side
                        + " monitor was told what it should have been in " + CHECK_AT + " ticks");
            }
        }

        private boolean checkServer(Monitor monitor, List<ItemTotal> items, String ownItem) {
            boolean ok = true;
            if (items.stream().noneMatch(t -> t.name().equals("levels") || t.name().endsWith(" > levels"))) {
                violation("was not told of the game's section levels in " + CHECK_AT + " server ticks");
                ok = false;
            }
            if (items.stream().mapToLong(ItemTotal::chunkLookups).sum() < 1) {
                violation("was not told of a chunk lookup in " + CHECK_AT + " server ticks");
                ok = false;
            }
            int ended = monitor.window().summary().ticks();
            if (ended < CHECK_AT - 5) {
                violation("was told of the end of " + ended + " ticks in " + CHECK_AT + " server ticks");
                ok = false;
            }
            boolean sawIdleOrWait = monitor.window().summary().worst()[3] > 0
                    || items.stream().anyMatch(t -> t.waits() > 0);
            if (!sawIdleOrWait) {
                violation("was told of no idle time and no wait in " + CHECK_AT + " server ticks");
                ok = false;
            }
            ItemTotal own = find(items, ownItem);
            if (own == null || own.runs() < CHECK_AT) {
                violation("the probe's own Trinket has fewer runs than ticks: " + own);
                ok = false;
            }
            return ok;
        }

        private static ItemTotal find(List<ItemTotal> items, String name) {
            for (ItemTotal item : items) if (item.name().equals(name)) return item;
            return null;
        }
    }
}
