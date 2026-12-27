package com.arryn.frontiermode.keeper;

import com.arryn.frontiermode.boss.Boss;
import com.arryn.frontiermode.boss.BossAPI;
import com.arryn.frontiermode.keeper.blocks.GalenaBlock;
import com.arryn.frontiermode.keeper.common.fixture.KeeperRecord;
import com.arryn.frontiermode.keeper.common.fixture.PadRecord;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.mob.MobScope;
import com.arryn.satchel.common.trinket.Ticking;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * While a Keeper lives and the level is Peaceful, the center of its pad is the pad heart, and pad floor otherwise. A
 * Keeper ability the Keeper kind subscribes on the server. It looks once a second, once the pad is built and the
 * center's block is loaded, and never while the body is in {@link Boss#inStasis stasis}, so a change of difficulty
 * changes the pads somebody is near and not every pad at once.
 */
// see wiki frontiermode/architecture/keeper/pad § The pad heart: PadHeart
public final class PadHeart implements Ticking {

    private static final int PERIOD_TICKS = 20;

    // Vanilla's level event for a block breaking: the broken block's own sound and particles.
    private static final int BREAK_EFFECT = 2001;

    private final Boss boss;

    private int ticks;

    public PadHeart(Boss boss) {
        this.boss = boss;
    }

    @Override
    public void onTickAfter(ScopeInfo info) {
        if (boss.inStasis() || ticks++ % PERIOD_TICKS != 0) {
            return;
        }
        MobScope scope = info.scopeAs();
        Level level = scope.mob().level();
        KeeperAPI.keepers(level)
                .flatMap(keepers -> keepers.get(boss.bossId()))
                .filter(KeeperRecord::platformBuilt)
                .map(KeeperRecord::platformPos)
                .filter(level::isLoaded)
                .ifPresent(center -> match(level, center));
    }

    // A dead Keeper's body ticks on through its death, so the record is asked and not the mob. Only a center that is the
    // heart, pad floor or replaceable is changed, never a block a player put there.
    private void match(Level level, BlockPos center) {
        boolean alive = BossAPI.isBossAlive(level, boss.bossId());
        BlockState state = level.getBlockState(center);
        boolean heart = state.is(KeeperRegisters.PAD_HEART.get());
        boolean floor = state.is(KeeperRegisters.PAD_FLOOR.get());
        if (alive && level.getDifficulty() == Difficulty.PEACEFUL) {
            if (floor || state.canBeReplaced()) {
                level.setBlock(center, KeeperRegisters.PAD_HEART.get().defaultBlockState(), Block.UPDATE_ALL);
                OUT.debug("[Keeper] PadHeart: heart set at " + center);
            }
        } else if (heart || (alive && state.canBeReplaced())) {
            toFloor(level, center);
            OUT.debug("[Keeper] PadHeart: pad floor back at " + center);
        }
    }

    /** Puts pad floor at {@code center}, quietly, lit as the pad's record says. */
    static void toFloor(Level level, BlockPos center) {
        boolean lit = KeeperAPI.padAt(level, center).map(PadRecord::lit).orElse(false);
        level.setBlock(center, KeeperRegisters.PAD_FLOOR.get().defaultBlockState().setValue(GalenaBlock.LIT, lit),
                Block.UPDATE_ALL);
    }

    /**
     * What every defeat does to its pad: a heart in a loaded block poofs and leaves pad floor. Anything else at the
     * center is left alone.
     */
    static void poof(Level level, BlockPos center) {
        if (!level.isLoaded(center)) {
            return;
        }
        BlockState state = level.getBlockState(center);
        if (state.is(KeeperRegisters.PAD_HEART.get())) {
            level.levelEvent(BREAK_EFFECT, center, Block.getId(state));
            toFloor(level, center);
        }
    }
}
