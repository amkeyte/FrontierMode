package com.arryn.frontiermode.keeper;

import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.border.common.fixture.Border;
import com.arryn.frontiermode.border.common.fixture.BordersCrudFacet;
import com.arryn.frontiermode.border.common.fixture.BordersPathFacet;
import com.arryn.frontiermode.border.common.fixture.Result;
import com.arryn.frontiermode.boss.ArmorAnswer;
import com.arryn.frontiermode.boss.ArmorReading;
import com.arryn.frontiermode.boss.BodyScale;
import com.arryn.frontiermode.boss.Boss;
import com.arryn.frontiermode.boss.BossAPI;
import com.arryn.frontiermode.boss.CreditTally;
import com.arryn.frontiermode.boss.server.HealthBar;
import com.arryn.frontiermode.boss.Leash;
import com.arryn.frontiermode.boss.Persistent;
import com.arryn.frontiermode.boss.Recovery;
import com.arryn.frontiermode.boss.common.BossCreation;
import com.arryn.frontiermode.boss.common.BossDeath;
import com.arryn.frontiermode.boss.common.BossKind;
import com.arryn.frontiermode.boss.common.CreateOutcome;
import com.arryn.frontiermode.boss.common.DefeatCause;
import com.arryn.frontiermode.boss.common.DefeatOutcome;
import com.arryn.frontiermode.boss.common.DeathVerdict;
import com.arryn.frontiermode.boss.common.SiteOutcome;
import com.arryn.frontiermode.boss.common.Spawned;
import com.arryn.frontiermode.boss.common.fixture.BossFixture;
import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import com.arryn.frontiermode.difficulty.server.DifficultyAPI;
import com.arryn.frontiermode.keeper.common.BossMobTypes;
import com.arryn.frontiermode.keeper.common.OldPads;
import com.arryn.frontiermode.keeper.common.PadKits;
import com.arryn.frontiermode.keeper.common.fixture.KeeperCreation;
import com.arryn.frontiermode.keeper.common.fixture.KeeperFixture;
import com.arryn.frontiermode.keeper.common.fixture.KeeperRecord;
import com.arryn.frontiermode.keeper.common.fixture.PadRecord;
import com.arryn.frontiermode.keeper.server.AmethystGrowth;
import com.arryn.frontiermode.keeper.server.KeeperLoot;
import com.arryn.frontiermode.keeper.server.KeeperPads;
import com.arryn.frontiermode.keeper.server.KeeperSetup;
import com.arryn.frontiermode.keeper.server.PadBuilder;
import com.arryn.frontiermode.siting.SitingAPI;
import com.arryn.frontiermode.siting.common.GroundSurvey;
import com.arryn.frontiermode.siting.common.SurveyState;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.trinket.DynamicTrinket;
import com.arryn.satchel.common.tunable.Tunable;
import com.arryn.satchel.common.util.Ids;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The Keeper's {@link BossKind} (wiki/frontiermode/architecture/keeper.md): key {@value #KEY}. It writes and
 * drops the Keeper's own {@link KeeperRecord}, answers whether an entry is whole, and supplies the base
 * lifecycle's hooks: where the Keeper goes, how its site is prepared, what it spawns, whether a death is a
 * defeat, and what a defeat does.
 */
public final class KeeperKind implements BossKind {

    /** The kind key a Keeper's base record names. */
    public static final String KEY = "keeper";

    // How near the heart a player has to be to earn a pad finish.
    private static final double PAD_FINISH_EARN_RADIUS = 40.0;

    @Override
    public String key() {
        return KEY;
    }

