package com.arryn.frontiermode.border.common.fixture;

import com.arryn.frontiermode.border.BorderAPI;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;

/** Which of the level's Borders hold a position. Reached through {@code BorderAPI.RULES(Level)}. */
public final class BordersRulesFacet {
    private final BordersFixture setting;

    BordersRulesFacet(BordersFixture fixture) {
        this.setting = fixture;
    }

    /** Every Border that contains {@code pos}, in list order. Empty for a null position. */
    public List<Border> containing(BlockPos pos) {
        List<Border> all = setting.all();

        if (pos == null || all.isEmpty()) {
            return List.of();
        }

        List<Border> result = new ArrayList<>();
        for (Border b : all) {
            if (BorderAPI.MATH.isInside(b, pos)) {
                result.add(b);
            }
        }

        return result;
    }
}
