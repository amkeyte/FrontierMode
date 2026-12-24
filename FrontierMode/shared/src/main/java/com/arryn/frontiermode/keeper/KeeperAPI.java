package com.arryn.frontiermode.keeper;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.border.common.fixture.Border;
import com.arryn.frontiermode.border.common.fixture.BordersPathFacet;
import com.arryn.frontiermode.boss.ArmorReading;
import com.arryn.frontiermode.boss.BossAPI;
import com.arryn.frontiermode.boss.common.fixture.BossFixture;
import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import com.arryn.frontiermode.difficulty.server.DifficultyAPI;
import com.arryn.frontiermode.keeper.common.fixture.KeeperCreation;
import com.arryn.frontiermode.keeper.common.fixture.KeeperFixture;
import com.arryn.frontiermode.keeper.common.fixture.KeeperRecord;
import com.arryn.frontiermode.keeper.common.fixture.PadRecord;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.jig.guts.SatchelException;
import com.arryn.satchel.common.jig.level.LevelJig;
import com.arryn.satchel.common.jig.level.LevelScope;
import com.arryn.satchel.common.util.Ids;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * The Keeper's public surface (wiki/frontiermode/architecture/keeper.md § KeeperAPI), which the compass, the
 * Cairn, the Tell module, the Sentinel module and the Info report use instead of reaching into
 * {@code BossAPI} for Keeper concepts. Mirrors {@code BossAPI}'s "standby, don't crash" discipline.
 */
public final class KeeperAPI {

    /** The Keeper's player-facing name, which LogFilters also matches in vanilla's death log line. */
    public static final String BOSS_NAME = "Amethyst Keeper";

    private KeeperAPI() {
    }

    /**
     * The level's {@link KeeperFixture}, or empty when Satchel is not ready yet (the same "standby, don't
     * crash" entry point as {@code BossAPI.bosses}).
     */
    public static Optional<KeeperFixture> keepers(Level level) {
        if (!Satchel.isReady()) {
            OUT.debug("[Keeper] keepers(): Satchel not ready yet -> Optional.empty level="
                    + level.dimension().location());
            return Optional.empty();
        }

        LevelScope scope = new LevelScope(level);

        var infoOpt = Satchel.tryReadyScopeInfo(FrontierKeys.KEEPER_JIG, scope);
        if (infoOpt.isEmpty()) {
            OUT.debug("[Keeper] keepers(): scope not ready -> Optional.empty level="
                    + level.dimension().location());
            return Optional.empty();
        }

        try {
            LevelJig jig = (LevelJig) Satchel.require().requireJigInfo(FrontierKeys.KEEPER_JIG).jig;
            return jig.getOrCreate(scope, FrontierKeys.KEEPER_BUNDLE).get(FrontierKeys.KEEPER);
        } catch (RuntimeException e) {
            throw new SatchelException.AccessFailed(
                    "Failed to resolve KeeperFixture for level " + level.dimension().location(), e);
        }
    }

    /**
     * A Keeper's progression number -- what players are told is its "level" -- is its home Border's path
     * position, not its layer (keeper.md § The Keeper record). Falls back to {@code layer} for a Keeper with no
     * path position (hand-placed, or attached to an off-path Border), so it still has a number to show.
     */
    public static int pathPositionOf(KeeperRecord record) {
        return record.pathPosition().orElse(record.layer());
    }

    /**
     * The armor capability a player needs to beat {@code record}'s Keeper as balanced, on Difficulty's scale of 0 to
     * 1 (keeper.md § Armor answers back): the {@code keeper-capability} row at the record's path position, rising
     * past 20.
     */
    public static double expectedCapability(KeeperRecord record) {
        return expectedCapability(pathPositionOf(record));
    }

    /**
     * The same expectation by a number (keeper.md § KeeperAPI): a Keeper's path position, or a layer's number for
     * ground, which is how the Diorite Striker reads it. 0 below 1, and rising past 20.
     */
    public static double expectedCapability(int position) {
        return position < 1 ? 0.0 : KeeperBodies.expectedCapability(position);
    }

    /**
     * The reading a Sentinel takes at a hit (keeper.md § KeeperAPI): the Keeper's rule applied to {@code player}
     * alone, their armor capability against the Keeper's expected capability. {@code null} for no player answers
     * {@link ArmorReading#BASE}. Empty when no Keeper record has {@code bossId}.
     */
    public static Optional<ArmorReading> armorReadingFor(Level level, UUID bossId, Player player) {
        return keepers(level).flatMap(fixture -> fixture.get(bossId)).map(keeper -> player == null
                ? ArmorReading.BASE
                : KeeperKind.reading(keeper, DifficultyAPI.armorCapability(player)));
    }

