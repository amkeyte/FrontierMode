package com.arryn.frontiermode.keeper.common;

/**
 * What a Keeper's search for a place goes by of the pad it could build. Kept with the search, so the pad file is not
 * read at every step of it.
 *
 * @param core   the side of the core its own pad would have
 * @param widest the side of the widest pad it could roll
 */
// see wiki frontiermode/architecture/keeper/creation § The search, tick by tick
public record PadSizes(int core, int widest) {
}
