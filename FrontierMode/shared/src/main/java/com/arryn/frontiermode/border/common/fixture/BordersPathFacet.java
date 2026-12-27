package com.arryn.frontiermode.border.common.fixture;

import com.arryn.frontiermode.border.common.BorderRules;
import com.arryn.satchel.Satchel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The level's path: the Borders in the order they were grown, the last being the tip. A Border added by command is not
 * on it. Reached through {@code BorderAPI.PATH(Level)}. Positions here are 0-based; the path position that radius and
 * difficulty use is 1-based.
 */
// see wiki frontiermode/architecture/border-vocabulary § Path
public final class BordersPathFacet {

    private final BordersFixture fixture;

    BordersPathFacet(BordersFixture fixture) {
        this.fixture = fixture;
    }

    public boolean isEmpty() {
        return fixture.borderPath.isEmpty();
    }

    public int size() {
        return fixture.borderPath.size();
    }

    public List<UUID> all() {
        return List.copyOf(fixture.borderPath);
    }

    public Optional<UUID> tipId() {
        if (fixture.borderPath.isEmpty()) return Optional.empty();
        return Optional.of(fixture.borderPath.get(fixture.borderPath.size() - 1));
    }

    public Optional<Border> tip() {
        return tipId().flatMap(fixture::get);
    }

    public boolean contains(UUID id) {
        return fixture.borderPath.contains(id);
    }

    public boolean contains(Border border) {
        return contains(border.id());
    }

    public int indexOf(UUID id) {
        return fixture.borderPath.indexOf(id); // -1 if absent
    }

    /**
     * Advance the canonical border progression by one step. An empty path starts at
     * {@link BorderRules#chooseInitialCenter} on layer 1; any other grows from the tip, at
     * {@link BorderRules#chooseNextCenter} on the tip's layer plus one. Either way the radius is
     * {@link BorderRules#radiusForPathPosition} for the new Border's position (the path's size plus
     * one).
     *
     * <p>Returns {@link BordersCrudFacet#applyProposal}'s {@link Result}. A failure leaves the path
     * untouched; a success appends the Border and marks the path seeded, which nothing clears.
     *
     * <p>{@link #grow(BlockPos)} takes the center instead.
     */
    public Result grow() {
        Satchel.requireServer();

        Level level = fixture.resolveLevel();
        BorderProposal prop = fixture.CRUD.getProposal();

        Optional<Border> tipOpt = tip();
        if (tipOpt.isPresent()) {
            Border previous = tipOpt.get();
            prop.center(BorderRules.chooseNextCenter(level, previous))
                    .radius(nextRadius(level))
                    .layerIndex(previous.layer() + 1);
        } else {
            prop.center(BorderRules.chooseInitialCenter(level))
                    .radius(nextRadius(level))
                    .layerIndex(1);
        }

        Result result = fixture.CRUD.applyProposal(prop);
        if (!result.isSuccess()) {
            return result;
        }

        // append to canonical path
        fixture.borderPath.add(result.border().id());
        fixture.markSeeded();
        fixture.markPathDirty();

        return result;
    }

    /**
     * {@link #grow()} with the center given: the layer, the radius and the answer are the same, and an empty path
     * starts at {@code center}. Reached through {@code BorderAPI.grow(Level, BlockPos)}.
     */
    // see wiki frontiermode/architecture/border/changes § Mutation surface
    public Result grow(BlockPos center) {
        Satchel.requireServer();

        Level level = fixture.resolveLevel();
        BorderProposal prop = fixture.CRUD.getProposal();

        Optional<Border> tipOpt = tip();
        if (tipOpt.isPresent()) {
            Border previous = tipOpt.get();
            prop.center(center)
                    .radius(nextRadius(level))
                    .layerIndex(previous.layer() + 1);
        } else {
            prop.center(center)
                    .radius(nextRadius(level))
                    .layerIndex(1);
        }

        Result result = fixture.CRUD.applyProposal(prop);
        if (!result.isSuccess()) {
            return result;
        }

        fixture.borderPath.add(result.border().id());
        fixture.markSeeded();
        fixture.markPathDirty();

        return result;
    }

    /** The radius of the Border {@code grow} is about to append: path position is size + 1. */
    private int nextRadius(Level level) {
        return BorderRules.radiusForPathPosition(level, size() + 1);
    }
}
