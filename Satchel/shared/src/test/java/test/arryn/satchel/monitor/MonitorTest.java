package test.arryn.satchel.monitor;

import com.arryn.satchel.common.monitor.ItemTotal;
import com.arryn.satchel.common.monitor.Monitor;
import com.arryn.satchel.common.monitor.MonitorItem;
import com.arryn.satchel.common.monitor.MonitorRules;
import com.arryn.satchel.common.monitor.TickNumbers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MonitorTest {

    private static final long MS = 1_000_000L;
    private static final long BUDGET = 50 * MS;

    private long now;
    private final List<String> lines = new ArrayList<>();
    private Monitor monitor;

    @BeforeEach
    void start() {
        monitor = new Monitor(() -> now, () -> 0, lines::add);
        monitor.tickStarted(BUDGET, 0, false);
    }

    private void spend(long millis) {
        now += millis * MS;
    }

    /** Ends the tick that is running and starts the next, so its numbers can be read. */
    private TickNumbers endTick() {
        monitor.tickStarted(BUDGET, 0, false);
        return monitor.lastTick();
    }

    private ItemTotal total(String name) {
        return monitor.window().topItems(Integer.MAX_VALUE).stream().filter(t -> t.name().equals(name)).findFirst()
                .orElseThrow();
    }

    @Test
    void every_moment_is_charged_once_to_the_innermost_item() {
        MonitorItem trinket = monitor.item(MonitorItem.Kind.SATCHEL, "example:patrol PatrolTrinket");
        MonitorItem event = monitor.item(MonitorItem.Kind.SATCHEL, "example:Hurt");
        monitor.open(trinket);
        spend(4);
        monitor.open(event);
        spend(3);
        monitor.close(event);
        spend(2);
        monitor.close(trinket);
        endTick();

        assertEquals(6 * MS, total("example:patrol PatrolTrinket").nanos());
        assertEquals(3 * MS, total("example:Hurt").nanos());
        assertEquals(9 * MS, monitor.lastTick().satchel());
    }

    @Test
    void a_tick_adds_up() {
        MonitorItem item = monitor.item(MonitorItem.Kind.SATCHEL, "example:a");
        monitor.pushSection("tick");
        spend(10);
        monitor.open(item);
        spend(5);
        monitor.close(item);
        monitor.popPushSection(MonitorRules.GAP_SECTION);
        spend(7);
        monitor.idleBegin();
        spend(20);
        monitor.idleEnd();
        monitor.popSection();
        TickNumbers n = endTick();

        assertEquals(5 * MS, n.satchel());
        assertEquals(10 * MS, n.game());
        assertEquals(7 * MS, n.between());
        assertEquals(20 * MS, n.idle());
        assertEquals(22 * MS, n.busy());
        assertEquals(n.busy() + n.idle(), n.satchel() + n.game() + n.between() + n.idle());
    }

    @Test
    void a_section_inside_an_item_stays_with_the_item() {
        MonitorItem trinket = monitor.item(MonitorItem.Kind.SATCHEL, "example:t");
        monitor.pushSection("tick");
        monitor.open(trinket);
        monitor.pushSection("chunkLoad");
        spend(8);
        monitor.popSection();
        monitor.close(trinket);
        spend(2);
        monitor.popSection();
        endTick();

        assertEquals(8 * MS, total("example:t").nanos());
        assertEquals(2 * MS, total("tick").nanos());
        assertTrue(monitor.window().topItems(100).stream().noneMatch(t -> t.name().contains("chunkLoad")));
    }

    @Test
    void a_section_is_named_by_its_path_and_counted_as_runs() {
        for (int i = 0; i < 3; i++) {
            monitor.pushSection("tick");
            monitor.pushSection("levels");
            monitor.pushSection("minecraft:overworld");
            spend(1);
            monitor.popSection();
            monitor.popSection();
            monitor.popSection();
        }
        endTick();

        assertEquals(3, total("tick > levels > minecraft:overworld").runs());
        assertEquals(3 * MS, total("tick > levels > minecraft:overworld").nanos());
    }

    @Test
    void a_count_goes_to_the_innermost_item_and_outside_any_is_dropped() {
        MonitorItem item = monitor.item(MonitorItem.Kind.SATCHEL, "example:t");
        monitor.count(MonitorItem.Count.CHUNK_LOOKUPS, 99);
        monitor.open(item);
        monitor.count(MonitorItem.Count.CHUNK_LOOKUPS, 5);
        monitor.count(MonitorItem.Count.LOOKUP_MISSES, 2);
        monitor.count(MonitorItem.Count.AREA_SEARCHES, 1);
        monitor.close(item);
        endTick();

        ItemTotal t = total("example:t");
        assertEquals(5, t.chunkLookups());
        assertEquals(2, t.lookupMisses());
        assertEquals(1, t.areaSearches());
    }

    @Test
    void a_module_count_lands_on_its_name_whether_or_not_the_item_is_open() {
        MonitorItem item = monitor.item(MonitorItem.Kind.MEASURE, "example:site search");
        monitor.open(item);
        spend(3);
        monitor.close(item);
        monitor.countOn(item, 20);
        endTick();

        assertEquals(20, total("example:site search").counted());
        assertEquals(1, total("example:site search").runs());
    }

    @Test
    void a_hold_of_a_tenth_of_a_millisecond_is_a_wait_on_the_innermost_item() {
        MonitorItem item = monitor.item(MonitorItem.Kind.SATCHEL, "example:t");
        monitor.pushSection("tick");
        monitor.open(item);
        monitor.holdBegin();
        now += MonitorRules.WAIT_MIN_NANOS - 1;
        monitor.holdEnd();
        monitor.holdBegin();
        spend(6);
        monitor.holdEnd();
        monitor.close(item);
        monitor.popSection();
        endTick();

        ItemTotal t = total("example:t");
        assertEquals(1, t.waits());
        assertEquals(6 * MS, t.waitNanos());
        assertTrue(t.nanos() >= t.waitNanos());
    }

    @Test
    void a_hold_after_the_tick_is_not_a_wait_and_sleeping_there_is_idle() {
        monitor.pushSection("tick");
        monitor.popPushSection(MonitorRules.GAP_SECTION);
        monitor.holdBegin();
        monitor.idleBegin();
        spend(30);
        monitor.idleEnd();
        monitor.holdEnd();
        monitor.popSection();
        TickNumbers n = endTick();

        assertEquals(30 * MS, n.idle());
        assertEquals(0, n.busy());
        assertTrue(monitor.window().topItems(100).stream().allMatch(t -> t.waits() == 0));
    }

    @Test
    void idle_time_is_not_the_time_of_the_game_section_it_slept_in() {
        monitor.pushSection("tick");
        spend(5);
        monitor.popPushSection(MonitorRules.GAP_SECTION);
        spend(2);
        monitor.idleBegin();
        spend(30);
        monitor.idleEnd();
        spend(1);
        monitor.popSection();
        TickNumbers n = endTick();

        assertEquals(30 * MS, n.idle());
        assertEquals(3 * MS, total(MonitorRules.GAP_SECTION).nanos());
    }

    @Test
    void a_sleep_still_running_when_the_next_tick_starts_is_idle_and_not_the_sections_time() {
        monitor.pushSection("tick");
        monitor.popPushSection(MonitorRules.GAP_SECTION);
        monitor.idleBegin();
        spend(30);
        TickNumbers n = endTick();

        assertEquals(30 * MS, n.idle());
        assertEquals(0, total(MonitorRules.GAP_SECTION).nanos());
    }

    @Test
    void sleeping_inside_a_tick_is_part_of_the_wait_and_not_idle() {
        MonitorItem item = monitor.item(MonitorItem.Kind.SATCHEL, "example:t");
        monitor.pushSection("tick");
        monitor.open(item);
        monitor.holdBegin();
        monitor.idleBegin();
        spend(9);
        monitor.idleEnd();
        monitor.holdEnd();
        monitor.close(item);
        monitor.popSection();
        TickNumbers n = endTick();

        assertEquals(0, n.idle());
        assertEquals(9 * MS, n.busy());
    }

    @Test
    void closing_an_item_closes_what_was_left_open_inside_it() {
        MonitorItem outer = monitor.item(MonitorItem.Kind.SATCHEL, "example:outer");
        MonitorItem inner = monitor.item(MonitorItem.Kind.SATCHEL, "example:inner");
        monitor.open(outer);
        monitor.open(inner);
        spend(2);
        monitor.close(outer);

        assertThrows(IllegalStateException.class, () -> monitor.close(inner));
        endTick();
        assertEquals(2 * MS, total("example:inner").nanos());
    }

    @Test
    void an_item_closed_that_was_never_opened_throws() {
        MonitorItem item = monitor.item(MonitorItem.Kind.SATCHEL, "example:t");
        assertThrows(IllegalStateException.class, () -> monitor.close(item));
    }

    @Test
    void whatever_is_open_when_the_next_tick_starts_is_closed() {
        MonitorItem item = monitor.item(MonitorItem.Kind.SATCHEL, "example:t");
        monitor.pushSection("tick");
        monitor.open(item);
        spend(4);
        TickNumbers n = endTick();

        assertEquals(4 * MS, n.satchel());
        MonitorItem again = monitor.item(MonitorItem.Kind.SATCHEL, "example:u");
        monitor.open(again);
        monitor.close(again);
    }

    @Test
    void nothing_happens_before_the_first_tick_or_on_another_thread() throws InterruptedException {
        Monitor fresh = new Monitor(() -> now, () -> 0, lines::add);
        MonitorItem item = fresh.item(MonitorItem.Kind.SATCHEL, "example:t");
        fresh.open(item);
        fresh.close(item);
        assertNull(fresh.lastTick());

        Throwable[] failure = new Throwable[1];
        Thread other = new Thread(() -> {
            try {
                MonitorItem mine = monitor.item(MonitorItem.Kind.SATCHEL, "example:other");
                monitor.open(mine);
                monitor.close(mine);
                monitor.holdBegin();
                monitor.holdEnd();
                monitor.tickStarted(BUDGET, 0, false);
            } catch (Throwable t) {
                failure[0] = t;
            }
        });
        other.start();
        other.join();
        assertNull(failure[0]);
        assertNull(monitor.lastTick());
    }

    /** Runs {@code work} on a new thread, as a second single-player world's server thread, and rethrows its failure. */
    private static void onNewThread(Runnable work) throws InterruptedException {
        Throwable[] failure = new Throwable[1];
        Thread thread = new Thread(() -> {
            try {
                work.run();
            } catch (Throwable t) {
                failure[0] = t;
            }
        });
        thread.start();
        thread.join();
        assertNull(failure[0]);
    }

    @Test
    void after_a_stop_the_next_tick_on_a_new_thread_is_watched() throws InterruptedException {
        MonitorItem item = monitor.item(MonitorItem.Kind.SATCHEL, "example:t");
        monitor.open(item);
        spend(5);
        monitor.stopped();
        assertNull(monitor.lastTick(), "the tick that was running when the server stopped is dropped");

        onNewThread(() -> {
            monitor.tickStarted(BUDGET, 0, false);
            monitor.open(item);
            spend(3);
            monitor.close(item);
            monitor.countOn(item, 2);
            spend(1);
            monitor.tickStarted(BUDGET, 0, false);
        });

        TickNumbers tick = monitor.lastTick();
        assertNotNull(tick, "the new thread's tick was recorded");
        assertEquals(3 * MS, tick.satchel());
        ItemTotal t = total("example:t");
        assertEquals(1, t.runs());
        assertEquals(3 * MS, t.nanos());
        assertEquals(2, t.counted());
        assertTrue(!monitor.isOwnThread(), "the test's own thread is no longer the one watched");
    }

    @Test
    void without_a_stop_a_new_thread_is_ignored_and_a_stop_on_it_changes_nothing() throws InterruptedException {
        onNewThread(() -> {
            monitor.stopped();
            monitor.tickStarted(BUDGET, 0, false);
        });
        assertNull(monitor.lastTick());
        assertTrue(monitor.isOwnThread());
        assertNotNull(endTick());
    }

    @Test
    void a_slow_tick_writes_one_line_and_the_next_says_how_many_had_none() {
        MonitorItem item = monitor.item(MonitorItem.Kind.SATCHEL, "example:patrol PatrolTrinket");
        monitor.gauge("chunks on order", () -> 8);
        for (int tick = 0; tick < 103; tick++) {
            monitor.open(item);
            monitor.count(MonitorItem.Count.CHUNK_LOOKUPS, 3100);
            spend(60);
            monitor.close(item);
            endTick();
        }

        assertEquals(2, lines.size());
        assertTrue(lines.get(0).startsWith("[Monitor] slowTick(): busy 60 ms, behind 0 | between ticks 0, game 0, "
                + "Satchel 60 | 8 chunks on order\n  example:patrol PatrolTrinket 60 ms, 1 run, 3100 chunk lookups"),
                lines.get(0));
        assertTrue(lines.get(1).contains("99 slow ticks since the last line had none"), lines.get(1));
    }

    @Test
    void a_tick_inside_its_budget_is_not_slow_and_a_sprint_never_is() {
        MonitorItem item = monitor.item(MonitorItem.Kind.SATCHEL, "example:t");
        monitor.open(item);
        spend(50);
        monitor.close(item);
        endTick();
        assertTrue(lines.isEmpty());

        monitor.open(item);
        spend(500);
        monitor.close(item);
        monitor.tickStarted(0, 12 * MS, true);
        assertTrue(lines.isEmpty());
        assertEquals(0, monitor.lastTick().behind());
        assertTrue(monitor.lastTick().sprinting());
    }

    @Test
    void the_line_budget_decides_what_is_slow() {
        MonitorItem item = monitor.item(MonitorItem.Kind.SATCHEL, "example:t");
        monitor.open(item);
        spend(60);
        monitor.close(item);
        monitor.tickStarted(100 * MS, 0, false);
        assertTrue(lines.isEmpty());
    }

    @Test
    void behind_is_what_the_caller_reports() {
        spend(1);
        monitor.tickStarted(BUDGET, 33 * MS, false);
        assertEquals(33 * MS, monitor.lastTick().behind());
    }

    @Test
    void the_window_keeps_the_last_twelve_hundred_ticks() {
        MonitorItem early = monitor.item(MonitorItem.Kind.SATCHEL, "example:early");
        monitor.open(early);
        spend(1);
        monitor.close(early);
        endTick();
        for (int tick = 0; tick < MonitorRules.MINUTE_TICKS; tick++) {
            spend(1);
            endTick();
        }

        assertTrue(monitor.window().topItems(100).stream().noneMatch(t -> t.name().equals("example:early")));
        assertEquals(MonitorRules.MINUTE_TICKS - MonitorRules.PART_TICKS + 1, monitor.window().summary().ticks());
    }

    @Test
    void a_minute_line_is_written_every_twelve_hundred_ticks() {
        for (int tick = 0; tick < 2 * MonitorRules.MINUTE_TICKS; tick++) {
            spend(1);
            endTick();
        }
        List<String> minutes = lines.stream().filter(l -> l.startsWith("[Monitor] minute()")).toList();
        assertEquals(2, minutes.size());
        assertTrue(minutes.get(1).startsWith("[Monitor] minute(): 1200 ticks, 0 slow"), minutes.get(1));
    }

    @Test
    void names_past_the_cap_share_one_item() {
        MonitorItem last = null;
        for (int i = 0; i < MonitorRules.MAX_ITEMS + 10; i++) last = monitor.item(MonitorItem.Kind.MEASURE, "example:n" + i);
        assertEquals(MonitorRules.OTHER, last.name());
        assertEquals(last, monitor.item(MonitorItem.Kind.MEASURE, "example:another"));
    }

    @Test
    void a_report_lists_the_items_the_most_expensive_first() {
        MonitorItem cheap = monitor.item(MonitorItem.Kind.SATCHEL, "example:cheap");
        MonitorItem dear = monitor.item(MonitorItem.Kind.SATCHEL, "example:dear");
        monitor.open(cheap);
        spend(1);
        monitor.close(cheap);
        monitor.open(dear);
        spend(9);
        monitor.close(dear);
        endTick();

        List<String> report = monitor.report(false);
        assertEquals("Last 1 ticks, 0 slow, memory cleanup 0 ms", report.get(0));
        int dearAt = report.indexOf("  example:dear 9 ms, 1 run");
        int cheapAt = report.indexOf("  example:cheap 1 ms, 1 run");
        assertTrue(dearAt > 0 && cheapAt > dearAt, report.toString());
        assertNotNull(monitor.report(true));
    }
}
