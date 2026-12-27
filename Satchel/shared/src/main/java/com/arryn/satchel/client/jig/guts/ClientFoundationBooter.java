package com.arryn.satchel.client.jig.guts;

import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.guts.ASatchelFoundationBooter;
import com.arryn.satchel.common.jig.guts.LogicalFoundation;
import com.arryn.satchel.common.jig.guts.LogicalSide;
import com.arryn.satchel.common.jig.guts.LogicalSideContext;
import com.arryn.satchel.common.jig.guts.ScopeEngine;
import com.arryn.satchel.client.lifecycle.ClientForgeEgress;
import com.arryn.satchel.common.jig.config.CompiledJigConfig;
import com.arryn.satchel.common.jig.config.JigConfigCompiler;

import java.util.List;

/** Builds the client's foundation, and binds the client's thread to it. */
public final class ClientFoundationBooter extends ASatchelFoundationBooter {

    private static ClientFoundationBooter instance;

    private ClientFoundationBooter() {}

    /** The one client booter, made on first use. */
    public static ClientFoundationBooter INSTANCE() {
        if (instance == null) {
            instance = new ClientFoundationBooter();
        }
        return instance;
    }

    /* =============================================================
     * Side binding
     * ========================================================== */

    @Override
    public void bindFoundation() {
        LogicalSideContext.bind(LogicalSide.CLIENT);
    }

    /* =============================================================
     * Foundation install
     * ========================================================== */

    @Override
    public void installFoundation() {

        LogicalFoundation foundation =
                new LogicalFoundation(LogicalSide.CLIENT);

        // Make foundation globally visible
        Satchel.installFoundation(foundation);

        // Install booter FIRST so engine() is available
        foundation.installBooter(this);

        // RM_SAT_022 ("Roger"): install this side's ForgeEgress alongside the booter, before
        // anything that might run a reconcile pulse needs it.
        foundation.installEgress(new ClientForgeEgress());

        // Glue-only installs (no logic) -- must precede installConfigs(): it installs
        // each jig's EventHandlers onto the event bus as it's processed, so the bus has
        // to exist first. Matches ServerFoundationBooter's order (SAT_011).
        foundation.installEventBus();
        foundation.installFoundationLifecycle();
        foundation.installScopeLifecycle();
        foundation.installBundleLifecycle();

        // Compile + install config for this side
        List<CompiledJigConfig> configs =
                JigConfigCompiler.compileForSide(LogicalSide.CLIENT);

        foundation.installConfigs(configs);

        // Ingress after jigs: the booter runs this side's registered factories, so a client-only
        // ingress's classes load only here.
        foundation.installIngress();

        // NOTE:
        // No jig materialization
        // No scope introduction
        // No lifecycle firing
        // That all waits for real client world events
    }

    /* =============================================================
     * Engine
     * ========================================================== */

    @Override
    public ScopeEngine engine() {
        return new ScopeEngine_Client();
    }
}
