package com.arryn.satchel.common.jig.guts;

/**
 * Builds one side's {@link LogicalFoundation} at startup, and binds threads to that side. The client and the
 * server each have one.
 */
public abstract class ASatchelFoundationBooter {

    /**
     * Creates this side's foundation, installs its parts, then creates the jigs and ingress registered for
     * the side.
     */
    public abstract void installFoundation();

    /** A new engine of this side's kind. Each jig gets its own. */
    public abstract ScopeEngine engine();

    /**
     * Binds the calling thread to this side, so that every call to Satchel from it answers for this side.
     */
    public abstract void bindFoundation();
}