    /**
     * Writes the {@link KeeperRecord} for {@code bossId}, with the body chosen once here so a Keeper that
     * respawns after a non-player death keeps it. Refuses {@code layer < 1}: a Border may hold layer 0, a
     * Keeper may not.
     */
    @Override
    public CreateOutcome onCreate(Level level, UUID bossId, BossCreation args) {
        if (!(args instanceof KeeperCreation creation)) {
            throw new IllegalArgumentException("[Keeper] onCreate(): expected KeeperCreation, got "
                    + (args == null ? "null" : args.getClass().getName()));
        }
        if (creation.layer() < 1) {
            OUT.warn("[Keeper] onCreate(): rejected -- layer " + creation.layer()
                    + " is below 1; layers start at 1.");
            return CreateOutcome.REJECTED;
        }

        Optional<KeeperFixture> keepersOpt = KeeperAPI.keepers(level);
        if (keepersOpt.isEmpty()) {
            OUT.warn("[Keeper] onCreate(): KeeperFixture not available for level "
                    + level.dimension().location() + " -- no Keeper record written for bossId="
                    + Ids.shortId(bossId));
            return CreateOutcome.REJECTED;
        }

        String body = KeeperBodies.chooseBody(creation.pathPosition().orElse(creation.layer()));
        keepersOpt.get().add(new KeeperRecord(
                bossId, creation.layer(), creation.pathPosition(), body, creation.borderId(), null, null));
        return CreateOutcome.CREATED;
    }

    @Override
    public boolean isComplete(Level level, UUID bossId) {
        return KeeperAPI.keepers(level).map(keepers -> keepers.get(bossId).isPresent()).orElse(false);
    }

    /**
     * Drops the {@link KeeperRecord} and, when the removed Keeper's Border is still on the path, marks it
     * pending attach, the sanctioned wait-state {@code /boss attach} clears. A hand-placed
     * off-path Keeper (no {@code borderId}) skips that step, and so does a Border removed from the path some
     * other way, which shouldn't be queued for an attach that no longer makes sense.
     */
    @Override
    public void onRemoved(Level level, UUID bossId) {
        Optional<KeeperFixture> keepersOpt = KeeperAPI.keepers(level);
        if (keepersOpt.isEmpty()) {
            OUT.warn("[Keeper] onRemoved(): KeeperFixture not available for level " + level.dimension().location()
                    + " -- the Keeper record for bossId=" + Ids.shortId(bossId) + " is not dropped.");
            return;
        }

        KeeperFixture keepers = keepersOpt.get();
        keepers.remove(bossId).flatMap(KeeperRecord::borderId).ifPresent(borderId -> {
            if (isOnPath(level, borderId)) {
                keepers.addPendingAttach(borderId);
            }
        });
    }

    /** A Keeper stays in the world on Peaceful, in its own body (keeper.md § Peaceful: harmless, finished at its pad). */
    @Override
    public boolean staysOnPeaceful() {
        return true;
    }

    /**
     * The Keeper's place in its home Border, which is found by {@code layer}: the anchor that scores best there, or an
     * old pad near it (keeper/creation.md § Placement). Empty until that Border exists, and while the search is under
     * way: a call is one step of it. When it ends the anchor is on the record, and its bookkeeping on the fixture is
     * dropped.
     */
    @Override
    public Optional<BlockPos> positionReady(Level level, UUID bossId) {
        Optional<KeeperFixture> keepersOpt = KeeperAPI.keepers(level);
        if (keepersOpt.isEmpty()) {
            return Optional.empty();
        }
        KeeperFixture keepers = keepersOpt.get();
        Optional<KeeperRecord> keeperOpt = keepers.get(bossId);
        if (keeperOpt.isEmpty()) {
            return Optional.empty();
        }
        Optional<Border> borderOpt = resolveHomeBorder(level, keeperOpt.get().layer());
        if (borderOpt.isEmpty()) {
            return Optional.empty();
        }

        Optional<BlockPos> found = KeeperPlacement.searchStep(level, borderOpt.get(), keepers, keeperOpt.get());
        if (found.isPresent()) {
            keepers.endSearch(bossId);
        }
        return found;
    }

