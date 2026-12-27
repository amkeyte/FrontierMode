package com.arryn.satchel.common.util.out;

import com.arryn.satchel.common.util.schedule.SchedulerClock;
import com.arryn.satchel.common.util.schedule.TickThrottler;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import com.google.common.collect.BiMap;
import com.google.common.collect.HashBiMap;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

/**
 * Trace logging with a limit on how often each source gets through, for code that runs every tick or frame.
 */
public final class Tracer {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** The id {@link OUT} registers it under. */
    public final String tracerId;
    private final Map<String, Caller> CALLERS = new ConcurrentHashMap<>();
    private boolean enabled = true;


    // =====================================================================
    // ctor
    // =====================================================================

    /** A tracer with its identity hash as its id. */
    public Tracer() {
        this.tracerId = String.valueOf(System.identityHashCode(this));
        ;
    }

    /** A tracer with this id. */
    public Tracer(String tracerId) {
        this.tracerId = tracerId;
    }


    // =====================================================================
    // properties
    // =====================================================================

    /** Whether it logs anything. On by default. */
    public boolean isEnabled() {
        return enabled;
    }

    /** Turns it on. */
    public Tracer enable() {
        enabled = true;
        return this;
    }

    /** Turns it off. */
    public Tracer disable() {
        enabled = false;
        return this;
    }


    // =====================================================================
    // usage
    // =====================================================================


    /** {@link #log(Object, String, String)} with no tag. */
    public void log(Object source, String message) {
        if (!isEnabled()) return;
        log(source, null, message);
    }

    /**
     * Logs the given message at a throttled rate. The first message is sent,
     * then log calls are ignored for this source/tag session until the
     * clock source interval has elapsed.
     * @param source the object sending the log call.
     * @param tag an identifier to track throttling. In the event that a
     *            source+tag combination a new throttling session will be
     *            created using default values suitable for tight loop logging.
     * @param message the message to display.
     */
    public void log(Object source, String tag, String message) {
        if (!isEnabled()) return;
        String sourceId = System.identityHashCode(source) + ":" + tag;
        Caller caller = getCaller(source, tag);
        traceHelper(caller, message);
    }

    /**
     * General purpose log call to LOGGER.trace(msg);
     * No throttling.
     * @param msg the message to write;
     */
    public void log(String msg) {
        if (isEnabled()) LOGGER.trace("[TRACE] {}", msg);
    }

    private void traceHelper(Caller caller, String message) {
        if (!isEnabled() || !caller.isEnabled()) {
            return;
        }

        // Apply throttling only if configured
        if (caller.throttler != null) {
            if (caller.throttler.disAllow()) {
                caller.gatedCalls++;
                return;
            }
        }

        // Emit log -- genuinely TRACE level (below the project's default 'debug' console
        // level in build.gradle), not LOGGER.debug: this class exists specifically for tight,
        // high-frequency diagnostic logging (a per-render-frame readiness check, a per-packet
        // parcel send/enqueue/drain) that's meant to be off during normal dev play and switched
        // on deliberately when someone's actually chasing something at this level of detail --
        // not to leak through by default just because the console happens to be at DEBUG.
        LOGGER.trace(
                "(@{} - {}) {}",
                caller.sourceId,
                caller.interval != null ? caller.interval : "unthrottled",
                message
        );
    }

    // =====================================================================
    // Register
    // =====================================================================


    /**
     * Registers {@code source} with a clock and an interval. The first for a source is kept.
     *
     * @param interval how far the clock must advance between two messages; null or below 1 for no limit
     */
    public void registerCaller(
            Object source,
            SchedulerClock clockSource,
            Long interval) {

        Caller caller = new Caller(
                source,
                clockSource,
                interval
        );

        registerCaller(caller);
    }


    /**
     * Registers {@code source}, with the interval counted in its own calls. The first for a source is kept.
     */
    public void registerCaller(Object source, long interval) {
        Caller caller = new Caller(
                source,
                new SchedulerClock.AutoClock(),
                interval);

        registerCaller(caller);
    }

    /**
     * As {@link #registerCaller(Object, SchedulerClock, Long)}, for {@code source} and {@code tag} together.
     */
    public void registerCaller(
            Object source,
            String tag,
            SchedulerClock clockSource,
            Long interval) {

        Caller caller = new Caller(
                Caller.determineSourceId(source, tag),
                clockSource,
                interval);

        registerCaller(caller);
    }

    /** Registers {@code source} once for each of {@code tags}, all on one clock. */
    public void registerCaller(Object source, SchedulerClock clockSource,long interval, String... tags) {
        for (String tag : tags) {
            Caller caller = new Caller(
                    Caller.determineSourceId(source, tag),
                    clockSource,
                    interval
            );

            registerCaller(caller);
        }
    }

    /**
     * As {@link #registerCaller(Object, String, SchedulerClock, Long)}, asking {@code clockSource} for the
     * clock once, now.
     */
    public void registerCaller(
            Object source,
            String tag,
            Supplier<SchedulerClock> clockSource,
            Long interval) {

        Caller caller = new Caller(
                Caller.determineSourceId(source, tag),
                clockSource.get(),
                interval);

        registerCaller(caller);
    }


