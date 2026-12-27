package com.arryn.frontiermode.diorite.items;

import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.border.common.fixture.Border;
import com.arryn.frontiermode.core.FrontierLine;
import com.arryn.frontiermode.diorite.common.DioriteRules;
import com.arryn.frontiermode.diorite.common.StrikerMath;
import com.arryn.frontiermode.diorite.server.StrikerSparks;
import com.arryn.frontiermode.difficulty.server.DifficultyAPI;
import com.arryn.frontiermode.keeper.KeeperAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;


/**
 * The Diorite Striker: used like flint and steel, but it lights nothing. Struck against natural stone, bedrock
 * or a pad's Galena it reads the ground and shows the result to everyone nearby as sparks. The color is what the
 * Relevant Border's layer expects of armor, set against the striking player's own; the sparks carry no reading.
 * In the Wilds a grey sputter; off the Overworld, a small explosion.
 *
 * <p>Used on anything else it does nothing and costs nothing. The reading is the server's: {@code useOn} returns
 * success on both sides so the player's arm swings.
 */
// see wiki frontiermode/architecture/diorite-tools § The Diorite Striker
public final class DioriteStrikerItem extends Item {

    public DioriteStrikerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos pos = context.getClickedPos();
        BlockState struck = level.getBlockState(pos);
        if (player == null || !strikes(struck)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.sidedSuccess(true);
        }

        ItemStack stack = context.getItemInHand();
        Direction face = context.getClickedFace();
        // The struck face's center, nudged just off the surface so sparks start outside the block.
        double x = pos.getX() + 0.5 + face.getStepX() * 0.51;
        double y = pos.getY() + 0.5 + face.getStepY() * 0.51;
        double z = pos.getZ() + 0.5 + face.getStepZ() * 0.51;

        if (level.dimension() != Level.OVERWORLD) {
            // No source entity: vanilla's explosion skips its own source when gathering what to hurt,
            // so naming the player as the source would spare them.
            level.explode(null, x, y, z, DioriteRules.strikerBlastPower(), Level.ExplosionInteraction.NONE);
            FrontierLine.damageItem(stack, DioriteRules.strikerBlastDurability(), player, context.getHand());
            return InteractionResult.sidedSuccess(false);
        }

        Border relevant = BorderAPI.getRelevant(level, pos).orElse(null);
        if (relevant == null) {
            StrikerSparks.sputter(level, x, y, z);
        } else {
            StrikerSparks.spark(level, reading(relevant, player), face, x, y, z);
        }
        FrontierLine.damageItem(stack, 1, player, context.getHand());
        return InteractionResult.sidedSuccess(false);
    }

    // The blocks a strike works on.
    private static boolean strikes(BlockState struck) {
        return struck.is(BlockTags.BASE_STONE_OVERWORLD) || struck.is(Blocks.BEDROCK) || KeeperAPI.isGalena(struck);
    }

    // The color of a strike on ground whose Relevant Border is this one, for this player: what the layer expects
    // (the keeper-capability row read by the layer's number) against the player's armor.
    private static float[] reading(Border relevant, Player player) {
        double expected = KeeperAPI.expectedCapability(relevant.layer());
        double capability = DifficultyAPI.armorCapability(player);
        return StrikerMath.color(StrikerMath.heat(expected, capability));
    }
}
