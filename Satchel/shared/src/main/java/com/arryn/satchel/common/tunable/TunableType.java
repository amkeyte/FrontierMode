package com.arryn.satchel.common.tunable;

/** The value shape a {@link Tunable} holds -- drives both CSV parsing and range validation. */
public enum TunableType {
    /** A decimal number. */
    FLOAT,
    /** A whole number. */
    INT,
    /** Text. */
    STRING
}
