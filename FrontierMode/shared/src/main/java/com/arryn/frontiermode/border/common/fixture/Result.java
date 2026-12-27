package com.arryn.frontiermode.border.common.fixture;

import java.util.Objects;

/**
 * Outcome of a Border mutation. {@link BordersCrudFacet#applyProposal(BorderProposal)} and every
 * {@code BorderAPI} operation that can fail return one: the {@link Border} on success, or why it
 * failed and a message for the player.
 */
// see wiki frontiermode/architecture/border/changes § Mutation surface
public final class Result {

    public enum Outcome {
        SUCCESS,
        FAILURE
    }

    /**
     * Why an operation failed; null on success. {@code NOT_READY} may pass (the level's Border facet cannot be resolved
     * yet), {@code VALIDATION_REJECTED} will not (a bad radius, a negative layer, a refused removal), and
     * {@code NOT_FOUND} means no Border has the id.
     */
    public enum FailureKind {
        NOT_READY,
        VALIDATION_REJECTED,
        NOT_FOUND
    }

    private final Outcome outcome;
    private final FailureKind failureKind;
    private final String message;
    private final Border border;

    private Result(Outcome outcome, FailureKind failureKind, String message, Border border) {
        this.outcome = outcome;
        this.failureKind = failureKind;
        this.message = message;
        this.border = border;
    }

    public static Result success(Border border) {
        return new Result(Outcome.SUCCESS, null, null, Objects.requireNonNull(border, "border"));
    }

    public static Result notReady(String message) {
        return new Result(Outcome.FAILURE, FailureKind.NOT_READY, message, null);
    }

    public static Result validationRejected(String message) {
        return new Result(Outcome.FAILURE, FailureKind.VALIDATION_REJECTED, message, null);
    }

    public static Result notFound(String message) {
        return new Result(Outcome.FAILURE, FailureKind.NOT_FOUND, message, null);
    }
    @SuppressWarnings({"inverted", "BooleanMethodIsAlwaysInverted"})
    public boolean isSuccess() {
        return outcome == Outcome.SUCCESS;
    }

    public Outcome outcome() {
        return outcome;
    }

    public FailureKind failureKind() {
        return failureKind;
    }

    public String message() {
        return message;
    }

    /**
     * The resulting {@link Border} on success. {@code null} on failure -- check
     * {@link #isSuccess()} first.
     */
    public Border border() {
        return border;
    }
}
