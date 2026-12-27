package test.arryn.frontiermode.keeper.common;

import com.arryn.frontiermode.keeper.common.ChimeQueue;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The pings still to play are held by game time, and each is taken once. */
// see wiki frontiermode/architecture/keeper/defeat § The fall: burst and chime
class ChimeQueueTest {

    @Test
    void nothing_is_due_before_its_time() {
        ChimeQueue queue = new ChimeQueue();
        queue.queue(1, 2, 3, 115);

        assertTrue(queue.takeDue(114).isEmpty());
        assertEquals(1, queue.waiting());
    }

    @Test
    void a_ping_is_taken_at_its_tick_and_only_once() {
        ChimeQueue queue = new ChimeQueue();
        queue.queue(1, 2, 3, 115);

        List<ChimeQueue.Ping> due = queue.takeDue(115);
        assertEquals(List.of(new ChimeQueue.Ping(1, 2, 3, 115)), due);
        assertTrue(queue.takeDue(115).isEmpty());
        assertTrue(queue.takeDue(500).isEmpty());
        assertEquals(0, queue.waiting());
    }

    @Test
    void three_pings_come_out_as_their_ticks_arrive() {
        ChimeQueue queue = new ChimeQueue();
        queue.queue(0, 64, 0, 115);
        queue.queue(0, 64, 0, 129);
        queue.queue(0, 64, 0, 143);

        assertEquals(1, queue.takeDue(115).size());
        assertTrue(queue.takeDue(128).isEmpty());
        assertEquals(1, queue.takeDue(129).size());
        assertEquals(1, queue.takeDue(143).size());
        assertEquals(0, queue.waiting());
    }

    @Test
    void a_late_tick_takes_every_ping_it_missed_in_the_order_they_were_queued() {
        ChimeQueue queue = new ChimeQueue();
        queue.queue(1, 0, 0, 20);
        queue.queue(2, 0, 0, 10);
        queue.queue(3, 0, 0, 90);

        List<ChimeQueue.Ping> due = queue.takeDue(50);
        assertEquals(2, due.size());
        assertEquals(1.0, due.get(0).x());
        assertEquals(2.0, due.get(1).x());
        assertEquals(1, queue.waiting());
    }

    @Test
    void two_falls_at_two_places_keep_their_own_positions() {
        ChimeQueue queue = new ChimeQueue();
        queue.queue(10, 70, 10, 15);
        queue.queue(-40, 65, 300, 15);

        List<ChimeQueue.Ping> due = queue.takeDue(15);
        assertEquals(10.0, due.get(0).x());
        assertEquals(-40.0, due.get(1).x());
        assertEquals(300.0, due.get(1).z());
    }
}
