package com.arryn.satchel.common.config;

import com.arryn.satchel.common.platform.PlatformBound;
import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Satchel's own Forge config -- {@code COMMON} type, registered from {@code SatchelMod}'s
 * constructor via {@code ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON,
 * SatchelConfig.SPEC)}, mirroring FrontierMode's own {@code Config}/{@code FrontierMode}
 * registration shape. One value today: {@link #HEALTH_ENABLED}, the real switch for whether
 * {@code SatchelHealth} registers anything at all -- read in {@code SatchelHealth.init()} and {@code
 * ServerHealth.init()}, before any jig config is registered.
 */
@PlatformBound(reason = "config")
public final class SatchelConfig {

    private SatchelConfig() {}

    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    /** {@code healthEnabled}: whether SatchelHealth registers its checks. True by default. */
    public static final ForgeConfigSpec.BooleanValue HEALTH_ENABLED =
            BUILDER.comment(
                            "Whether SatchelHealth's run-monitoring/self-verification module "
                                    + "registers at all. SatchelHealth synthetically exercises "
                                    + "persistence, tick/lifecycle, and (where wired) networking "
                                    + "for its own tracker bundles, and logs a VIOLATION error "
                                    + "for each broken invariant it detects -- disable it "
                                    + "whenever that synthetic activity is unwanted."
                    )
                    .define("healthEnabled", true);

    /**
     * {@code monitorEnabled}: whether the monitor records anything. True by default, and read as each tick
     * starts.
     */
    public static final ForgeConfigSpec.BooleanValue MONITOR_ENABLED =
            BUILDER.comment(
                            "Whether the monitor, the always-on record of what uses server time, runs. "
                                    + "It watches and changes nothing; with false its hooks return at once "
                                    + "and no line is written. Read as each tick starts."
                    )
                    .define("monitorEnabled", true);

    /** The built config, for the loader to register. */
    public static final ForgeConfigSpec SPEC = BUILDER.build();
}
