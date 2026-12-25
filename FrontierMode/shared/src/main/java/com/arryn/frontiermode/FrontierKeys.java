package com.arryn.frontiermode;

import com.arryn.frontiermode.border.common.bundle.BordersBundle;
import com.arryn.frontiermode.border.common.fixture.BordersFixture;
import com.arryn.frontiermode.border.common.fixture.BorderCurveFixture;
import com.arryn.frontiermode.border.common.fixture.WildsLoopMixFixture;
import com.arryn.frontiermode.border.common.bundle.BorderPlayerBundle;
import com.arryn.frontiermode.border.common.fixture.BorderPlayerStatusFixture;
import com.arryn.frontiermode.border.common.fixture.WildsTellFixture;
import com.arryn.frontiermode.boss.common.bundle.BossBundle;
import com.arryn.frontiermode.boss.common.fixture.BossFixture;
import com.arryn.frontiermode.bosstell.common.bundle.LastGatewayBundle;
import com.arryn.frontiermode.bosstell.common.bundle.TellBundle;
import com.arryn.frontiermode.bosstell.common.fixture.BossTellFixture;
import com.arryn.frontiermode.bosstell.common.fixture.LastGatewayFixture;
import com.arryn.frontiermode.keeper.common.bundle.KeeperBundle;
import com.arryn.frontiermode.keeper.common.fixture.KeeperFixture;
import com.arryn.frontiermode.sentinel.common.bundle.SentinelBundle;
import com.arryn.frontiermode.sentinel.common.fixture.SentinelFixture;
import com.arryn.frontiermode.structure.common.fixture.CairnFixture;
import com.arryn.frontiermode.structure.common.bundle.StructureBundle;
import com.arryn.satchel.common.identity.BundleKey;
import com.arryn.satchel.common.identity.FixtureKey;
import com.arryn.satchel.common.identity.JigKey;
import com.arryn.satchel.common.ingress.IngressKey;
import com.arryn.satchel.common.jig.level.LevelJig;
import com.arryn.satchel.common.jig.mob.MobJig;
import com.arryn.satchel.common.jig.player.PlayerJig;


public final class FrontierKeys {

    // The Border module's own jig -- BordersFixture in BordersBundle on
    // BORDERS_JIG, a LevelJig. See BorderJig.build() for the schema wiring and
    // wiki/frontiermode/architecture/border.md for the design.

    public static final BundleKey<BordersBundle> BORDERS_BUNDLE =
            new BundleKey<>(
                    "frontiermode:borders_bundle",
                    BordersBundle.class
            );

    public static final FixtureKey<BordersFixture> BORDERS =
            new FixtureKey<>(
                    "frontiermode:borders_fixture",
                    BordersFixture.class
            );

    public static final JigKey<LevelJig> BORDERS_JIG =
            new JigKey<>(
                    "frontiermode:borders_jig",
                    LevelJig.class
            );

    // BorderCurve intensity-curve fixture -- another sibling fixture inside
    // BORDERS_BUNDLE. See BorderJig.build() for the schema wiring and
    // wiki/frontiermode/architecture/border-curve.md for the design this backs.

    public static final FixtureKey<BorderCurveFixture> CURVE =
            new FixtureKey<>(
                    "frontiermode:curve_fixture",
                    BorderCurveFixture.class
            );

    // The low loop's gains, synced to the client -- another sibling fixture inside BORDERS_BUNDLE
    // (wilds.md § The low loop).

    public static final FixtureKey<WildsLoopMixFixture> LOOP_MIX =
            new FixtureKey<>(
                    "frontiermode:loop_mix_fixture",
                    WildsLoopMixFixture.class
            );

    // Per-player border evaluation, PlayerJig-scoped (see BorderPlayerJig.build()
    // for the schema/config wiring these three keys back).

    public static final BundleKey<BorderPlayerBundle> BORDER_PLAYER_BUNDLE =
            new BundleKey<>(
                    "frontiermode:border_player_bundle",
                    BorderPlayerBundle.class
            );

    public static final FixtureKey<BorderPlayerStatusFixture> BORDER_PLAYER_STATUS =
            new FixtureKey<>(
                    "frontiermode:border_player_status_fixture",
                    BorderPlayerStatusFixture.class
            );

    public static final JigKey<PlayerJig> BORDER_PLAYER_JIG =
            new JigKey<>(
                    "frontiermode:border_player_jig",
                    PlayerJig.class
            );

