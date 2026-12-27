package test.arryn.frontiermode.siting.common;

import com.arryn.frontiermode.core.LandHold;
import com.arryn.frontiermode.siting.common.GroundSurvey;
import com.arryn.frontiermode.siting.common.SurveyState;
import com.arryn.satchel.common.land.LandRequest;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** When a survey holds its land, when it is ready, and that it always lets go. */
// see wiki frontiermode/architecture/siting § Ground surveys
class GroundSurveyTest {

    private static final BlockPos SPOT = new BlockPos(100, 0, -200);
    private static final List<ChunkPos> CHUNKS = List.of(new ChunkPos(6, -13), new ChunkPos(6, -12));
    private static final int LIMIT = 2400;

    /** Chunks that load when the test says so, and what is held of them now. */
    private static final class FakeHold implements LandHold {

        final Set<Long> loaded = new HashSet<>();
        final List<Long> held = new ArrayList<>();
        int letGo;

        @Override
        public boolean isLoaded(long chunk) {
            return loaded.contains(chunk);
        }

        @Override
        public boolean mobsLoaded(long chunk) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void hold(long chunk) {
            held.add(chunk);
        }

        @Override
        public void letGo(long chunk) {
            assertTrue(held.remove(chunk), "let go of a chunk that was not held");
            letGo++;
        }

        @Override
        public String name() {
            return "test:dimension";
        }

        void loadAll() {
            CHUNKS.forEach(chunk -> loaded.add(chunk.toLong()));
        }
    }

    private static final class FakeRequest implements LandRequest {

        State state = State.CHECKING;
        int cancels;

        @Override
        public UUID id() {
            throw new UnsupportedOperationException();
        }

        @Override
        public State state() {
            return state;
        }

        @Override
        public int total() {
            throw new UnsupportedOperationException();
        }

        @Override
        public int done() {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<Duration> estimate() {
            throw new UnsupportedOperationException();
        }

        @Override
        public State pause() {
            throw new UnsupportedOperationException();
        }

        @Override
        public State resume() {
            throw new UnsupportedOperationException();
        }

        @Override
        public State cancel() {
            cancels++;
            state = State.CANCELLED;
            return state;
        }
    }

    private final FakeHold hold = new FakeHold();
    private final FakeRequest request = new FakeRequest();

    private GroundSurvey asked() {
        return new GroundSurvey(SPOT, CHUNKS, hold, Optional.of(request));
    }

    @Test
    void nothing_is_held_before_the_request_is_done() {
        GroundSurvey survey = asked();
        hold.loadAll(); // the land builder has each chunk loaded for a moment, which is not the survey's hold
        for (LandRequest.State state : List.of(
                LandRequest.State.CHECKING, LandRequest.State.BUILDING, LandRequest.State.PAUSED)) {
            request.state = state;
            assertEquals(SurveyState.BUILDING, survey.poll(), state.name());
            assertTrue(hold.held.isEmpty(), state.name());
        }

        request.state = LandRequest.State.DONE;
        hold.loaded.clear();
        assertEquals(SurveyState.LOADING, survey.poll());
        assertEquals(CHUNKS.stream().map(ChunkPos::toLong).toList(), hold.held);
    }

    @Test
    void a_cancelled_request_stays_building_and_holds_nothing() {
        GroundSurvey survey = asked();
        request.state = LandRequest.State.CANCELLED;
        for (int i = 0; i < 3; i++) {
            assertEquals(SurveyState.BUILDING, survey.poll());
        }
        assertTrue(hold.held.isEmpty());
    }

    @Test
    void it_is_ready_only_when_every_chunk_is_loaded_and_holds_each_one_once() {
        GroundSurvey survey = asked();
        request.state = LandRequest.State.DONE;
        assertEquals(SurveyState.LOADING, survey.poll());
        hold.loaded.add(CHUNKS.get(0).toLong());
        assertEquals(SurveyState.LOADING, survey.poll());
        hold.loaded.add(CHUNKS.get(1).toLong());
        assertEquals(SurveyState.READY, survey.poll());
        assertEquals(SurveyState.READY, survey.poll());
        assertEquals(CHUNKS.size(), hold.held.size());
    }

    @Test
    void land_loaded_at_the_start_needs_no_request_and_is_held_and_ready_at_the_first_poll() {
        hold.loadAll();
        GroundSurvey survey = new GroundSurvey(SPOT, CHUNKS, hold, Optional.empty());
        assertEquals(CHUNKS.size(), hold.held.size());
        assertEquals(SurveyState.READY, survey.poll());

        survey.release();
        assertTrue(hold.held.isEmpty());
    }

    @Test
    void released_while_building_it_cancels_the_request_once_and_had_nothing_to_let_go() {
        GroundSurvey survey = asked();
        survey.poll();
        survey.release();
        survey.release();
        assertEquals(1, request.cancels);
        assertEquals(0, hold.letGo);
    }

    @Test
    void released_while_loading_or_ready_it_lets_everything_go_once_and_leaves_the_request_that_is_over() {
        for (boolean ready : new boolean[]{false, true}) {
            hold.loaded.clear();
            hold.letGo = 0;
            GroundSurvey survey = asked();
            request.state = LandRequest.State.DONE;
            if (ready) {
                hold.loadAll();
            }
            assertEquals(ready ? SurveyState.READY : SurveyState.LOADING, survey.poll());

            survey.release();
            assertTrue(hold.held.isEmpty());
            survey.release();
            assertEquals(CHUNKS.size(), hold.letGo);
            assertEquals(0, request.cancels);
        }
    }

    @Test
    void released_after_its_request_was_cancelled_it_does_not_cancel_again() {
        GroundSurvey survey = asked();
        request.state = LandRequest.State.CANCELLED;
        survey.release();
        assertEquals(0, request.cancels);
        assertEquals(0, hold.letGo);
    }

    @Test
    void a_released_survey_may_not_be_polled() {
        GroundSurvey survey = asked();
        survey.release();
        assertThrows(IllegalStateException.class, survey::poll);
    }

    @Test
    void land_that_never_loads_throws_and_names_the_dimension_and_the_spot_and_building_does_not_count() {
        GroundSurvey survey = asked();
        for (int i = 0; i < 2 * LIMIT; i++) {
            assertEquals(SurveyState.BUILDING, survey.poll());
        }
        request.state = LandRequest.State.DONE;
        for (int i = 1; i < LIMIT; i++) {
            assertEquals(SurveyState.LOADING, survey.poll());
        }
        String message = assertThrows(IllegalStateException.class, survey::poll).getMessage();
        assertTrue(message.contains("test:dimension"), message);
        assertTrue(message.contains("100, -200"), message);
    }
}