    /** The pad whose box holds {@code pos} (keeper/pad.md § The pad record). */
    public static Optional<PadRecord> padAt(Level level, BlockPos pos) {
        return keepers(level).flatMap(fixture -> fixture.padAt(pos));
    }

    /**
     * Whether {@code state} is one of the four Galena blocks a pad is built of, lit or dark (keeper/pad.md § The pad's
     * blocks). The pad heart is not one.
     */
    public static boolean isGalena(BlockState state) {
        return KeeperRegisters.isVeined(state);
    }

    /**
     * {@code border}'s 1-based position on {@code level}'s path -- the value a Keeper record copies once at
     * creation. Empty if the Border is not on the path (or the path isn't resolvable yet).
     */
    public static OptionalInt pathPositionOf(Level level, Border border) {
        int index = BorderAPI.PATH(level).map(path -> path.indexOf(border.id())).orElse(-1);
        return index < 0 ? OptionalInt.empty() : OptionalInt.of(index + 1);
    }

    /**
     * Is {@code record} a milestone Keeper -- the one on the last Border of a growth wave (keeper.md §
     * Milestone Keepers)? Reads the record's own path position, never the layer fallback: a Keeper with no path
     * position closes no wave, so is never a milestone.
     */
    public static boolean isMilestone(KeeperRecord record) {
        if (record.pathPosition().isEmpty()) {
            return false;
        }
        return BorderAPI.waveStep(record.pathPosition().getAsInt()) == BorderAPI.waveLength();
    }

    /**
     * Resolves the Keeper at the level's current {@code BordersPathFacet} tip -- "Intuition/Resonance resolve
     * 'the current Path Tip' exactly once, at lock time, to get a boss identity" per special-compass.md's "One
     * shared core" section. A Border can carry more than one Keeper (themed multi-mob encounters share one
     * {@code borderId}); this returns any one alive match. Empty if the level has no path yet, no tip, or the
     * tip Border has no living Keeper.
     */
    public static Optional<UUID> pathTipBossId(Level level) {
        Optional<KeeperFixture> keepersOpt = keepers(level);
        Optional<BossFixture> bossesOpt = BossAPI.bosses(level);
        if (keepersOpt.isEmpty() || bossesOpt.isEmpty()) {
            return Optional.empty();
        }
        Optional<UUID> tipBorderId = BorderAPI.PATH(level).flatMap(BordersPathFacet::tip).map(Border::id);
        if (tipBorderId.isEmpty()) {
            return Optional.empty();
        }

        BossFixture bosses = bossesOpt.get();
        return keepersOpt.get().all().stream()
                .filter(k -> k.borderId().equals(tipBorderId))
                .map(KeeperRecord::bossId)
                .filter(id -> bosses.get(id).map(BossRecord::alive).orElse(false))
                .findFirst();
    }

    /**
     * The home position of the living Keeper at the level's path tip: the pad an Amethyst Eye flies toward
     * (amethyst-eye.md § The target). It is {@link #pathTipBossId}'s boss and that boss's base
     * {@code BossRecord.position()}, never the live body's, so a Keeper that has wandered, or whose chunk is not
     * loaded, does not change the answer. Empty when there is no living tip Keeper yet, when its position is still
     * pending, or when the level has no path or is not the Keeper's.
     */
    public static Optional<BlockPos> pathTipPad(Level level) {
        Optional<UUID> bossId = pathTipBossId(level);
        Optional<BossFixture> bossesOpt = BossAPI.bosses(level);
        if (bossId.isEmpty() || bossesOpt.isEmpty()) {
            return Optional.empty();
        }
        return bossesOpt.get().get(bossId.get()).filter(BossRecord::positioned).map(BossRecord::position);
    }

    /**
     * Creates the Keeper for a progression {@code border}: the base {@code create("keeper", ...)}, whose kind
     * hook writes the {@code KeeperRecord}. {@code layer} and the path position are copied once from
     * {@code border} and never re-read. Posts {@link KeeperCreated} once the record exists, which the modules
     * downstream of the Keeper answer with their own paired steps. Returns empty on a rejection (a layer below 1)
     * or when the boss data is not resolvable yet, logged.
     */
    public static Optional<BossRecord> createBoss(Level level, Border border) {
        Optional<BossFixture> fixtureOpt = BossAPI.bosses(level);
        if (fixtureOpt.isEmpty()) {
            OUT.warn("[Keeper] createBoss(): BossFixture not available for level "
                    + level.dimension().location() + " -- border " + Ids.shortId(border.id())
                    + " gets no Keeper.");
            return Optional.empty();
        }

        Optional<BossRecord> created = fixtureOpt.get().CRUD.create(KeeperKind.KEY,
                new KeeperCreation(border.layer(), Optional.of(border.id()), pathPositionOf(level, border)));
        created.ifPresent(record ->
                Satchel.require().eventBus().post(new KeeperCreated(level, record.bossId(), border.id())));
        return created;
    }
}
