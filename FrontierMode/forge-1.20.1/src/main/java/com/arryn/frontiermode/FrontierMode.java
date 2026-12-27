package com.arryn.frontiermode;

import com.arryn.frontiermode.keeper.KeeperLine;
import com.arryn.frontiermode.keeper.KeeperLineSource;
import com.arryn.frontiermode.admin.AdminIngress;
import com.arryn.frontiermode.advancements.AdvancementsIngress;
import com.arryn.frontiermode.border.BorderIngress;
import com.arryn.frontiermode.boss.BossIngress;
import com.arryn.frontiermode.bosstell.BossTellIngress;
import com.arryn.frontiermode.coordination.SpawnIngress;
import com.arryn.frontiermode.core.CoreIngress;
import com.arryn.frontiermode.core.ForgeEnchantments;
import com.arryn.frontiermode.core.ForgeLineSource;
import com.arryn.frontiermode.core.ForgeRegistrarSource;
import com.arryn.frontiermode.core.FrontierIds;
import com.arryn.frontiermode.core.FrontierLine;
import com.arryn.frontiermode.core.FrontierRegistrar;
import com.arryn.frontiermode.core.server.FrontierServerLine;
import com.arryn.frontiermode.difficulty.DifficultyIngress;
import com.arryn.frontiermode.diorite.DioriteIngress;
import com.arryn.frontiermode.feral.FeralIngress;
import com.arryn.frontiermode.keeper.KeeperIngress;
import com.arryn.frontiermode.sentinel.SentinelIngress;
import com.arryn.frontiermode.siting.SitingIngress;
import com.arryn.frontiermode.structure.StructureIngress;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.config.JigPolicies;
import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/**
 * The class Forge constructs for the mod on {@code forge-1.20.1}. It puts the registers on the mod bus, hooks the two
 * listeners and hands the rest to {@link FrontierBoot} and {@link FrontierCommands}, which both lines share.
 */
// see wiki frontiermode/architecture/two-lines § The mod entry, start-up and commands
@PlatformBound(reason = "registration")
@Mod(FrontierIds.MOD_ID)
public final class FrontierMode {

    public FrontierMode(FMLJavaModLoadingContext context) {

        IEventBus modBus = context.getModEventBus();

        // First: installs the registrar every registers class registers through, and puts its registers on the bus.
        ForgeRegistrarSource registrar = new ForgeRegistrarSource();
        FrontierRegistrar.install(registrar);
        registrar.register(modBus);

        // The calls into Minecraft whose form differs by line.
        ForgeLineSource line = new ForgeLineSource();
        FrontierLine.install(line);
        KeeperLine.install(new KeeperLineSource());
        FrontierServerLine.install(line);

        // The enchantments are registered apart from the registrar: a register needs the mod bus instance, which
        // only exists in this constructor.
        ForgeEnchantments.register(modBus);

        // Hook lifecycle events
        modBus.addListener(this::commonSetup);

        // Register server-side events (@SubscribeEvent methods)
        MinecraftForge.EVENT_BUS.register(this);

        FrontierBoot.init();
        registerIngresses();
    }

    /**
     * Registers each module's ingress, in the order of the module inits: Core's on both sides, the rest on the server.
     * An ingress is the line's own: it translates the loader's events to the module events.
     */
    // see wiki frontiermode/architecture/module-graph
    private static void registerIngresses() {
        Satchel.registerIngress(JigPolicies.SideApplicability.BOTH, () -> CoreIngress.build());
        Satchel.registerIngress(JigPolicies.SideApplicability.SERVER, () -> BorderIngress.build());
        Satchel.registerIngress(JigPolicies.SideApplicability.SERVER, () -> BossIngress.build());
        Satchel.registerIngress(JigPolicies.SideApplicability.SERVER, () -> SitingIngress.build());
        Satchel.registerIngress(JigPolicies.SideApplicability.SERVER, () -> DifficultyIngress.build());
        Satchel.registerIngress(JigPolicies.SideApplicability.SERVER, () -> KeeperIngress.build());
        Satchel.registerIngress(JigPolicies.SideApplicability.SERVER, () -> SentinelIngress.build());
        Satchel.registerIngress(JigPolicies.SideApplicability.SERVER, () -> BossTellIngress.build());
        Satchel.registerIngress(JigPolicies.SideApplicability.SERVER, () -> StructureIngress.build());
        Satchel.registerIngress(JigPolicies.SideApplicability.SERVER, () -> DioriteIngress.build());
        Satchel.registerIngress(JigPolicies.SideApplicability.SERVER, () -> FeralIngress.build());
        Satchel.registerIngress(JigPolicies.SideApplicability.SERVER, () -> AdminIngress.build());
        Satchel.registerIngress(JigPolicies.SideApplicability.SERVER, () -> AdvancementsIngress.build());
        Satchel.registerIngress(JigPolicies.SideApplicability.SERVER, () -> SpawnIngress.build());
    }

    // Common Setup (runs once on both sides)
    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(FrontierBoot::commonSetup);
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        FrontierCommands.register(event.getDispatcher());
    }
}
