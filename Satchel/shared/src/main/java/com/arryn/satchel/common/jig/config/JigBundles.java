package com.arryn.satchel.common.jig.config;

import com.arryn.satchel.common.bundle.SatchelBundle;
import com.arryn.satchel.common.fixture.SatchelFixture;
import com.arryn.satchel.common.identity.BundleKey;
import com.arryn.satchel.common.identity.FixtureKey;
import com.arryn.satchel.common.jig.guts.SatchelScope;

import java.util.List;
import java.util.Objects;

/** The types that declare which bundles a jig holds, and which fixtures each bundle holds. */
public final class JigBundles {

    private JigBundles() {}

    /**
     * Every bundle a jig declares.
     *
     * @param bundles the declarations, empty for a jig that holds no data
     */
    public record Schema<S extends SatchelScope>(
            List<BundleDecl<S, ?>> bundles
    ) {
        /** Refuses a null list. */
        public Schema {
            Objects.requireNonNull(bundles);
        }
    }

    /**
     * One bundle a jig declares.
     *
     * @param key the bundle's key, declared once per jig
     * @param factory makes the bundle for a scope
     * @param fixtures the fixtures the bundle is made with
     */
    public record BundleDecl<S extends SatchelScope, B extends SatchelBundle>(
            BundleKey<B> key,
            Factory<S, B> factory,
            List<FixtureDecl< ?>> fixtures
    ) {
        /** Refuses a null key, factory or fixture list. */
        public BundleDecl {
            Objects.requireNonNull(key);
            Objects.requireNonNull(factory);
            Objects.requireNonNull(fixtures);
        }
    }

    /**
     * One fixture a bundle declares.
     *
     * @param key the fixture's key
     * @param factory makes the fixture
     * @param createPolicy when it is made; null means {@code ALWAYS}
     */
    public record FixtureDecl< F extends SatchelFixture>(
            FixtureKey<F> key,
            FixtureFactory< F> factory,
            JigPolicies.CreatePolicy createPolicy
    ) {
        /** Refuses a null key or factory, and reads a null create policy as {@code ALWAYS}. */
        public FixtureDecl {
            Objects.requireNonNull(key);
            Objects.requireNonNull(factory);
            if (createPolicy == null) {
                createPolicy = JigPolicies.CreatePolicy.ALWAYS;
            }
        }
    }

    /** Makes a bundle for a scope. */
    @FunctionalInterface
    public interface Factory<S extends SatchelScope, B extends SatchelBundle> {
        /** A new bundle for {@code scope}, with no fixtures yet. */
        B create(S scope);
    }

    /** Makes a fixture. */
    @FunctionalInterface
    public interface FixtureFactory<F extends SatchelFixture> {
        /** A new fixture, not in a bundle yet. */
        F create();
    }
}
