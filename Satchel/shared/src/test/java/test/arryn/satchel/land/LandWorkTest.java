package test.arryn.satchel.land;

import com.arryn.satchel.common.land.LandGround;
import com.arryn.satchel.common.land.LandProgress;
import com.arryn.satchel.common.land.LandRequest;
import com.arryn.satchel.common.land.LandRequest.State;
import com.arryn.satchel.common.land.LandWork;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LandWorkTest {

    /** A game that builds what is ordered when told to, and answers reads at once unless they are held. */
    private static final class Ground implements LandGround {
        private final Set<Long> saved = new HashSet<>();
        private final Set<Long> loaded = new HashSet<>();
        private final Set<Long> onOrder = new HashSet<>();
        private final List<Long> ordered = new ArrayList<>();
        private final Deque<CompletableFuture<Boolean>> held = new ArrayDeque<>();
        private boolean holdReads;
        private int reads;

        @Override
        public String name() {
            return "test:ground";
        }

        @Override
        public boolean isLoaded(long chunk) {
            return loaded.contains(chunk);
        }

        @Override
        public void order(long chunk) {
            assertTrue(onOrder.add(chunk), "ordered twice");
            ordered.add(chunk);
        }

        @Override
        public void release(long chunk) {
            assertTrue(onOrder.remove(chunk), "released without an order");
            if (loaded.remove(chunk)) saved.add(chunk);
        }

        @Override
        public CompletableFuture<Boolean> isSaved(long chunk) {
            reads++;
            if (!holdReads) return CompletableFuture.completedFuture(saved.contains(chunk));
            CompletableFuture<Boolean> read = new CompletableFuture<>();
            held.add(read);
            return read;
        }

        private void build() {
            loaded.addAll(onOrder);
        }
    }

    private static final int MAX = 8;
    private static final long TICK = 50_000_000L;

    private final Ground ground = new Ground();
    private final List<String> heard = new ArrayList<>();
    private final LandWork work = new LandWork(this::hear);
    private LandRequest first;
    private Runnable onNextEvent;
    private long now;

    private void hear(LandProgress progress) {
        heard.add((progress.request() == first ? "first " : "other ") + progress.request().state());
        Runnable then = onNextEvent;
        onNextEvent = null;
        if (then != null) then.run();
    }

    private static List<ChunkPos> row(int from, int count) {
        return IntStream.range(from, from + count).mapToObj(x -> new ChunkPos(x, 0)).toList();
    }

    private static List<Long> packed(List<ChunkPos> chunks) {
        return chunks.stream().map(ChunkPos::toLong).toList();
    }

    private LandRequest ask(List<ChunkPos> chunks) {
        LandRequest request = work.request(ground, chunks, true);
        if (first == null) first = request;
        return request;
    }

    private void tick(int maximum) {
        work.tick(now += TICK, 40, maximum);
    }

    /** Until the check is over and the first order is out, with nothing built yet. */
    private void toFirstOrder() {
        tick(MAX);
        tick(MAX);
        assertEquals(1, ground.onOrder.size());
    }

    /** Ticks on which the game builds everything on order in between. */
    private void run(int ticks) {
        for (int i = 0; i < ticks; i++) {
            tick(MAX);
            ground.build();
        }
    }

    @Test
    void fresh_land_is_ordered_in_list_order_built_and_let_go() {
        List<ChunkPos> chunks = row(0, 30);
        LandRequest request = ask(chunks);
        assertEquals(State.CHECKING, request.state());
        assertTrue(heard.isEmpty());

        run(60);
        assertEquals(State.DONE, request.state());
        assertEquals(30, request.done());
        assertEquals(packed(chunks), ground.ordered);
        assertTrue(ground.onOrder.isEmpty());
        assertEquals(List.of("first BUILDING", "first DONE"), heard);
    }

    @Test
    void land_that_is_saved_or_loaded_is_done_without_an_order() {
        ground.saved.addAll(packed(row(0, 5)));
        ground.loaded.addAll(packed(row(5, 5)));
        LandRequest request = ask(row(0, 10));
        run(3);
        assertEquals(State.DONE, request.state());
        assertTrue(ground.ordered.isEmpty());
        assertEquals(List.of("first DONE"), heard);
    }

    @Test
    void only_what_is_missing_is_ordered() {
        ground.saved.addAll(packed(row(0, 7)));
        LandRequest request = ask(row(0, 10));
        run(2);
        assertEquals(State.BUILDING, request.state());
        assertTrue(request.done() >= 7);
        run(10);
        assertEquals(State.DONE, request.state());
        assertEquals(packed(row(7, 3)), ground.ordered);
    }

    @Test
    void an_empty_list_is_done_and_says_so_on_a_tick() {
        LandRequest request = ask(List.of());
        assertEquals(State.DONE, request.state());
        assertTrue(heard.isEmpty());
        run(2);
        assertEquals(List.of("first DONE"), heard);
    }

    @Test
    void a_chunk_listed_twice_counts_once() {
        LandRequest request = ask(List.of(new ChunkPos(1, 1), new ChunkPos(2, 2), new ChunkPos(1, 1)));
        assertEquals(2, request.total());
        run(10);
        assertEquals(State.DONE, request.state());
        assertEquals(2, ground.ordered.size());
    }

    @Test
    void the_second_time_the_notes_answer() {
        ask(row(0, 10));
        run(30);
        int reads = ground.reads;
        ground.saved.clear();

        LandRequest again = ask(row(0, 10));
        tick(MAX);
        assertEquals(State.DONE, again.state());
        assertEquals(reads, ground.reads);
    }

    @Test
    void reads_go_one_at_a_time_and_a_failed_one_is_not_built() {
        ground.holdReads = true;
        LandRequest request = ask(row(0, 3));
        tick(MAX);
        assertEquals(1, ground.held.size());
        ground.held.remove().complete(true);
        assertEquals(1, ground.held.size());
        ground.held.remove().completeExceptionally(new IllegalStateException("no such region"));
        assertEquals(1, ground.held.size());
        tick(MAX);
        assertEquals(State.CHECKING, request.state());
        assertTrue(ground.ordered.isEmpty());

        ground.held.remove().complete(true);
        tick(MAX);
        assertEquals(State.BUILDING, request.state());
        assertEquals(packed(row(1, 1)), ground.ordered);
        assertEquals(2, request.done());
    }

    @Test
    void the_request_with_the_fewest_left_is_checked_first() {
        ground.saved.addAll(packed(row(0, 5010)));
        LandRequest large = ask(row(0, 5000));
        LandRequest small = ask(row(5000, 10));
        tick(MAX);
        tick(MAX);
        assertEquals(State.DONE, small.state());
        assertEquals(State.CHECKING, large.state());
    }

    @Test
    void a_tick_looks_into_only_so_many_chunks() {
        ask(row(0, 5000));
        for (ChunkPos pos : row(0, 5000)) ground.loaded.add(pos.toLong());
        tick(MAX);
        assertEquals(1024, first.done());
        tick(MAX);
        assertEquals(2048, first.done());
    }

    @Test
    void a_chunk_two_requests_need_is_ordered_once_and_counts_for_both() {
        LandRequest one = ask(row(0, 10));
        LandRequest two = ask(row(5, 10));
        run(60);
        assertEquals(State.DONE, one.state());
        assertEquals(State.DONE, two.state());
        assertEquals(15, ground.ordered.size());
    }

    @Test
    void cancelling_lets_go_only_of_what_nobody_else_needs() {
        LandRequest one = ask(row(0, 1));
        LandRequest two = ask(row(0, 1));
        toFirstOrder();

        assertEquals(State.CANCELLED, one.cancel());
        assertEquals(1, ground.onOrder.size());
        assertEquals(State.CANCELLED, two.cancel());
        assertTrue(ground.onOrder.isEmpty());

        run(5);
        assertEquals(1, ground.ordered.size());
        assertEquals(List.of("first CANCELLED", "other CANCELLED"), heard.subList(heard.size() - 2, heard.size()));
    }

    @Test
    void a_request_that_is_over_stays_as_it_is() {
        LandRequest done = ask(List.of());
        assertEquals(State.DONE, done.cancel());
        assertEquals(State.DONE, done.pause());
        LandRequest cancelled = ask(row(0, 3));
        cancelled.cancel();
        assertEquals(State.CANCELLED, cancelled.resume());
        assertEquals(State.CANCELLED, cancelled.pause());
    }

    @Test
    void a_pause_finishes_what_is_on_order_and_resuming_carries_on() {
        LandRequest request = ask(row(0, 10));
        toFirstOrder();
        assertEquals(State.PAUSED, request.pause());
        run(50);
        assertEquals(1, ground.ordered.size());
        assertEquals(1, request.done());
        assertTrue(ground.onOrder.isEmpty());

        assertEquals(State.BUILDING, request.resume());
        run(50);
        assertEquals(State.DONE, request.state());
        assertEquals(packed(row(0, 10)), ground.ordered);
        assertEquals(List.of("first BUILDING", "first PAUSED", "first BUILDING", "first DONE"), heard);
    }

    @Test
    void a_paused_check_waits_too() {
        ground.holdReads = true;
        LandRequest request = ask(row(0, 2));
        tick(MAX);
        request.pause();
        ground.held.remove().complete(false);
        ground.held.remove().complete(false);
        run(5);
        assertEquals(State.PAUSED, request.state());
        assertTrue(ground.ordered.isEmpty());
        assertEquals(State.BUILDING, request.resume());
    }

    @Test
    void a_small_request_does_not_wait_for_a_large_one() {
        LandRequest large = ask(row(0, 2000));
        run(20);
        LandRequest small = ask(row(5000, 5));
        run(20);
        assertEquals(State.DONE, small.state());
        assertEquals(State.BUILDING, large.state());
    }

    @Test
    void a_maximum_of_zero_places_no_order() {
        LandRequest request = ask(row(0, 5));
        for (int i = 0; i < 50; i++) tick(0);
        assertEquals(State.BUILDING, request.state());
        assertTrue(ground.ordered.isEmpty());
        run(30);
        assertEquals(State.DONE, request.state());
    }

    @Test
    void progress_is_posted_every_hundred_ticks_while_it_builds() {
        ask(row(0, 5));
        for (int i = 0; i < 350; i++) tick(MAX);
        assertEquals(List.of("first BUILDING", "first BUILDING", "first BUILDING", "first BUILDING"), heard);
    }

    @Test
    void an_estimate_comes_with_the_first_chunks_and_goes_with_the_request() {
        LandRequest request = ask(row(0, 100));
        assertEquals(Optional.empty(), request.estimate());
        run(40);
        assertTrue(request.estimate().isPresent());
        request.pause();
        assertEquals(Optional.empty(), request.estimate());
        request.cancel();
        assertEquals(Optional.empty(), request.estimate());
    }

    @Test
    void a_handler_may_ask_for_land_and_cancel_other_requests() {
        LandRequest one = ask(row(0, 2));
        LandRequest other = ask(row(100, 500));
        onNextEvent = () -> {
            other.cancel();
            ask(row(50, 2));
        };
        run(40);
        assertEquals(State.DONE, one.state());
        assertEquals(State.CANCELLED, other.state());
        assertTrue(ground.ordered.containsAll(packed(row(50, 2))));
        assertTrue(ground.onOrder.isEmpty());
    }

    @Test
    void a_dimension_that_unloads_ends_its_requests_and_lets_go() {
        Ground elsewhere = new Ground();
        LandRequest request = ask(row(0, 10));
        LandRequest other = work.request(elsewhere, row(0, 20), true);
        toFirstOrder();
        work.close(ground);
        assertEquals(State.CANCELLED, request.state());
        assertTrue(ground.onOrder.isEmpty());
        assertEquals(State.BUILDING, other.state());
        tick(MAX);
        assertEquals("first CANCELLED", heard.get(heard.size() - 1));
    }

    @Test
    void a_server_that_stops_lets_go_of_everything_and_says_nothing() {
        LandRequest request = ask(row(0, 10));
        toFirstOrder();
        heard.clear();
        work.reset();
        assertEquals(State.CANCELLED, request.state());
        assertTrue(ground.onOrder.isEmpty());
        tick(MAX);
        assertTrue(heard.isEmpty());
    }

    @Test
    void a_chunk_that_never_comes_throws() {
        LandRequest request = ask(row(7, 1));
        toFirstOrder();
        for (int i = 0; i < 2399; i++) tick(MAX);
        IllegalStateException lost = assertThrows(IllegalStateException.class, () -> tick(MAX));
        assertTrue(lost.getMessage().contains("[7, 0]"), lost.getMessage());
        assertTrue(lost.getMessage().contains("test:ground"), lost.getMessage());
        assertTrue(lost.getMessage().contains(request.id().toString()), lost.getMessage());
    }

    @Test
    void time_far_behind_does_not_count_against_a_chunk() {
        ask(row(7, 1));
        toFirstOrder();
        for (int i = 0; i < 5000; i++) work.tick(now += TICK, -1001, MAX);
        assertFalse(ground.onOrder.isEmpty());
        for (int i = 0; i < 2399; i++) tick(MAX);
        assertThrows(IllegalStateException.class, () -> tick(MAX));
    }

    @Test
    void unchecked_land_is_ordered_though_it_is_saved() {
        ground.saved.addAll(packed(row(0, 4)));
        first = work.request(ground, row(0, 4), false);
        run(10);
        assertEquals(State.DONE, first.state());
        assertEquals(packed(row(0, 4)), ground.ordered);
        assertEquals(0, ground.reads);
    }
}