    /**
     * Builds the Keeper's pad of Galena, or takes over the old one its position is on (keeper/pad.md), so the entity
     * never materializes over nothing. Taking one over lights its veins and changes nothing else. Once
     * per record: a respawned Keeper returns onto the pad already there rather than building it again, which would
     * delete anything a player built around the spot. It waits while a survey gets the pad's land, which may never have
     * been built and may have nobody near it, and is ready in the same call where all of it is loaded. The survey is open
     * until {@link #spawn}, and is the same whether or not the pad stands. A milestone Keeper's reaches farther, for the
     * amethyst growth that comes with its pad (keeper/growth.md). On Peaceful too the Keeper is spawned, since it stays
     * there.
     */
    @Override
    public SiteOutcome prepareSite(Level level, UUID bossId, BlockPos position) {
        Optional<KeeperFixture> keepersOpt = KeeperAPI.keepers(level);
        Optional<KeeperRecord> keeperOpt = keepersOpt.flatMap(keepers -> keepers.get(bossId));
        if (keeperOpt.isEmpty()) {
            return SiteOutcome.WAIT;
        }
        KeeperFixture keepers = keepersOpt.get();
        KeeperRecord keeper = keeperOpt.get();
        boolean milestone = KeeperAPI.isMilestone(keeper);
        int reach = milestone ? AmethystGrowth.REACH + 1 : KeeperPlacement.PAD_REACH;
        GroundSurvey land = keepers.survey(bossId)
                .orElseGet(() -> keepers.keepSurvey(bossId, SitingAPI.survey(level, position, reach)));
        if (land.poll() != SurveyState.READY) {
            return SiteOutcome.WAIT;
        }
        if (keeper.platformBuilt()) {
            return SiteOutcome.READY;
        }
        // A milestone Keeper's growth stays inside its Border, so the site waits for that as the search did.
        Optional<Border> home = resolveHomeBorder(level, keeper.layer());
        if (milestone && home.isEmpty()) {
            return SiteOutcome.WAIT;
        }
        BlockPos center = position.below();
        PadKits kits = KeeperPads.read(level);
        // The search answers a position on an old pad only for one that fits. A tiny Border can put a new pad's center on
        // an old one that does not, and there a new pad is built.
        Optional<PadRecord> old = keepers.pad(center)
                .filter(pad -> OldPads.fits(pad, milestone, KeeperPads.core(kits, keeper)));
        if (old.isPresent()) {
            PadBuilder.setLit(level, old.get(), true);
            keepers.setPadLit(center, true);
            OUT.info("[Keeper] prepareSite(): took over the pad at " + center + " for bossId=" + Ids.shortId(bossId));
        } else {
            PadRecord pad = PadBuilder.build(level, center, keeper, kits);
            keepers.addPad(pad);
            OUT.info("[Keeper] prepareSite(): built a pad " + pad.width() + " wide for bossId=" + Ids.shortId(bossId)
                    + " centered at " + center);
            if (milestone) {
                AmethystGrowth.place(level, pad, home.get());
            }
        }
        keepers.setPlatform(bossId, center);
        return SiteOutcome.READY;
    }

    /**
     * The Keeper's body, spawned with vanilla setup and then the Keeper's own steps, and its size
     * ({@code keeperScale}) for the base to store. The pad's land is let go whether or not the body could be added.
     */
    @Override
    public Optional<Spawned> spawn(Level level, UUID bossId, BlockPos position) {
        Optional<KeeperFixture> keepersOpt = KeeperAPI.keepers(level);
        Optional<KeeperRecord> keeperOpt = keepersOpt.flatMap(keepers -> keepers.get(bossId));
        if (keeperOpt.isEmpty()) {
            return Optional.empty();
        }
        KeeperRecord keeper = keeperOpt.get();
        Optional<Spawned> spawned = KeeperSetup.materialize(level, position, keeper)
                .map(mob -> new Spawned(mob, KeeperBodies.keeperScale(keeper)));
        keepersOpt.get().releaseSurvey(bossId);
        return spawned;
    }

