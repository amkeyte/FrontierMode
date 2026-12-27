package com.arryn.frontiermode.siting.common;

/** How far a {@link GroundSurvey} is. */
// see wiki frontiermode/architecture/siting § Ground surveys
public enum SurveyState {

    /** Satchel has not finished building the land. Nothing is held yet. */
    BUILDING,

    /** Every chunk is built and held, and the game is loading them from disk. */
    LOADING,

    /** Every chunk is loaded, and stays so until the survey is released. */
    READY
}
