package com.arryn.frontiermode.boss.common.fixture;

import java.util.List;

/**
 * The boss records by stage: those still without a position, and those with one and no body yet. Reached through
 * {@code BossAPI.INFO(Level)}.
 */
// see wiki frontiermode/architecture/boss/lifecycle § Three questions, three different mechanisms
public final class BossInfoFacet {
    private final BossFixture setting;

    BossInfoFacet(BossFixture setting) {
        this.setting = setting;
    }

    /**
     * See {@link BossFixture#unmaterialized()}.
     */
    public List<BossRecord> unmaterialized() {
        return setting.unmaterialized();
    }

    /**
     * See {@link BossFixture#unpositioned()}.
     */
    public List<BossRecord> unpositioned() {
        return setting.unpositioned();
    }
}
