package com.arryn.satchel.common.monitor;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a class outside the monitor's package that calls the monitor, so that every place the monitor reaches into
 * another class is found by one search. {@code why} says what the class does for it. The class is also listed in
 * {@code monitor-hooks.txt}, and a test holds the marker and the list together. {@link Measure} needs no marker.
 */
@Documented
@Retention(RetentionPolicy.SOURCE)
@Target(ElementType.TYPE)
public @interface MonitorHook {
    /** What the class calls the monitor for. */
    String why();
}
