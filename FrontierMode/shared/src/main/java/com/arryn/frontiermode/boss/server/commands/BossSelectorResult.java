package com.arryn.frontiermode.boss.server.commands;

/**
 * A parsed boss selector: its mode, with the index for {@code POSITION}. {@link BossSelector} parses and resolves it.
 */
public final class BossSelectorResult {

    public enum Mode {
        POSITION,
        NEAREST,
        ALL,
        NONE
    }

    public final Mode mode;
    public final int index;

    private BossSelectorResult(Mode mode, int index) {
        this.mode = mode;
        this.index = index;
    }

    public static BossSelectorResult none() {
        return new BossSelectorResult(Mode.NONE, -1);
    }

    public static BossSelectorResult nearest() {
        return new BossSelectorResult(Mode.NEAREST, -1);
    }

    public static BossSelectorResult position(int index) {
        return new BossSelectorResult(Mode.POSITION, index);
    }

    public static BossSelectorResult all() {
        return new BossSelectorResult(Mode.ALL, -1);
    }
}
