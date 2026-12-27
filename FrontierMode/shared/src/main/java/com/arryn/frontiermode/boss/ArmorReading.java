package com.arryn.frontiermode.boss;

/**
 * What an {@link ArmorAnswer} rule returns for the players in a fight: the armor capability it read, and the multiplier
 * that gives. A hit lands at one over the multiplier. A reading is taken at each hit and kept nowhere.
 *
 * @param capability the armor capability read off the players, from 0 to 1
 * @param multiplier how many times tougher the mob is for it, never below 1
 */
// see wiki frontiermode/architecture/boss/abilities § The ArmorAnswer ability: a hit lands at 1/m
public record ArmorReading(double capability, double multiplier) {

    /** The fight as authored: capability 0, multiplier 1. */
    public static final ArmorReading BASE = new ArmorReading(0.0, 1.0);

    /**
     * The Info text every armor line shares, {@code armor 0.62 x1.38}, with {@code  (inert)} after it when
     * {@code inert}: no hit is divided now, on Peaceful or while armor adjustment is off.
     */
    public String describe(boolean inert) {
        return String.format("armor %.2f x%.2f%s", capability, multiplier, inert ? " (inert)" : "");
    }
}