    /**
     * A defeat needs a credited player, and the players' own damage must add up to {@code keeperPlayerShare}
     * of the Keeper's maximum health: allies, a raid, lava or another mob can finish a Keeper but
     * not carry the fight. Counted against maximum health, so a Keeper that healed simply needs more hits.
     */
    @Override
    public DeathVerdict judgeDeath(Level level, UUID bossId, BossDeath death) {
        if (!death.playerCredited()) {
            return DeathVerdict.LOSS;
        }
        double share = new Tunable("keeperPlayerShare", 0f, 1f, 0.5f).floatValue();
        if (death.playerDamage() < share * death.maxHealth()) {
            OUT.info("[Keeper] judgeDeath(): boss at " + death.position()
                    + " died with a player credited, but players dealt under " + share
                    + " of its maximum health -- counted as a non-player death.");
            return DeathVerdict.LOSS;
        }
        return DeathVerdict.DEFEAT;
    }

    /**
     * The Keeper's defeat cascade (keeper.md § Defeat), for every defeat path: a death in combat (where it fell, its
     * body, the credited player), a pad finish (a given defeat, on its pad, with the clicker as the credited player) and
     * a forced one, {@code /boss defeat} (the record's own position, no body, no player). It posts
     * {@link KeeperDefeated} first, for the Sentinel module to queue its Sentinels' kill and the Advancements module to
     * grant its earners; a defeat with a credited player plays {@link DefeatMoment}'s burst, queues its chime and shatters
     * a milestone Keeper's amethyst growth in between; the pad's heart, if there is one, poofs back to pad floor whatever follows; the defeat
     * loot is paid at the last-standing point, to a credited player only; and an on-path Keeper that is the last
     * standing on its Border grows the Frontier from its anchor (not from its pad, which may be an old one near by, and
     * not from {@code where}: an anchor is inside its own Border and the next radius is never smaller, so the new Border
     * always overlaps the last) and creates the next Keeper (whose
     * {@link KeeperCreated} the Tell and Sentinel modules answer with their curves). A hand-placed off-path Keeper (no
     * {@code borderId}) grows nothing. A Keeper defeated before it had a body may still have its pad's land on the way,
     * which is let go. The outcome says what happened, in the Keeper's words and with its level, for whoever asked for
     * the defeat; the combat path ignores it.
     */
    @Override
    public DefeatOutcome onDefeat(Level level, UUID bossId, BlockPos where, Optional<Mob> body,
                                  Optional<Player> credited, DefeatCause cause) {
        Optional<KeeperFixture> keepersOpt = KeeperAPI.keepers(level);
        keepersOpt.ifPresent(keepers -> keepers.releaseSurvey(bossId));

        Optional<KeeperRecord> onPad = keeper(level, bossId).filter(KeeperRecord::platformBuilt);
        Optional<BlockPos> heart = onPad.map(KeeperRecord::platformPos);
        Satchel.require().eventBus().post(new KeeperDefeated(level, bossId, credited, body,
                earners(level, heart, credited, cause)));
        // The fall's burst and chime (keeper.md § The fall) play when a player is credited, whether or not growth waits.
        if (credited.isPresent()) {
            DefeatMoment.play(level, where, body);
            onPad.filter(KeeperAPI::isMilestone)
                    .ifPresent(milestone -> AmethystGrowth.shatter(level, milestone.platformPos()));
        }
        heart.ifPresent(center -> PadHeart.poof(level, center));

        Optional<BossFixture> bossesOpt = BossAPI.bosses(level);
        Optional<KeeperRecord> keeperOpt = keepersOpt.flatMap(keepers -> keepers.get(bossId));
        if (bossesOpt.isEmpty() || keepersOpt.isEmpty() || keeperOpt.isEmpty()) {
            OUT.warn("[Keeper] onDefeat(): boss or Keeper data not available for level "
                    + level.dimension().location() + " -- nothing paid or grown for bossId=" + Ids.shortId(bossId));
            return new DefeatOutcome(false, "its boss or Keeper data is not available for this level yet --"
                    + " nothing paid or grown.");
        }
        BossFixture bosses = bossesOpt.get();
        KeeperFixture keepers = keepersOpt.get();
        KeeperRecord keeper = keeperOpt.get();
        String fallen = "level " + KeeperAPI.pathPositionOf(keeper);

        // On-path gate: a hand-placed off-path boss never triggers growth. An on-path boss only
        // triggers growth once it's the last living sibling on that border.
        Optional<UUID> borderId = keeper.borderId();
        boolean lastStanding = borderId.isEmpty() || !keepers.anyAliveWithBorderId(bosses, borderId.get());

        // The defeat reward (KeeperLoot, keeper.md § Defeat loot) pays out at the same last-standing point growth
        // itself gates on (trivially true for an off-path record), independent of whether growth
        // actually fires afterward. A forced defeat has no credited player and no body, so it pays nothing.
        if (lastStanding && credited.isPresent() && body.isPresent()) {
            grantDefeatLoot(keeper, credited.get(), body.get(), level);
        }

        if (borderId.isEmpty()) {
            return new DefeatOutcome(true, fallen + ", defeated -- it was never on-path (borderId empty), so"
                    + " there is no border growth to trigger.");
        }
        if (!lastStanding) {
            return new DefeatOutcome(true, fallen + ", defeated -- but another boss on border "
                    + Ids.shortId(borderId.get()) + " is still alive, so border growth is withheld until every boss on"
                    + " this border falls.");
        }

        // The anchor is set in the tick the position commits, and nothing without a position is defeated.
        BlockPos anchor = keeper.anchor();
        if (anchor == null) {
            throw new IllegalStateException("[Keeper] onDefeat(): the defeated Keeper bossId=" + bossId
                    + " has no anchor to grow from.");
        }
        Result result = BorderAPI.grow(level, anchor);

        if (!result.isSuccess()) {
            OUT.warn("[Keeper] onDefeat(): grow(" + anchor + ") failed for bossId="
                    + bossId + ": " + result.message() + " -- not calling createBoss.");
            return new DefeatOutcome(false, fallen + ", defeated -- but border growth failed: " + result.message());
        }

        // tells a new player what just happened -- the Keeper fell and the frontier grew.
        // Server-wide, and only once the Border has actually grown. Names the Keeper's level, its path
        // position.
        credited.ifPresent(player -> player.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("message.frontiermode.keeper_defeated", player.getDisplayName(),
                        KeeperAPI.pathPositionOf(keeper)), false));

