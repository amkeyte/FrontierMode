package com.arryn.satchel.server.jig.guts;

import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.guts.ASatchelFoundationBooter;
import com.arryn.satchel.common.jig.guts.LogicalFoundation;
import com.arryn.satchel.common.jig.guts.LogicalSide;
import com.arryn.satchel.common.jig.guts.LogicalSideContext;
import com.arryn.satchel.common.jig.guts.ScopeEngine;
import com.arryn.satchel.common.jig.config.CompiledJigConfig;
import com.arryn.satchel.server.land.ServerLandBuilder;
import com.arryn.satchel.server.lifecycle.ServerForgeEgress;
import com.arryn.satchel.common.jig.config.JigConfigCompiler;

import java.util.List;

/** Builds the server's foundation, and binds the server's thread to it. */
public class ServerFoundationBooter extends ASatchelFoundationBooter {
    private static ServerFoundationBooter instance;


    private  ServerFoundationBooter() {
    }

    public void bindFoundation() {
        LogicalSideContext.bind(LogicalSide.SERVER);
    }

    /** The one server booter, made on first use. */
    public static ServerFoundationBooter INSTANCE() {
        if (instance == null) instance = new ServerFoundationBooter();
        return instance;
    }


    public void installFoundation() {

        LogicalFoundation foundation =
                new LogicalFoundation(LogicalSide.SERVER);

        Satchel.installFoundation(foundation);
        foundation.installBooter(this);
        foundation.installEgress(new ServerForgeEgress());
        ServerLandBuilder land = new ServerLandBuilder();
        foundation.installLandBuilder(land);
        foundation.monitor().gauge("chunks on order", land::onOrder);
        foundation.installEventBus();
        foundation.installFoundationLifecycle();
        foundation.installScopeLifecycle();
        foundation.installBundleLifecycle();

        List<CompiledJigConfig> configs =
                JigConfigCompiler.compileForSide(LogicalSide.SERVER);

        foundation.installConfigs(configs);
        foundation.installIngress();
    }

    @Override
    public ScopeEngine engine() {
        return new ScopeEngine_Server();
    }
}
