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


/**
 * The mod's Satchel keys, every bundle, fixture, jig and ingress in one flat list. The comment above an entry, or above
 * a group wired the same way, says what it is for and where it is wired.
 */
public final class FrontierKeys {

    // The Border module's jig: BordersFixture in BordersBundle on BORDERS_JIG, a LevelJig. See BorderJig.build() for
    // the registration.
    // see wiki frontiermode/architecture/border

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

    // The Borders' intensity curves, a second fixture in BORDERS_BUNDLE. See BorderJig.build() for the registration.
    // see wiki frontiermode/architecture/border-curve

    public static final FixtureKey<BorderCurveFixture> CURVE =
            new FixtureKey<>(
                    "frontiermode:curve_fixture",
                    BorderCurveFixture.class
            );

    // The gains of the Wilds' low loop, synced to the client: a third fixture in BORDERS_BUNDLE. See BorderJig.build()
    // for the registration.
    // see wiki frontiermode/architecture/wilds § The low loop

    public static final FixtureKey<WildsLoopMixFixture> LOOP_MIX =
            new FixtureKey<>(
                    "frontiermode:loop_mix_fixture",
                    WildsLoopMixFixture.class
            );

    // Where each player stands against the Borders: BorderPlayerStatusFixture in BorderPlayerBundle on
    // BORDER_PLAYER_JIG, a PlayerJig. See BorderPlayerJig.build() for the registration.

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

    // The tell on the animals near a player out in the Wilds, a second fixture in BORDER_PLAYER_BUNDLE. See
    // BorderPlayerJig.build() for the registration.
    // see wiki frontiermode/architecture/wilds

    public static final FixtureKey<WildsTellFixture> WILDS_TELL =
            new FixtureKey<>(
                    "frontiermode:wilds_tell_fixture",
                    WildsTellFixture.class
            );

    // The Boss base's two jigs. BOSS_JIG is a LevelJig: one collection of records for a level, saved and networked.
    // BOSS_MOB_JIG is a MobJig for the abilities of each boss's body in the level, and has no bundle. See
    // BossModule.init() for the registration.
    // see wiki frontiermode/architecture/boss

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

    // The Tell module's jig: BossTellFixture in TellBundle on TELL_JIG, a LevelJig on the server only, which holds the
    // compass's bundle below too. See TellJigConfig for the registration.
    // see wiki frontiermode/architecture/discovery-systems § Environmental Tells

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

    // The compass's saved bundle, on TELL_JIG and in the End alone: the last gateway each player was near out there.
    // See TellJigConfig for the registration.
    // see wiki frontiermode/architecture/special-compass § Enchanted in the End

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

    // The Keeper module's jig: KeeperFixture in KeeperBundle on KEEPER_JIG, a LevelJig of its own beside BOSS_JIG. See
    // KeeperModule.init() for the registration.
    // see wiki frontiermode/architecture/keeper § The Keeper record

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


    // The Sentinel module's jig: SentinelFixture, the synced record of the Sentinels present, in SentinelBundle on
    // SENTINEL_JIG, a LevelJig on both sides, networked and not saved. A jig of its own, so that Sentinels coming and
    // going never send the boss records again. See SentinelModule.init() for the registration.
    // see wiki frontiermode/architecture/sentinels/records § SentinelFixture: the synced record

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


    // Each ingress is built by its own <Name>Ingress.build() in each line folder, and that line's mod entry registers
    // it (registerIngresses()).

    // The Tell module's ingress, which carries CompassPickup and its one consumer, and the consumer of KeeperCreated.

    public static final IngressKey BOSSTELL_INGRESS =
            new IngressKey("frontiermode:bosstell");

    // The structure ingress, which carries CairnCapBroken and its one consumer.

    public static final IngressKey STRUCTURE_INGRESS =
            new IngressKey("frontiermode:structure");

    // The Cairn's jig: CairnFixture in StructureBundle on STRUCTURE_JIG, a LevelJig. See StructureModule.init() for the
    // registration.
    // see wiki frontiermode/architecture/cairn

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

    // The Boss base's ingress, which carries the module events its mob abilities hear, a boss's death and its body's
    // join, the despawn check, and its line of the Info report.

    public static final IngressKey BOSS_INGRESS =
            new IngressKey("frontiermode:boss");

    // The Keeper's ingress, which carries the consumer of Border's BorderChangeRequest, the module events the Keeper's
    // mob abilities hear, the right-click on a pad heart, and its line of the Info report.

    public static final IngressKey KEEPER_INGRESS =
            new IngressKey("frontiermode:keeper");

    // The Sentinel module's ingress, which carries its spawn, join, conversion and damage events, its consumers of
    // KeeperCreated, KeeperHit and KeeperDefeated, a Sentinel's name in a death line, and its line of the Info report.

    public static final IngressKey SENTINEL_INGRESS =
            new IngressKey("frontiermode:sentinel");

    // Core's ingress, which carries HitboxResize, PlayerDying, PetDying and ProjectileJoining with their consumers.

    public static final IngressKey CORE_INGRESS =
            new IngressKey("frontiermode:core");

    // The Border ingress, which carries SicknessRespawn, WildsBedUse and its line of the Info report.

    public static final IngressKey BORDER_INGRESS =
            new IngressKey("frontiermode:border");

    // The Feral ingress, which carries HostileJoining, WildsPlacementCheck, WildsPositionCheck, FeralDrops,
    // FeralExperience and FeralTakingDamage with their consumers, a Feral mob's name in a death line, and its line of
    // the Info report.

    public static final IngressKey FERAL_INGRESS =
            new IngressKey("frontiermode:feral");

    // The difficulty ingress, which carries MobJoining, LadderHit and WolfTaming with their consumers, and its line of
    // the Info report.

    public static final IngressKey DIFFICULTY_INGRESS =
            new IngressKey("frontiermode:difficulty");

    // The diorite ingress, which carries BlockStripped and its one consumer.

    public static final IngressKey DIORITE_INGRESS =
            new IngressKey("frontiermode:diorite");

    // The advancements ingress, which carries PlayerHurtByMob and the module's consumers.

    public static final IngressKey ADVANCEMENTS_INGRESS =
            new IngressKey("frontiermode:advancements");

    // The siting ingress, which carries WorldSpawnChoosing and its one consumer, the starting-site search.

    public static final IngressKey SITING_INGRESS =
            new IngressKey("frontiermode:siting");

    private FrontierKeys() {}
}