    // WildsTellFixture -- Sick Wildlife's
    // cosmetic tell, a sibling fixture inside BORDER_PLAYER_BUNDLE alongside
    // BorderPlayerStatusFixture. See BorderPlayerJig.build() for the schema wiring and
    // wiki/frontiermode/design/wilds.md#sensory-design for the design.

    public static final FixtureKey<WildsTellFixture> WILDS_TELL =
            new FixtureKey<>(
                    "frontiermode:wilds_tell_fixture",
                    WildsTellFixture.class
            );

    // Boss entity/spawn system. Two independent jigs -- BOSS_JIG is LevelJig-scoped (one
    // record collection per level, persisted and networked), BOSS_MOB_JIG is MobJig-scoped (the mob-side abilities
    // of each currently-present boss entity, with no bundle). See BossModule.init() for the wiring, and
    // wiki/frontiermode/architecture/boss.md for the design these keys back.

    public static final BundleKey<BossBundle> BOSS_BUNDLE =
            new BundleKey<>(
                    "frontiermode:boss_bundle",
                    BossBundle.class
            );

    public static final FixtureKey<BossFixture> BOSS =
            new FixtureKey<>(
                    "frontiermode:boss_fixture",
                    BossFixture.class
            );

    public static final JigKey<LevelJig> BOSS_JIG =
            new JigKey<>(
                    "frontiermode:boss_jig",
                    LevelJig.class
            );

    public static final JigKey<MobJig> BOSS_MOB_JIG =
            new JigKey<>(
                    "frontiermode:boss_mob_jig",
                    MobJig.class
            );

    // The Tell module's own jig. TELL_JIG is a SERVER-only
    // LevelJig holding BossTellFixture in TellBundle, and the compass's bundle below. See TellJigConfig for the wiring and
    // wiki/frontiermode/architecture/discovery-systems.md#environmental-tells for the design.

    public static final BundleKey<TellBundle> TELL_BUNDLE =
            new BundleKey<>(
                    "frontiermode:tell_bundle",
                    TellBundle.class
            );

    public static final FixtureKey<BossTellFixture> BOSS_TELL =
            new FixtureKey<>(
                    "frontiermode:boss_tell_fixture",
                    BossTellFixture.class
            );

    public static final JigKey<LevelJig> TELL_JIG =
            new JigKey<>(
                    "frontiermode:tell_jig",
                    LevelJig.class
            );

    // The compass's saved bundle, on TELL_JIG and in the End alone: the last gateway each player was near out there. See
    // wiki/frontiermode/architecture/special-compass.md#enchanted-in-the-end for the design.

    public static final BundleKey<LastGatewayBundle> LAST_GATEWAY_BUNDLE =
            new BundleKey<>(
                    "frontiermode:last_gateway_bundle",
                    LastGatewayBundle.class
            );

    public static final FixtureKey<LastGatewayFixture> LAST_GATEWAY =
            new FixtureKey<>(
                    "frontiermode:last_gateway_fixture",
                    LastGatewayFixture.class
            );

    // The Keeper's own records -- KeeperFixture in KeeperBundle on KEEPER_JIG, a
    // LevelJig of its own beside BOSS_JIG. See KeeperModule.init() for the registration and
    // wiki/frontiermode/architecture/keeper.md#the-keeper-record for the design.

    public static final BundleKey<KeeperBundle> KEEPER_BUNDLE =
            new BundleKey<>(
                    "frontiermode:keeper_bundle",
                    KeeperBundle.class
            );

    public static final FixtureKey<KeeperFixture> KEEPER =
            new FixtureKey<>(
                    "frontiermode:keeper_fixture",
                    KeeperFixture.class
            );

    public static final JigKey<LevelJig> KEEPER_JIG =
            new JigKey<>(
                    "frontiermode:keeper_jig",
                    LevelJig.class
            );


    // The Sentinel module's jig -- SentinelFixture (the synced record of the Sentinels present) in
    // SentinelBundle on SENTINEL_JIG, BOTH, networked and not persisted, with SentinelPresence on the server and the
    // client Trinket. Its own jig so Sentinel churn never resends the boss records. See SentinelModule.init() for the
    // registration and wiki/frontiermode/architecture/sentinels.md#sentinelfixture-the-synced-record for the design.

    public static final BundleKey<SentinelBundle> SENTINEL_BUNDLE =
            new BundleKey<>(
                    "frontiermode:sentinel_bundle",
                    SentinelBundle.class
            );

