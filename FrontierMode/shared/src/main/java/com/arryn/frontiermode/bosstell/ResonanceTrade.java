package com.arryn.frontiermode.bosstell;

import com.arryn.frontiermode.core.FrontierLine;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

/**
 * Adds a listing that is always Resonance to the Librarian's level 3 trades (special-compass.md § Forge touch points).
 * Vanilla's own enchanted book listings can offer Resonance too, at random among all the enchantments that may be traded.
 *
 * <p>{@code VillagerTradesEvent} fires once per registered profession, on the Forge (not mod)
 * event bus, common-side (not client-only) -- trades are server-authoritative state. This class
 * names no Forge type: {@link PreLevelListeners} hears the event and hands over its two parts.
 */
public final class ResonanceTrade {

    private ResonanceTrade() {
    }

    // Fixed price, not vanilla's own randomized enchant-book formula (this trade always offers
    // exactly Resonance, never a random pick) -- not tuned against play, like every other
    // tunable in this cluster. The cost is the most that one slot holds, so demand can't raise it.
    // Offered at Librarian level 3, roughly matching where other treasure-tier trades sit.
    private static final int LIBRARIAN_LEVEL = 3;
    private static final int EMERALD_COST = 64;
    private static final int MAX_USES = 4;
    private static final int VILLAGER_XP = 15;
    private static final float PRICE_MULTIPLIER = 0.2F;

    /**
     * Adds the Resonance listing to the Librarian's trades, keyed by Librarian level; any other
     * profession is left alone.
     */
    static void addTo(VillagerProfession profession, Map<Integer, List<VillagerTrades.ItemListing>> trades) {
        if (profession != VillagerProfession.LIBRARIAN) {
            return;
        }
        trades.get(LIBRARIAN_LEVEL).add(new ResonanceListing());
    }

    private static final class ResonanceListing implements VillagerTrades.ItemListing {
        @Override
        public MerchantOffer getOffer(@NotNull Entity trader, @NotNull RandomSource rng) {
            ItemStack book = FrontierLine.enchantedBook(trader.level(), BossTellRegisters.RESONANCE, 1);
            return FrontierLine.merchantOffer(
                    new ItemStack(Items.EMERALD, EMERALD_COST),
                    book,
                    MAX_USES,
                    VILLAGER_XP,
                    PRICE_MULTIPLIER);
        }
    }
}
