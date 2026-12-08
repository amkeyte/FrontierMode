package com.arryn.frontiermode.keeper;

import com.arryn.frontiermode.boss.Boss;
import com.arryn.frontiermode.boss.BossAPI;
import com.arryn.frontiermode.keeper.common.fixture.KeeperRecord;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.mob.MobScope;
import com.arryn.satchel.common.trinket.Ticking;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * While a Keeper lives and the level is Peaceful, the center of its pad is the pad heart, and bedrock otherwise
 * (wiki/frontiermode/architecture/keeper.md § The pad heart). A Keeper ability the Keeper kind subscribes on the
 * server. It looks once a second, once the platform is built and the center's block is loaded, and changes only a
 * center that is bedrock or the heart, never a block a player put there.
 */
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
        if (ticks++ % PERIOD_TICKS != 0) {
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

    // A dead Keeper's body ticks on through its death, so the record is asked and not the mob.
    private void match(Level level, BlockPos center) {
        boolean wantsHeart = level.getDifficulty() == Difficulty.PEACEFUL
                && BossAPI.isBossAlive(level, boss.bossId());
        BlockState state = level.getBlockState(center);
        if (wantsHeart && state.is(Blocks.BEDROCK)) {
            level.setBlock(center, KeeperRegisters.PAD_HEART.get().defaultBlockState(), Block.UPDATE_ALL);
            OUT.debug("[Keeper] PadHeart: heart set at " + center);
        } else if (!wantsHeart && state.is(KeeperRegisters.PAD_HEART.get())) {
            toBedrock(level, center);
            OUT.debug("[Keeper] PadHeart: bedrock back at " + center);
        }
    }

    /** Turns the heart at {@code center} back to bedrock, quietly. */
    static void toBedrock(Level level, BlockPos center) {
        level.setBlock(center, Blocks.BEDROCK.defaultBlockState(), Block.UPDATE_ALL);
    }

    /**
     * What every defeat does to its pad: a heart in a loaded block poofs and leaves bedrock. Anything else at the
     * center is left alone.
     */
    static void poof(Level level, BlockPos center) {
        if (!level.isLoaded(center)) {
            return;
        }
        BlockState state = level.getBlockState(center);
        if (state.is(KeeperRegisters.PAD_HEART.get())) {
            level.levelEvent(BREAK_EFFECT, center, Block.getId(state));
            toBedrock(level, center);
        }
    }
}