        Optional<BossRecord> nextBoss = KeeperAPI.createBoss(level, result.border());

        // outcome.nextBoss() carries the real boss record (a border id and a boss id are different UUIDs), or is
        // honestly empty if createBoss itself couldn't resolve a fixture for it -- see its own warn log.
        String nextText = nextBoss
                .map(next -> Ids.shortId(next.bossId()) + keeper(level, next.bossId())
                        .map(nextKeeper -> " (level " + KeeperAPI.pathPositionOf(nextKeeper) + ")").orElse(""))
                .orElse("(none -- see server log)");
        return new DefeatOutcome(true, fallen + ", defeated -- border " + Ids.shortId(result.border().id())
                + " grown, next boss " + nextText + " queued.");
    }

    // Who earns the kill: after a fight the credited player, at a pad finish every player near the heart who is not a
    // spectator (the clicker among them), and nobody for a forced defeat, which has no credited player.
    private static List<Player> earners(Level level, Optional<BlockPos> heart, Optional<Player> credited,
                                        DefeatCause cause) {
        if (cause != DefeatCause.GIVEN) {
            return credited.map(List::of).orElse(List.of());
        }
        // A pad finish comes from a click on the heart, so the platform is built.
        Vec3 center = Vec3.atCenterOf(heart.orElseThrow());
        return level.players().stream()
                .filter(player -> !player.isSpectator()
                        && player.distanceToSqr(center) <= PAD_FINISH_EARN_RADIUS * PAD_FINISH_EARN_RADIUS)
                .<Player>map(player -> player)
                .toList();
    }

    /**
     * The Keeper's mob-side abilities (keeper.md § Abilities). The hitbox follows the record's scale on both sides; the
     * rest are the server's: the damage tally, the leash (the first Keeper has its own, shorter radius), recovery (a
     * hurt Keeper heals like the Wither), the armor answer (a hit lands at 1/m when the players' armor beats what the
     * Keeper's row expects), the health bar for a milestone Keeper, the Sentinels' defense, the three rules that
     * keep a live Keeper what it is (it never converts, takes no fire damage, and is left alone by allies), and the
     * two Peaceful ones (it takes no target, and its pad's center is the heart).
     */
    @Override
    public void subscribeAbilities(Level level, Boss boss, DynamicTrinket host) {
        host.subscribe(new BodyScale());
        if (!Satchel.isServer()) {
            return;
        }
        // The whole-entry rule makes a missing Keeper record impossible here, so one is a programming error.
        KeeperRecord keeper = keeper(level, boss.bossId()).orElseThrow(() -> new IllegalStateException(
                "[Keeper] subscribeAbilities(): no Keeper record for bossId=" + boss.bossId()));

        host.subscribe(new CreditTally(boss));
        double radius = KeeperAPI.pathPositionOf(keeper) <= 1 ? leashRadiusFirst() : Leash.standardRadius();
        host.subscribe(new Leash(boss, radius));
        host.subscribe(new Recovery(boss, recoverySeconds()));
        host.subscribe(new ArmorAnswer(boss, DifficultyAPI::armorAdjustmentOn,
                player -> armorReading(level, boss.bossId(), player)));
        if (KeeperAPI.isMilestone(keeper)) {
            host.subscribe(new HealthBar(boss, KeeperAPI.BOSS_NAME));
        }
        host.subscribe(new Defense(boss));
        host.subscribe(new NoConvert());
        host.subscribe(new FireAndSunProof());
        host.subscribe(new AllyTruce());
        host.subscribe(new Harmless());
        host.subscribe(new PadHeart(boss));
        host.subscribe(new GalenaPaths());
    }

    // Seconds a Keeper takes to recover from empty to full health: the Wither's own ratio, which heals 1 health a
    // second on a maximum of 300 (boss.md § The Recovery ability).
    private static int recoverySeconds() {
        return new Tunable("keeperRecoverySeconds", 30, 3600, 300).intValue();
    }

    // The Keeper's rule for ArmorAnswer (keeper.md § Armor answers back): the hitting player's armor capability
    // against the capability the Keeper's row expects. The record is read when the rule runs, not held from the
    // subscribe.
    private static ArmorReading armorReading(Level level, UUID bossId, Player player) {
        double capability = DifficultyAPI.armorCapability(player);
        // A living Keeper body always has its record (the whole-entry rule), so a missing one is a programming error.
        KeeperRecord keeper = keeper(level, bossId).orElseThrow(() -> new IllegalStateException(
                "[Keeper] armorReading(): no Keeper record for bossId=" + bossId));
        return reading(keeper, capability);
    }

    // The rule's arithmetic, shared with a Sentinel's reading (KeeperAPI.armorReadingFor): a player's capability
    // against what this Keeper expects, with the Keeper's counter.
    static ArmorReading reading(KeeperRecord keeper, double capability) {
        double expected = KeeperAPI.expectedCapability(keeper);
        return new ArmorReading(capability, DifficultyAPI.armorMultiplier(keeperArmorCounter(), capability, expected));
    }

    // How hard a Keeper counters armor that beats its row: the multiplier is this to the power of the capability's
    // lead over the expected one, and 1 turns it off for Keepers.
    private static double keeperArmorCounter() {
        return new Tunable("keeperArmorCounter", 1f, 20f, 4f).floatValue();
    }

    // The level 1 Keeper's own, shorter leash: a Rabbit is fast and small, and the first Border is radius 8, so the
    // standard radius lets it be kited far outside its own Border.
    private static int leashRadiusFirst() {
        return new Tunable("bossLeashRadiusFirst", 8, 512, 20).intValue();
    }

    /**
     * The Keeper's record-side abilities (keeper.md § Abilities): {@code Persistent} only, on the server. A
     * non-player death, a discard and a change of level return the Keeper to its home.
     */
    @Override
    public void subscribeRecordAbilities(Level level, Boss boss, DynamicTrinket host) {
        if (Satchel.isServer()) {
            host.subscribe(new Persistent(boss));
        }
    }

    /** The Keeper's bodies are the entity types in {@link BossMobTypes}, the union of the {@code keeper-bodies} table's. */
    @Override
    public boolean canBeBody(EntityType<?> type) {
        return BossMobTypes.isEligible(type);
    }

    @Override
    public boolean offersAttach() {
        return true;
    }

    /**
     * {@code /boss attach}: pairs a Keeper onto an existing boss-less path Border (keeper.md § Boss-less path layers
     * and attach). Creates it the normal way, which sets its {@code borderId}, then clears the Border from
     * {@code pendingAttach}. That clear is a no-op, not an error, if the Border wasn't actually pending: attach does
     * not require it to be. Empty if the layer is rejected (a Keeper needs layer 1 or more).
     */
    @Override
    public Optional<BossRecord> attachToBorder(Level level, Border border) {
        Optional<BossRecord> recordOpt = KeeperAPI.createBoss(level, border);
        recordOpt.ifPresent(record ->
                KeeperAPI.keepers(level).ifPresent(keepers -> keepers.removePendingAttach(border.id())));
        return recordOpt;
    }

    /**
     * The Keeper's defeat reward: vanilla-format loot tables rolled and dropped by {@link KeeperLoot}
     * (keeper.md § Defeat loot). Only reached for a player-credited defeat. A real item drop
     * at the death position, never a direct inventory insert, so it reads as a reward the player walks over
     * and picks up.
     */
    private static void grantDefeatLoot(KeeperRecord keeper, Player credited, Mob mob, Level level) {
        OUT.debug("[Keeper] grantDefeatLoot(): paying " + credited.getGameProfile().getName()
                + " for bossId=" + Ids.shortId(keeper.bossId()));
        KeeperLoot.pay(level, mob, keeper, credited);
    }

    private static Optional<KeeperRecord> keeper(Level level, UUID bossId) {
        return KeeperAPI.keepers(level).flatMap(keepers -> keepers.get(bossId));
    }

    private static Optional<Border> resolveHomeBorder(Level level, int layer) {
        Optional<BordersPathFacet> pathOpt = BorderAPI.PATH(level);
        Optional<BordersCrudFacet> crudOpt = BorderAPI.CRUD(level);
        if (pathOpt.isEmpty() || crudOpt.isEmpty()) {
            return Optional.empty();
        }
        BordersPathFacet path = pathOpt.get();
        BordersCrudFacet crud = crudOpt.get();

        for (UUID id : path.all()) {
            Optional<Border> borderOpt = crud.get(id);
            if (borderOpt.isPresent() && borderOpt.get().layer() == layer) {
                return borderOpt;
            }
        }
        return Optional.empty();
    }

    private static boolean isOnPath(Level level, UUID borderId) {
        return BorderAPI.PATH(level).map(path -> path.all().contains(borderId)).orElse(false);
    }
}
