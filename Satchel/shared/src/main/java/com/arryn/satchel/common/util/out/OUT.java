package com.arryn.satchel.common.util.out;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.HashMap;
import java.util.Map;

/** Satchel's logging helpers, all over one logger. */
public final class OUT {

    /** The logger every call here writes to. */
    public static final Logger LOGGER = LogUtils.getLogger();

    /** Holds the tracers. The calls are static, so nothing needs it directly. */
    public static final OUT INSTANCE = new OUT();

    // ---------------------------------------------
    // TRACE state
    // ---------------------------------------------

    private final Tracer tracer = new Tracer("Satchel::OUT Logger");
    private final Map<String, Tracer> tracers = new HashMap<>();

    private OUT() {
        // IMPORTANT:
        // Do NOT touch INSTANCE here
        tracers.put(tracer.tracerId, tracer);
    }

    // ---------------------------------------------
    // TRACE accessors
    // ---------------------------------------------

    /** The tracer registered under {@code tracerId}, or null if there is none. */
    public static Tracer TRACE(String tracerId) {
        return INSTANCE.tracers.get(tracerId);
    }

    /** The default tracer. */
    public static Tracer TRACE() {
        return INSTANCE.tracer;
    }

    /** Registers {@code tracer} under its id. The first for an id is kept. */
    public static void registerTracer(Tracer tracer) {
        INSTANCE.tracers.putIfAbsent(tracer.tracerId, tracer);
    }

    // ---------------------------------------------
    // Logging helpers (safe)
    // ---------------------------------------------

    /** Logs at INFO. */
    public static void info(String msg) {
         LOGGER.info(msg);
    }

    /** Logs at WARN. */
    public static void warn(String msg) {
         LOGGER.warn(msg);
    }

    /** Logs at DEBUG. */
    public static void debug(String msg) {
         LOGGER.debug(msg);
    }

    /** Logs at ERROR, with {@code t}'s stack trace. */
    public static void error(String msg, Throwable t) {
         LOGGER.error(msg, t);
    }

    /** Logs at ERROR. */
    public static void error(String msg) {
         LOGGER.error(msg);
    }


    // ---------------------------------------------
    // Utility
    // ---------------------------------------------

    /** The calling thread's stack trace, as text. */
    public static String dumpStack() {
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        new Throwable().printStackTrace(pw);
        return sw.toString();
    }
}
