package com.arryn.frontiermode.keeper;

import com.arryn.frontiermode.border.BorderChangeRequest;
import com.arryn.frontiermode.boss.Boss;
import com.arryn.frontiermode.boss.BossAPI;
import com.arryn.frontiermode.boss.common.DefeatOutcome;
import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import com.arryn.frontiermode.core.InfoRequest;
import com.arryn.frontiermode.keeper.common.fixture.KeeperFixture;
import com.arryn.frontiermode.keeper.common.fixture.KeeperRecord;
import com.arryn.satchel.common.ingress.GlobalConsumers;
import com.arryn.satchel.common.util.Ids;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.UUID;

/**
 * The Keeper's global consumers, written once for both lines: one consumer of Border's {@link BorderChangeRequest},
 * which refuses the removal of a Border that has a Keeper, one of the Info report's {@link InfoRequest}, which adds the
 * {@code keeper:} line, and one of {@link PadHeartUse}, the click that finishes a Keeper on Peaceful. The events the
 * Keeper's mob abilities hear, {@link KeeperConversion}, {@link KeeperTargetChange} and {@link KeeperTakesTarget}, are
 * heard on the boss's own scope. Each line's {@code KeeperIngress} installs these.
 */
// see wiki frontiermode/architecture/keeper/code-map § Class map
public final class KeeperConsumers {

    private KeeperConsumers() {
    }

    /** A fresh set of consumers: build one in the ingress's side-keyed factory. */
    public static GlobalConsumers declare() {
        GlobalConsumers declared = new GlobalConsumers();
        declared.listenForAll(BorderChangeRequest.class, KeeperConsumers::onBorderChangeRequest);
        declared.listenForAll(InfoRequest.class, KeeperConsumers::onInfo);
        declared.listenForAll(PadHeartUse.class, KeeperConsumers::onPadHeartUse);
        return declared;
    }

    /**
     * A right-click on a pad heart. On Peaceful, with a living Keeper behind it, the click is cancelled and the Keeper
     * is finished where the heart is: a given defeat, which does not go through while the Keeper's body is not loaded.
     * Off Peaceful, or with no living Keeper behind it, the heart turns to pad floor and the click goes on.
     */
    // see wiki frontiermode/architecture/keeper/pad § The click: PadHeartUse
    private static void onPadHeartUse(PadHeartUse use) {
        Level level = use.player().level();
        BlockPos heart = use.heart();
        Optional<KeeperFixture> keepers = KeeperAPI.keepers(level);
        if (keepers.isEmpty()) {
            return;
        }
        Optional<UUID> living = keepers.get().all().stream()
                .filter(keeper -> keeper.platformBuilt() && keeper.platformPos().equals(heart))
                .map(KeeperRecord::bossId)
                .filter(bossId -> BossAPI.isBossAlive(level, bossId))
                .findFirst();

        if (level.getDifficulty() != Difficulty.PEACEFUL || living.isEmpty()) {
            PadHeart.toFloor(level, heart);
            return;
        }
        use.cancel();
        DefeatOutcome outcome = BossAPI.giveDefeat(level, living.get(), use.player(), heart.above());
        OUT.info("[Keeper] onPadHeartUse(): pad finish at " + heart + " by " + use.player().getScoreboardName() + ": "
                + outcome.message());
    }

    /**
     * A Border that has a Keeper record is held still: the request is refused for any record, alive or defeated,
     * materialized or not, positioned or not. The reason names the Border and the Keeper by short id and says to
     * {@code /boss delete} the Keeper first. While the Keeper data cannot be read yet, nothing is refused.
     */
    // see wiki frontiermode/architecture/keeper/creation § A Keeper holds its Border still
    private static void onBorderChangeRequest(BorderChangeRequest request) {
        OUT.debug("[Keeper] BorderChangeRequest reached its consumer");
        UUID borderId = request.border().id();
        KeeperAPI.keepers(request.level())
                .flatMap(keepers -> keepers.firstForBorder(borderId))
                .ifPresent(keeper -> request.refuse("Border " + Ids.shortId(borderId) + " cannot be removed: Keeper "
                        + Ids.shortId(keeper.bossId()) + " holds it. /boss delete the Keeper first"));
    }

    /**
     * Registers the Keeper answer; the work happens in the supplier, once per report. The {@code keeper:} line is for a
     * Keeper's mob (found through the roster) or its {@code BossRecord}, and left out for any other subject.
     */
    // see wiki frontiermode/architecture/keeper/code-map § Info lines
    private static void onInfo(InfoRequest request) {
        OUT.debug("[Keeper] InfoRequest reached its consumer");

        Level level = request.level();
        for (Object subject : request.subjects()) {
            if (subject instanceof Entity entity) {
                request.add(subject, "keeper", () -> keeperLine(level,
                        BossAPI.roster(level).flatMap(roster -> roster.bossFor(entity.getUUID())).map(Boss::bossId)));
            } else if (subject instanceof BossRecord record) {
                request.add(subject, "keeper", () -> keeperLine(level, Optional.of(record.bossId())));
            }
        }
    }

    /** The {@code keeper:} line, or null (no line) for a subject that is not a Keeper. */
    private static String keeperLine(Level level, Optional<UUID> bossId) {
        return bossId.flatMap(id -> KeeperAPI.keepers(level).flatMap(keepers -> keepers.get(id)))
                .map(keeper -> String.format(
                        "  keeper: layer %d, path position %d, body %s, border %s, anchor %s, platform %s, expects %.2f",
                        keeper.layer(), KeeperAPI.pathPositionOf(keeper),
                        keeper.body().isEmpty() ? "-" : keeper.body(),
                        keeper.borderId().map(Ids::shortId).orElse("none"),
                        at(keeper.anchor()),
                        at(keeper.platformPos()),
                        KeeperAPI.expectedCapability(keeper)))
                .orElse(null);
    }

    private static String at(BlockPos pos) {
        return pos == null ? "-" : pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }
}
