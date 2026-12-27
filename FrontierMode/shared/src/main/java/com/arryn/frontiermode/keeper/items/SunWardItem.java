package com.arryn.frontiermode.keeper.items;

import net.minecraft.world.item.Item;

/**
 * The sun ward: an invisible item a Keeper or a Sentinel wears in its head slot so vanilla's
 * sun-ignition check (which skips any Zombie or Skeleton with something on its head) never burns
 * it.
 *
 * <p>Everything that makes it a ward is elsewhere. Invisible: its model has no geometry, so the
 * head-slot renderer draws nothing. Never wears out: it declares no durability, so vanilla's helmet
 * path takes its no-damage branch and still suppresses ignition. Never drops and is never
 * displaced: {@code KeeperItems#equipSunWard}, which puts it on. Not obtainable: no recipe, no
 * creative tab.
 */
// see wiki frontiermode/architecture/sentinels/behavior § Sentinels in daylight,
//     wiki frontiermode/architecture/keeper/stats § Fire and sun
public final class SunWardItem extends Item {

    public SunWardItem() {
        super(new Item.Properties().stacksTo(1));
    }
}
