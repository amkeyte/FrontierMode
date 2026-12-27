package com.arryn.satchel.common.bundle;

/**
 * Bitflag declaration of the capability axes a {@link SatchelBundle} subclass actually needs
 * satisfied before it can be promoted out of {@code CREATED}. Declared per-bundle by the bundle
 * author via {@link SatchelBundle#required()} -- deliberately NOT derived from jig-level
 * {@code JigPolicies.Capabilities}. That record answers a different, structural question ("can
 * this jig's engine wiring resolve a Level/network channel at all") from the one this enum
 * answers ("does this particular bundle want persistence or networking"). The two stay separate
 * so that a bundle needing neither capability is never held in {@code CREATED} by a jig-level
 * flag it never claimed to care about.
 *
 * Comparison against {@link SatchelBundle#required()} is strict/exact, not superset -- an engine
 * accumulates the bits it can currently satisfy and only promotes when the accumulated mask
 * equals the bundle's declared requirement exactly.
 */
// see SAT_049, SAT_053
public enum Capability {
    /** The bundle is saved to disk. */
    PERSISTENCE(1),
    /** The bundle is synced to clients. */
    NETWORKING(1 << 1);

    /** No capability required -- a bundle declaring this promotes immediately on creation. */
    public static final int NONE = 0;

    private final int bit;

    Capability(int bit) {
        this.bit = bit;
    }

    /** This capability's bit, to combine with others in {@link SatchelBundle#required()}. */
    public int bit() {
        return bit;
    }
}