    public static final FixtureKey<SentinelFixture> SENTINEL =
            new FixtureKey<>(
                    "frontiermode:sentinel_fixture",
                    SentinelFixture.class
            );

    public static final JigKey<LevelJig> SENTINEL_JIG =
            new JigKey<>(
                    "frontiermode:sentinel_jig",
                    LevelJig.class
            );


    // Every ingress below is built by its own <Name>Ingress.build() in each line folder, and each line's mod entry
    // registers it (registerIngresses()).

    // The bosstell ingress, which carries CompassPickup and its one consumer.

    public static final IngressKey BOSSTELL_INGRESS =
            new IngressKey("frontiermode:bosstell");

    // The structure ingress, which carries CairnCapBroken and its one consumer.

    public static final IngressKey STRUCTURE_INGRESS =
            new IngressKey("frontiermode:structure");

    // StructureModule's own bundle, fixture and jig (the Cairn) -- not BossBundle,
    // not BossTellModule's bundle. See StructureModule.init()
    // for the schema/config wiring and wiki/frontiermode/architecture/cairn.md for the design.

    public static final BundleKey<StructureBundle> STRUCTURE_BUNDLE =
            new BundleKey<>(
                    "frontiermode:structure_bundle",
                    StructureBundle.class
            );

    public static final FixtureKey<CairnFixture> CAIRN =
            new FixtureKey<>(
                    "frontiermode:cairn_fixture",
                    CairnFixture.class
            );

    public static final JigKey<LevelJig> STRUCTURE_JIG =
            new JigKey<>(
                    "frontiermode:structure_jig",
                    LevelJig.class
            );

    // The spawn coordination ingress, which carries MobSpawnFinalizing and its one consumer.

    public static final IngressKey SPAWN_COORDINATION =
            new IngressKey("frontiermode:spawn_coordination");

    // The admin ingress, which carries the five admin module events.

    public static final IngressKey ADMIN_INGRESS =
            new IngressKey("frontiermode:admin");

    // The Info report's ingresses, one per module that adds a line to it.

    public static final IngressKey BOSS_INGRESS =
            new IngressKey("frontiermode:boss");

    // The Keeper's ingress, which carries the consumer of Border's BorderChangeRequest, the module events the Keeper's
    // mob abilities hear, and the right-click on a pad heart.

    public static final IngressKey KEEPER_INGRESS =
            new IngressKey("frontiermode:keeper");

    // The Sentinel module's ingress, which carries its consumers of the Keeper's KeeperCreated, KeeperHit and
    // KeeperDefeated and of the Info report's InfoRequest.

    public static final IngressKey SENTINEL_INGRESS =
            new IngressKey("frontiermode:sentinel");

    // Core's ingress, which carries HitboxResize and its one consumer.

    public static final IngressKey CORE_INGRESS =
            new IngressKey("frontiermode:core");

    // The Border ingress, which carries the Info report's InfoRequest consumer and the loader's player respawn,
    // translated into SicknessRespawn.

    public static final IngressKey BORDER_INGRESS =
            new IngressKey("frontiermode:border");

    // The feral ingress also carries HostileJoining, WildsPlacementCheck, WildsPositionCheck, FeralDrops and
    // FeralExperience with their consumers. The player tick is FeralPlayerTick, a Trinket on the player host, so no
    // jig.

    public static final IngressKey FERAL_INGRESS =
            new IngressKey("frontiermode:feral");

    // The difficulty ingress also carries MobJoining, LadderHit and WolfTaming with their consumers.

    public static final IngressKey DIFFICULTY_INGRESS =
            new IngressKey("frontiermode:difficulty");

    // The diorite ingress, which carries BlockStripped and its one consumer.

    public static final IngressKey DIORITE_INGRESS =
            new IngressKey("frontiermode:diorite");

    // The advancements ingress, which installs the module's consumers and translates a player's damage into
    // PlayerHurtByMob. Wired in each line's AdvancementsIngress and registered server side by its mod entry.

    public static final IngressKey ADVANCEMENTS_INGRESS =
            new IngressKey("frontiermode:advancements");

    // The siting ingress, which carries WorldSpawnChoosing and its one consumer, the starting-site search.

    public static final IngressKey SITING_INGRESS =
            new IngressKey("frontiermode:siting");

    private FrontierKeys() {}
}