    /** Registers {@code caller} under its source id. The first for an id is kept. */
    public void registerCaller(Caller caller) {
        CALLERS.putIfAbsent(caller.sourceId, caller);
    }

    /** Registers each of {@code callers}. */
    public void registerCallers(Iterable<Caller> callers) {
        for (Caller caller : callers) {
            registerCaller(caller);
        }
    }
    // =====================================================================
    // Registrar access
    // =====================================================================


    /** {@link #getCaller(Object, String)} with no tag. */
    public Caller getCaller(Object source) {
        return getCaller(source, null);
    }


    /**
     * The caller for {@code source} and {@code tag}. If there is none it is made now, with an interval of 200
     * of its own calls.
     */
    public Caller getCaller(Object source, String tag) {
        String sourceId = Caller.determineSourceId(source,tag);


        return CALLERS.computeIfAbsent(
                sourceId,
                (sId) -> new Caller(
                        sId,
                        new SchedulerClock.AutoClock(),
                        200L
                )
        );
    }


    /**
     * Forgets the caller with this source id.
     *
     * @return whether there was one
     */
    public boolean removeCaller(String callerId) {
        return CALLERS.remove(callerId) != null;
    }

    //call site examples
    private void sketch1() {

        var TRACE = new Tracer();

        //register a new caller
//        var caller1 = new Caller("source1", new ServerWorldTimeClockSource(), 500L); //TODO not client safe
//        TRACE.registerCaller(caller1);

        //register a new caller with null clock source that just
        TRACE.registerCaller(this, "sketch1", SchedulerClock.NullClock::new, 20L);

        //register a caller that traces every other add
        var callerSource1 = new ArrayList<>();
        var clock1 = new SchedulerClock.AutoClock();
        TRACE.registerCaller(callerSource1, clock1, 2L);

//        //register and create a new time based caller
//        TRACE.registerCaller(this, "boo", ServerWorldTimeClockSource::new, 100L);

        //register an automatic counter (call allow()) with a deterministic id.
        String callerSourceId1 = Caller.determineSourceId(this);
        TRACE.registerCaller(callerSourceId1, 200L);

        //register an automatic timer.
        TRACE.registerCaller(this, 10L);
    }


    /** One source of messages, with its own limit. */
    public static class Caller {
        /** What it was made for. */
        public final Object source;

        /** The id it is filed under. */
        public final String sourceId;

        /** What its interval is counted on. */
        public final SchedulerClock clock;

        /** The interval, or null for no limit. */
        public final Long interval;

        /** The limit itself, or null if there is none. */
        public final TickThrottler throttler; // may be null
        long gatedCalls;
        private boolean enabled = true;

        /**
         * A caller for {@code source}: a string is its own id, and anything else goes by its identity hash.
         *
         * @param clock what the interval is counted on
         * @param interval how far the clock must advance between two messages; null or below 1 for no limit
         */
        public Caller(Object source, SchedulerClock clock, Long interval) {
            this.source = source;

            if (source == null) {
                sourceId = "NullSource_";
            } else if (source instanceof String s) {
                sourceId = s;
            } else {
                sourceId = String.valueOf(System.identityHashCode(source));
            }

            this.clock = clock;
            this.interval = interval;

            this.throttler = (interval != null && interval > 0)
                    ? new TickThrottler(interval, clock)
                    : null;
        }


        private static String addTag(String sourceId, String tag) {
            if (tag == null || tag.isBlank()) return sourceId;

            return sourceId + "::" + tag;
        }

        /**
         * The id for a source: a string as it is, anything else by its identity hash, with {@code ::tag}
         * after it if there is a tag.
         */
        public static String determineSourceId(Object source, String tag) {
            if (source == null) {
                return addTag("NullSource", tag);
            } else if (source instanceof String s) {
                // Intentional, stable semantic ID
                return addTag(s, tag);
            } else {
                // JVM-identity grouping
                String sourceIdHash = String.valueOf(System.identityHashCode(source));
                return addTag(sourceIdHash, tag);
            }
        }

        /** {@link Caller#determineSourceId(Object, String)} with no tag. */
        public static String determineSourceId(Object source) {
            return determineSourceId(source, null);
        }

        /** Whether its messages are logged. On by default. */
        public boolean isEnabled() {
            return enabled;
        }

        /** Turns it on. */
        public Caller enable() {
            enabled = true;
            return this;
        }

        /** Turns it off. */
        public Caller disable() {
            enabled = false;
            return this;
        }

        /** How many messages the limit has held back since the last reset. */
        public long gatedCalls() {
            return gatedCalls;
        }

        /**
         * Sets the count back to zero.
         *
         * @return the count before
         */
        public long resetGatedCalls() {
            long currentCalls = gatedCalls;
            gatedCalls = 0;
            return currentCalls;
        }
    }
}
