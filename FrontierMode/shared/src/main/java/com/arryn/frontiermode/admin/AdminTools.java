package com.arryn.frontiermode.admin;

import com.arryn.satchel.common.util.StackData;
import net.minecraft.world.item.ItemStack;

/**
 * Whether a stack is an admin tool: it carries any admin enchantment. The toss cancel and the
 * death-drop stash both ask here, so a new tool becomes soulbound by adding its enchantment to this
 * check.
 */
// see wiki frontiermode/architecture/admin-tools § Soulbound
public final class AdminTools {

    private AdminTools() {
    }

    public static boolean isAdminTool(ItemStack stack) {
        return StackData.enchantmentLevel(stack, AdminToolsRegisters.DEATH_TOUCH) > 0
                || StackData.enchantmentLevel(stack, AdminToolsRegisters.INSPECT) > 0;
    }
}
