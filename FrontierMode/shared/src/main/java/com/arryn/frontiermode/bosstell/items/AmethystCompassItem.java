package com.arryn.frontiermode.bosstell.items;

import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.border.common.fixture.Border;
import com.arryn.frontiermode.boss.BossAPI;
import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import com.arryn.frontiermode.bosstell.BossTellRegisters;
import com.arryn.frontiermode.bosstell.common.CompassAttunement;
import com.arryn.frontiermode.bosstell.common.CompassAttunement.Lock;
import com.arryn.frontiermode.bosstell.common.CompassLogic;
import com.arryn.frontiermode.keeper.KeeperAPI;
import com.arryn.frontiermode.keeper.common.fixture.KeeperRecord;
import com.arryn.frontiermode.keeper.common.fixture.PadRecord;
import com.arryn.satchel.common.util.Ids;
import com.arryn.satchel.common.util.StackData;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * The compass {@code Item} class, shared by the Admin Compass and the Amethyst Compass (special-compass.md § One shared
 * core): one item, and one lock on the stack, {@link CompassAttunement}, that a command, a tap on a Keeper's pad,
 * Intuition or Resonance sets. What each does with a lock is {@link CompassLogic}'s to say.
 *
 * <p>It extends vanilla's plain {@code Item}. Vanilla's needle asks only for a target, which is part of the lock, so the
 * stack carries nothing of vanilla's own compass; each line's {@code AmethystCompassClient} hands the needle
 * {@link #needleTarget}.
 *
 * <p>{@code CompassRefresh} calls {@link #refreshOrRelock} for every compass a player holds. It writes the target of a
 * followed lock again, and it is what notices an enchant that has come or gone, since the game says nothing of either.
 */
public class AmethystCompassItem extends Item {

    // Draws Intuition's point, once for each search and on the server only. The point is stored on the stack.
    private static final RandomSource RNG = RandomSource.create();

    public AmethystCompassItem(Properties props) {
        super(props);
    }

    /**
     * The enchanting table gates the whole item slot on {@code ItemStack.isEnchantable()} (via
     * {@code EnchantmentMenu.slotsChanged}), which calls {@code Item.isEnchantable(ItemStack)};
     * the default there is {@code getMaxStackSize()==1 && isDamageable()}, and this item is neither
     * (no durability ever set), so the table would reject it before reaching
     * the line's own check of what the enchantments may go on. This overrides it the same way vanilla's own
     * {@code BookItem} does (also not damageable): the damageable requirement is dropped
     * entirely. The anvil's own book-combine path is unaffected -- it checks {@code
     * EnchantmentCategory.canEnchant} directly, independent of {@code isEnchantable()}.
     */
    @Override
    public boolean isEnchantable(ItemStack stack) {
        return stack.getCount() == 1;
    }

    /**
     * The roll's bonus term in `EnchantmentHelper.selectEnchantment` is
     * {@code 1 + rng.nextInt(getEnchantmentValue()/4 + 1) * 2}, so a value of 1 (as {@code BookItem}'s
     * default) makes {@code nextInt(1)} always return 0 -- a flat, RNG-proof {@code +1} bonus, never
     * more. 10 (a diamond-tool-tier value) gives a real, variable bonus (roughly +1 to +5)
     * instead of being functionally inert. This alone won't guarantee reaching Intuition's own cost
     * floor (15, copied from vanilla's Lure) on a table with few or no bookshelves, though --
     * the base roll before any bonus caps around 8 at zero bookshelf power, the same real
     * constraint vanilla's own Lure has on an unshelved table.
     */
    @Override
    public int getEnchantmentValue() {
        return 10;
    }

    /** Glints while it holds a lock, and with an enchantment as any item does. */
    @Override
    public boolean isFoil(@NotNull ItemStack stack) {
        return CompassAttunement.lockOf(stack).isPresent() || super.isFoil(stack);
    }

    /**
     * The hand dips only for another slot or another item. The loaders' default is any changed stack, and a followed
     * target changes every second its Keeper walks.
     */
    @Override
    public boolean shouldCauseReequipAnimation(@NotNull ItemStack oldStack, @NotNull ItemStack newStack,
                                               boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    // ── the refresh ──────────────────────────────────────────────────────────

    /**
     * One refresh of a compass {@code holder} has, once a second (special-compass.md § The refresh notices an enchant). An
     * enchant that its lock was not made under sets a new lock on the living Keeper at the path tip, an enchant that is
     * gone takes the lock with it, and a followed lock points again at where its Keeper is. An Admin Compass only has its
     * target refreshed.
     */
    public static void refreshOrRelock(ItemStack stack, Level level, Player holder) {
        if (CompassAttunement.isAdmin(stack)) {
            refreshTarget(stack, level);
            return;
        }

        enforceSingleEnchant(stack, level);
        int enchant = enchantOf(stack);
        switch (CompassLogic.refresh(enchant, lockedEnchant(CompassAttunement.lockOf(stack)))) {
            case SEARCH -> search(stack, level, holder, enchant);
            case GO_BLANK -> {
                CompassAttunement.clear(stack);
                OUT.debug("[Compass] refreshOrRelock(): the enchant is gone, and the lock with it");
            }
            case KEEP -> refreshTarget(stack, level);
        }
    }

    // A deleted boss, or a holder in another level, leaves the target as it was. Once a Keeper has fallen its position is
    // the spot over its pad, so a followed lock needs no rule for a defeat.
    private static void refreshTarget(ItemStack stack, Level level) {
        CompassAttunement.lockOf(stack).filter(Lock::followed)
                .flatMap(lock -> livePosition(level, lock.bossId()))
                .ifPresent(target -> CompassAttunement.moveTarget(stack, target));
    }

    // The search an enchant makes. With no living tip Keeper, or one that has no position yet, nothing is written and the
    // next refresh tries again.
    private static void search(ItemStack stack, Level level, Player holder, int enchant) {
        Optional<UUID> bossId = KeeperAPI.pathTipBossId(level);
        Optional<BlockPos> pad = bossId.flatMap(id -> BossAPI.bosses(level).flatMap(bosses -> bosses.get(id)))
                .filter(BossRecord::positioned).map(BossRecord::position);
        Optional<KeeperRecord> keeperOpt = bossId.flatMap(id -> KeeperAPI.keepers(level).flatMap(k -> k.get(id)));
        if (pad.isEmpty() || keeperOpt.isEmpty()) {
            return;
        }
        KeeperRecord keeper = keeperOpt.get();
        Optional<GlobalPos> target = enchant == CompassLogic.RESONANCE
                ? livePosition(level, keeper.bossId())
                : Optional.of(GlobalPos.of(level.dimension(), intuitionPoint(level, keeper, pad.get(), enchant)));
        CompassAttunement.lock(stack, new Lock(keeper.bossId(), target, holder.getUUID(),
                KeeperAPI.pathPositionOf(keeper), enchant, false));
        OUT.debug("[Compass] search(): enchant " + enchant + " locked onto bossId=" + Ids.shortId(keeper.bossId())
                + ", pointing at " + target.map(GlobalPos::pos).orElse(null));
    }

    // Around the pad and not the body: a Keeper may have walked out of a small Border, and a ring around it there could miss
    // the Border altogether.
    private static BlockPos intuitionPoint(Level level, KeeperRecord keeper, BlockPos pad, int intuitionLevel) {
        // The tip Keeper is found by its Border, so it has one.
        Border border = keeper.borderId().flatMap(id -> BorderAPI.border(level, id)).orElseThrow(() ->
                new IllegalStateException("[Compass] search(): the tip Keeper bossId=" + keeper.bossId()
                        + " has no Border."));
        return CompassLogic.ringPoint(RNG, pad, intuitionLevel, border.center(), border.radius());
    }

    private static Optional<GlobalPos> livePosition(Level level, UUID bossId) {
        return BossAPI.resolveLivePosition(level, bossId).map(pos -> GlobalPos.of(level.dimension(), pos));
    }

    private static OptionalInt lockedEnchant(Optional<Lock> lock) {
        return lock.map(l -> OptionalInt.of(l.lockedEnchantLevel())).orElse(OptionalInt.empty());
    }

    // The enchant the stack has now, as CompassLogic counts them.
    private static int enchantOf(ItemStack stack) {
        return StackData.enchantmentLevel(stack, BossTellRegisters.RESONANCE) > 0
                ? CompassLogic.RESONANCE
                : StackData.enchantmentLevel(stack, BossTellRegisters.INTUITION);
    }

    /**
     * The compass carries at most one enchantment, however it got more (creative-mode editing and
     * hand-authored {@code /give} data bypass the anvil's own merge): keeps exactly one -- Resonance
     * over Intuition, matching {@link #enchantOf}'s own precedence, or the highest level if
     * somehow more than one of the same kind is present -- and rewrites the whole enchantment list
     * through {@link StackData#setEnchantmentsById}. That rewrite runs whenever anything is present, not
     * only when the map looks wrong: the map collapses two raw entries for the same enchantment into
     * one key, so its size can't reveal a same-enchantment duplicate, but rebuilding the list clears it.
     */
    private static void enforceSingleEnchant(ItemStack stack, Level level) {
        Map<ResourceLocation, Integer> current = StackData.enchantmentsById(stack);
        if (current.isEmpty()) {
            return;
        }

        ResourceLocation keep = null;
        int keepLevel = 0;
        for (Map.Entry<ResourceLocation, Integer> entry : current.entrySet()) {
            if (entry.getKey().equals(BossTellRegisters.RESONANCE)) {
                keep = entry.getKey();
                keepLevel = entry.getValue();
                break;
            }
        }
        if (keep == null) {
            for (Map.Entry<ResourceLocation, Integer> entry : current.entrySet()) {
                if (entry.getValue() > keepLevel) {
                    keep = entry.getKey();
                    keepLevel = entry.getValue();
                }
            }
        }

        StackData.setEnchantmentsById(stack, level, keep == null ? Map.of() : Map.of(keep, keepLevel));
    }

    // ── the tap ──────────────────────────────────────────────────────────────

    /**
     * A click on a pad's Galena (special-compass.md § Moving a lock): it locks the compass to the Keeper whose pad that is
     * and takes any enchant off, unless {@link CompassLogic#tap} leaves the compass alone. An Admin Compass takes no tap,
     * and a pad with no Keeper's record gives none.
     */
    @Override
    public @NotNull InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        ItemStack stack = context.getItemInHand();
        BlockPos clicked = context.getClickedPos();
        Player player = context.getPlayer();
        if (player == null || CompassAttunement.isAdmin(stack) || !KeeperAPI.isGalena(level.getBlockState(clicked))) {
            return InteractionResult.PASS;
        }

        // The pad's own record says which center was struck.
        Optional<BlockPos> center = KeeperAPI.padAt(level, clicked).map(PadRecord::center);
        Optional<KeeperRecord> keeperOpt = center.flatMap(pad -> keeperOf(level, pad));
        if (keeperOpt.isEmpty()) {
            OUT.debug("[Compass] useOn(): a tap at " + clicked + " found no Keeper, pad center "
                    + center.map(BlockPos::toString).orElse("none"));
            return InteractionResult.PASS;
        }

        Optional<Lock> lock = CompassAttunement.lockOf(stack);
        CompassLogic.Tap tap = CompassLogic.tap(enchantOf(stack), lockedEnchant(lock),
                lock.map(l -> !l.ownerId().equals(player.getUUID())).orElse(false),
                lock.map(l -> BossAPI.isBossAlive(level, l.bossId())).orElse(false));
        if (tap == CompassLogic.Tap.LEAVE_ALONE) {
            OUT.debug("[Compass] useOn(): a tap at " + clicked + " left an enchanted compass alone");
            return InteractionResult.PASS;
        }

        KeeperRecord keeper = keeperOpt.get();
        StackData.setEnchantmentsById(stack, level, Map.of());
        CompassAttunement.lock(stack, new Lock(keeper.bossId(), livePosition(level, keeper.bossId()), player.getUUID(),
                KeeperAPI.pathPositionOf(keeper), CompassLogic.NO_ENCHANT, false));
        OUT.debug("[Compass] useOn(): a tap at " + clicked + " locked onto bossId=" + Ids.shortId(keeper.bossId()));
        return InteractionResult.CONSUME;
    }

    /** The Keeper a pad stands for. Several may have had it: the living one, or with none living its latest. */
    private static Optional<KeeperRecord> keeperOf(Level level, BlockPos padCenter) {
        return KeeperAPI.keepers(level).flatMap(keepers -> keepers.all().stream()
                .filter(keeper -> keeper.platformBuilt() && keeper.platformPos().equals(padCenter))
                .max(Comparator.comparing((KeeperRecord keeper) -> BossAPI.isBossAlive(level, keeper.bossId()))
                        .thenComparingInt(KeeperAPI::pathPositionOf)));
    }

    // ── who sees it ──────────────────────────────────────────────────────────

    /**
     * Where the needle points for {@code viewer}, the client's own player: the lock's target for its owner, and nothing for
     * anyone else, which has vanilla's needle spin. The same in a hand, a chest, an item frame or on the ground.
     */
    public static Optional<GlobalPos> needleTarget(ItemStack stack, UUID viewer) {
        Optional<Lock> lock = CompassAttunement.lockOf(stack);
        return CompassLogic.sight(lock.map(Lock::ownerId), viewer) == CompassLogic.Sight.OWN
                ? lock.flatMap(Lock::target) : Optional.empty();
    }

    /**
     * The line for {@code viewer}, the client's own player (special-compass.md § Tooltip): the Keeper and its level for the
     * lock's owner, that it is someone else's for anyone else, and none for a compass with no lock. It reads only what the
     * lock holds. Each line's tooltip listener adds it: the item overrides no tooltip method, whose form differs by line.
     */
    public static Optional<Component> tooltipLine(ItemStack stack, UUID viewer) {
        Optional<Lock> lock = CompassAttunement.lockOf(stack);
        return switch (CompassLogic.sight(lock.map(Lock::ownerId), viewer)) {
            case OWN -> lock.map(l -> Component.literal(KeeperAPI.BOSS_NAME + ", level " + l.bossLevel()));
            case ANOTHERS -> Optional.of(Component.literal("Attuned to someone else"));
            case NOTHING -> Optional.empty();
        };
    }
}
