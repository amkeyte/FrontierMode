package com.arryn.satchel.common.land;

import java.util.ArrayDeque;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * One dimension's save-file reads. Each starts the next as it finishes, so there is one at a time, whatever is waiting,
 * and no thread waits on one. Asked and answered on the server thread; the reads finish on the game's own.
 */
final class LandReads {

    private record Ask(LandJob job, long chunk) {}

    record Answer(LandJob job, long chunk, boolean built) {}

    /** Enough to keep the reads going from one tick to the next, and few enough that a newcomer is soon served. */
    private static final int MOST = 256;

    private final LandGround ground;
    private final Queue<Answer> answers = new ConcurrentLinkedQueue<>();
    private int unanswered;

    // Guarded by this.
    private final Queue<Ask> waiting = new ArrayDeque<>();
    private boolean reading;

    LandReads(LandGround ground) {
        this.ground = ground;
    }

    boolean hasRoom() {
        return unanswered < MOST;
    }

    void ask(LandJob job, long chunk) {
        unanswered++;
        synchronized (this) {
            waiting.add(new Ask(job, chunk));
            if (reading) return;
            reading = true;
        }
        readNext();
    }

    /** The next answer that has come in, in the order asked, or null. */
    Answer poll() {
        Answer answer = answers.poll();
        if (answer != null) unanswered--;
        return answer;
    }

    /** Reads no more: the dimension is gone. */
    synchronized void close() {
        waiting.clear();
    }

    private void readNext() {
        Ask ask;
        synchronized (this) {
            ask = waiting.poll();
            if (ask == null) {
                reading = false;
                return;
            }
        }
        ground.isSaved(ask.chunk).whenComplete((saved, failure) -> {
            answers.add(new Answer(ask.job, ask.chunk, failure == null && saved));
            readNext();
        });
    }
}
