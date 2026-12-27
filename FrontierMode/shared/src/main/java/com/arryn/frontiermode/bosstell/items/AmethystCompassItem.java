package com.arryn.frontiermode.bosstell.items;

import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.border.common.fixture.Border;
import com.arryn.frontiermode.boss.BossAPI;
import com.arryn.frontiermode.boss.common.fixture.BossRecord;
import com.arryn.frontiermode.bosstell.BossTellRegisters;
import com.arryn.frontiermode.bosstell.common.BossTellRules;
import com.arryn.frontiermode.bosstell.common.CompassAttunement;
import com.arryn.frontiermode.bosstell.common.CompassAttunement.Lock;
import com.arryn.frontiermode.bosstell.common.CompassEnchants;
import com.arryn.frontiermode.bosstell.common.CompassLogic;
import com.arryn.frontiermode.bosstell.server.EndGateways;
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
 * <p>{@code CompassRefresh} calls {@link #countEnchants} and {@link #refreshOrRelock} for every compass a player holds. The
 * refresh writes the target of a followed lock again, and it is what notices an enchant that has come or gone, since the game
 * says nothing of either.
 */
public class AmethystCompassItem extends Item {

    // Draws Intuition's point, at a search and at a level-up and on the server only. The point is stored on the stack.
    private static final RandomSource RNG = RandomSource.create();

    // The End's exit portal. The needle asks for no height.
    private static final BlockPos EXIT_PORTAL = BlockPos.ZERO;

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
     * more. 10 (a diamond-tool-tier value) gives a real, variable bonus of +1 to +5
     * instead of being functionally inert. With it the most a table reaches for a compass is 40, from
     * a base of 30 at 15 bookshelves, and Intuition V's cost starts at 41: the table stops at IV.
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
     * Counts an enchant of Intuition that the compass has had since it was last looked at, every tick (special-compass.md §
     * The enchants a compass has had). An Admin Compass has no count.
     */
    public static void countEnchants(ItemStack stack) {
        if (!CompassAttunement.isAdmin(stack)) {
            CompassEnchants.count(stack, enchantOf(stack));
        }
    }

    /**
     * One refresh of a compass {@code holder} has, once a second (special-compass.md § The refresh notices an enchant). An
     * enchant that its lock was not made under sets a new lock on the living Keeper at the path tip, or keeps the lock and
     * brings its point closer when it is a level-up. An enchant that is gone takes the lock with it, and a followed lock
     * points again at where its Keeper is. An Admin Compass only has its target refreshed.
     *
     * <p>Keepers stand in the Overworld alone, so everything about one is asked of that level, wherever the holder is.
     */
    public static void refreshOrRelock(ItemStack stack, Level level, Player holder) {
        // Called from a Trinket of the server's, so there is a server to ask.
        Level overworld = level.getServer().overworld();
        if (CompassAttunement.isAdmin(stack)) {
            refreshTarget(stack, overworld, holder);
            return;
        }

        enforceSingleEnchant(stack, level);
        int enchant = enchantOf(stack);
        // Once more, since a stack edited to carry several enchants may have another one now.
        CompassEnchants.count(stack, enchant);
        Optional<Lock> lock = CompassAttunement.lockOf(stack);
        CompassLogic.Refresh refresh = CompassLogic.refresh(enchant, lockedEnchant(lock),
                lock.map(l -> l.ownerId().equals(holder.getUUID())).orElse(false),
                lock.map(l -> BossAPI.isBossAlive(overworld, l.bossId())).orElse(false));
        switch (refresh) {
            case SEARCH -> search(stack, overworld, holder, enchant);
            // Only a compass with a lock levels up.
            case LEVEL_UP -> levelUp(stack, overworld, lock.orElseThrow(), enchant);
            case GO_BLANK -> {
                CompassAttunement.clear(stack);
                OUT.debug("[Compass] refreshOrRelock(): the enchant is gone, and the lock with it");
            }
            case KEEP -> refreshTarget(stack, overworld, holder);
        }
    }

    // A deleted boss leaves the target as it was, and so does a way out of the End that still holds. Once a Keeper has
    // fallen its position is the spot over its pad, so a followed lock needs no rule for a defeat.
    private static void refreshTarget(ItemStack stack, Level overworld, Player holder) {
        CompassAttunement.lockOf(stack).filter(Lock::followed)
                .filter(lock -> !lock.target().map(target -> isWayOutOpen(target, holder)).orElse(false))
                .flatMap(lock -> livePosition(overworld, lock.bossId()))
                .ifPresent(target -> CompassAttunement.moveTarget(stack, target));
    }

    // Keepers stand in the Overworld alone, so a target in the End is a way out.
    private static boolean isWayOutOpen(GlobalPos target, Player holder) {
        return target.dimension().equals(Level.END) && !CompassLogic.isWayOutUsedUp(
                holder.level().dimension().equals(Level.END), holder.blockPosition(), target.pos());
    }

    // The search an enchant makes. With no living tip Keeper, or one that has no position yet, the lock the compass still
    // has is removed, so that nothing names the old Keeper, and the next refresh tries again.
    private static void search(ItemStack stack, Level overworld, Player holder, int enchant) {
        Optional<KeeperRecord> keeperOpt = KeeperAPI.pathTipBossId(overworld)
                .flatMap(id -> KeeperAPI.keepers(overworld).flatMap(keepers -> keepers.get(id)));
        Optional<BlockPos> pad = KeeperAPI.pathTipPad(overworld);
        if (keeperOpt.isEmpty() || pad.isEmpty()) {
            if (CompassAttunement.lockOf(stack).isPresent()) {
                CompassAttunement.clear(stack);
                OUT.debug("[Compass] search(): enchant " + enchant + " finds no Keeper yet, and the old lock is gone");
            }
            return;
        }
        KeeperRecord keeper = keeperOpt.get();
        if (enchant == CompassLogic.RESONANCE) {
            Optional<GlobalPos> target = wayOut(holder).or(() -> livePosition(overworld, keeper.bossId()));
            CompassAttunement.lock(stack, new Lock(keeper.bossId(), target, holder.getUUID(),
                    KeeperAPI.pathPositionOf(keeper), enchant, false));
            OUT.debug("[Compass] search(): Resonance locked onto bossId=" + Ids.shortId(keeper.bossId())
                    + ", pointing at " + target.map(GlobalPos::pos).orElse(null));
            return;
        }
        lockOnRing(stack, overworld, keeper, pad.get(), holder.getUUID(), enchant, "search");
    }

    // A higher Intuition on a lock whose Keeper lives. The search that found it had its record and its position, and a
    // living Keeper keeps both.
    private static void levelUp(ItemStack stack, Level overworld, Lock lock, int enchant) {
        KeeperRecord keeper = KeeperAPI.keepers(overworld).flatMap(keepers -> keepers.get(lock.bossId())).orElseThrow();
        BlockPos pad = BossAPI.bosses(overworld).flatMap(bosses -> bosses.get(lock.bossId()))
                .map(BossRecord::position).orElseThrow();
        lockOnRing(stack, overworld, keeper, pad, lock.ownerId(), enchant, "levelUp");
    }

    // Locks the compass to a point on the ring for the enchants it has had. Around the pad and not the body: a Keeper may have
    // walked out of a small Border, and a ring around it there could miss the Border altogether.
    private static void lockOnRing(ItemStack stack, Level overworld, KeeperRecord keeper, BlockPos pad, UUID ownerId,
                                   int enchant, String caller) {
        // The tip Keeper is found by its Border, so it has one.
        Border border = keeper.borderId().flatMap(id -> BorderAPI.border(overworld, id)).orElseThrow(() ->
                new IllegalStateException("[Compass] lockOnRing(): the Keeper bossId=" + keeper.bossId()
                        + " has no Border."));
        // Counted at the top of this same refresh, so a compass with Intuition has one.
        int enchants = CompassEnchants.countOf(stack).orElseThrow().enchants();
        int level = KeeperAPI.pathPositionOf(keeper);
        int ring = CompassLogic.ringRadius(enchants, level, border.radius(), BossTellRules.ringNumbers());
        BlockPos point = CompassLogic.ringPoint(RNG, pad, ring, border.center(), border.radius());
        CompassAttunement.lock(stack, new Lock(keeper.bossId(), Optional.of(GlobalPos.of(overworld.dimension(), point)),
                ownerId, level, enchant, false));
        OUT.debug("[Compass] " + caller + "(): Intuition " + enchant + " locked onto bossId="
                + Ids.shortId(keeper.bossId()) + ", level " + level + ", enchants counted " + enchants + ", ring " + ring
                + " in a Border of " + border.radius() + ", pointing at " + point);
    }

    // Where a holder in the End gets out of it, or off its outer islands, and empty for one anywhere else. Asked only as a
    // lock is written, so the warning is logged once for each lock and not every second.
    private static Optional<GlobalPos> wayOut(Player holder) {
        Level level = holder.level();
        if (!level.dimension().equals(Level.END)) {
            return Optional.empty();
        }
        BlockPos at = holder.blockPosition();
        Optional<BlockPos> way = CompassLogic.isOnMainIsland(at)
                ? Optional.of(EXIT_PORTAL) : EndGateways.remembered(holder);
        if (way.isEmpty()) {
            // To the log and nowhere else, since a message on the player's screen would tell them about the way out.
            OUT.warn("[Compass] wayOut(): " + holder.getGameProfile().getName() + " enchanted Resonance on the End's outer"
                    + " islands and has not been near a gateway out there, so none is remembered. The compass points at the"
                    + " Keeper, and spins until it is back in the Overworld.");
        }
        return way.map(pos -> GlobalPos.of(level.dimension(), pos));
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
                : CompassLogic.intuition(StackData.enchantmentLevel(stack, BossTellRegisters.INTUITION));
    }

    /**
     * The compass carries at most one enchantment, however it got more (creative-mode editing and
     * hand-authored {@code /give} data skip the enchantments' own compatibility check): keeps exactly
     * one -- Resonance over Intuition, matching {@link #enchantOf}'s own precedence, or the highest level if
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

        // The pad's own record says which center was struck. Pads stand in the Overworld alone, so with one found this level
        // is the one that every Keeper is asked of.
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
                lock.map(l -> BossAPI.isBossAlive(level, l.bossId())).orElse(false),
                KeeperAPI.pathTipBossId(level).isPresent());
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
