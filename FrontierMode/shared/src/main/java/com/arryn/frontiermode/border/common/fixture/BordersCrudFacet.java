package com.arryn.frontiermode.border.common.fixture;


import com.arryn.frontiermode.border.common.BorderConstants;
import com.arryn.frontiermode.border.common.BorderRules;
import com.arryn.frontiermode.core.RecordChange;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The level's list of Borders: proposing, applying, looking up and removing. Reached through
 * {@code BorderAPI.CRUD(Level)}.
 */
public class BordersCrudFacet {
    private final BordersFixture fixture;

    BordersCrudFacet(BordersFixture fixture) {
        this.fixture = fixture;
    }

    /** A fresh proposal, holding a first Border's defaults. */
    public BorderProposal getProposal() {
        return new BorderProposal(fixture);
    }

    /**
     * Validates {@code proposal} and adds its Border, or replaces the one with the same id. A rejected proposal changes
     * nothing, and the {@link Result}'s message says why, for the player to read.
     */
    // see wiki frontiermode/architecture/border/changes § Mutation surface
    public Result applyProposal(BorderProposal proposal) {
        Satchel.requireServer();
        proposal.requireNotConsumed();

        Optional<String> failure = failureReason(proposal);
        if (failure.isEmpty()) {
            Border border = fixture.accept(proposal);
            return Result.success(border);
        }

        return Result.validationRejected(failure.get());
    }

    /**
     * Why {@code proposal} is not acceptable, or empty when it is.
     *
     * <p>Two Borders on one layer are fine. A layer is not a path position, and {@code BorderRules.getRelevant()}
     * settles an overlap on one layer by the nearest center. Unique layers would do harm:
     * {@link BordersPathFacet#grow()} gives the next Border the tip's layer plus one, which any Border off the path may
     * already hold.
     */
    // see wiki frontiermode/architecture/border-vocabulary § Layer
    private Optional<String> failureReason(BorderProposal proposal) {
        Satchel.requireServer();

        int radius = proposal.radius();
        if (radius < BorderConstants.MIN_RADIUS) {
            String reason = "radius " + radius + " is below the minimum " + BorderConstants.MIN_RADIUS + ".";
            OUT.warn("[Border] Rejected proposal: " + reason);
            return Optional.of(reason);
        }

        int layerIndex = proposal.layerIndex();
        // Layer 0 is valid for a Border (an admin's special case); path growth still
        // starts at 1, and a boss record still needs layer 1 or more.
        if (layerIndex < 0) {
            String reason = "negative layer " + layerIndex + ".";
            OUT.warn("[Border] Rejected proposal: " + reason);
            return Optional.of(reason);
        }

        // Every operation takes the name from the default pool or from insert(), so this bound catches a bad caller
        // (border/changes.md § Proposal identity and validation).
        String displayName = proposal.displayName();
        if (displayName == null || displayName.isBlank()) {
            String reason = "displayName is blank.";
            OUT.warn("[Border] Rejected proposal: " + reason);
            return Optional.of(reason);
        }
        if (displayName.length() > BorderConstants.MAX_DISPLAY_NAME_LENGTH) {
            String reason = "displayName \"" + displayName + "\" exceeds max length "
                    + BorderConstants.MAX_DISPLAY_NAME_LENGTH + ".";
            OUT.warn("[Border] Rejected proposal: " + reason);
            return Optional.of(reason);
        }

        // Vanilla's own world limits: a guard against corrupt input, not a gameplay number.
        BlockPos center = proposal.center();
        double horizontalLimit = WorldBorder.MAX_SIZE / 2.0;
        if (Math.abs(center.getX()) > horizontalLimit || Math.abs(center.getZ()) > horizontalLimit) {
            String reason = "center " + center + " outside the world's horizontal coordinate limit"
                    + " [-" + horizontalLimit + ", " + horizontalLimit + "].";
            OUT.warn("[Border] Rejected proposal: " + reason);
            return Optional.of(reason);
        }

        Level level = fixture.resolveLevel();
        int minY = level.getMinBuildHeight();
        int maxY = level.getMaxBuildHeight();
        if (center.getY() < minY || center.getY() >= maxY) {
            String reason = "center " + center + " outside this level's build height range ["
                    + minY + ", " + maxY + ").";
            OUT.warn("[Border] Rejected proposal: " + reason);
            return Optional.of(reason);
        }

        return Optional.empty();
    }

    public RecordChange remove(UUID uuid){
        Satchel.requireServer();

        return fixture.remove(uuid);
    }

    public RecordChange remove(Border border){
        Satchel.requireServer();

        return fixture.remove(border.id());
    }

    public Optional<Border> get(UUID uuid) {
        return fixture.get(uuid);
    }

    /**
     * Every Border of the level, as a copy. {@code fixture.all()} is a live view of the list, fine for a read inside
     * this package, but a caller that loops over it while an operation adds or removes a Border would hit a
     * {@code ConcurrentModificationException}.
     */
    public List<Border> all() {
        return List.copyOf(fixture.all());
    }

    /**
     * A random name from {@code BorderRules}' pool that no Border of this level has, or {@code "unknown"} once all are
     * taken.
     */
    public String getDefaultDisplayName() {
        List<String> names = new ArrayList<>(BorderRules.borderNames());
        if (names.isEmpty()) {
            return "unknown";
        }

        // Shuffle so defaults don't feel deterministic or boring
        Collections.shuffle(names);

        // Collect already-used names
        Set<String> used = new HashSet<>();
        for (Border b : fixture.all()) {
            used.add(b.displayName());
        }

        // Pick the first unused name
        for (String name : names) {
            if (!used.contains(name)) {
                return name;
            }
        }

        // Exhausted the pool
        return "unknown";
    }
}
