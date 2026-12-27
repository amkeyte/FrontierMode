package com.arryn.satchel.common.identity;


import com.arryn.satchel.common.fixture.SatchelFixture;

import java.util.UUID;

/**
 * Names a fixture inside a bundle. A module keeps one as a constant, declares its fixture under it and gets
 * the fixture with it.
 */
public final class FixtureKey<T extends SatchelFixture>
        extends SatchelKey<T> {

    /** Names a fixture of class {@code type}. The id comes from the name. */
    public FixtureKey(String name, Class<T> type) {
        super(name, type);
    }

    /**
     * For a key read back from somewhere that also stored its id.
     *
     * @throws IllegalStateException if {@code id} is not the one {@code name} gives
     */
    public FixtureKey(UUID id, String name, Class<T> type) {
        super(id, name, type);
    }
}
