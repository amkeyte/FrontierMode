package com.arryn.satchel.common.persistence;

import com.arryn.satchel.common.fixture.SatchelFixture;
import com.arryn.satchel.common.identity.FixtureKey;

import java.util.function.Supplier;

/** Somewhere a bundle's fixtures can get their data from: a save, or a message from the server. */
public interface FixtureHydrationSource {
    /**
     * Sets {@code facet}'s fields from the data held for it.
     *
     * @return whether there was any
     */
    boolean hydrate(SatchelFixture facet);

    /**
     * Makes the fixture {@code key} names with {@code factory}, and sets its fields if there is data for it.
     *
     * @return the new fixture, whether or not there was data
     */
    <T extends SatchelFixture> T hydrate(
            FixtureKey<T> key,
            Supplier<? extends T> factory
    );
}
