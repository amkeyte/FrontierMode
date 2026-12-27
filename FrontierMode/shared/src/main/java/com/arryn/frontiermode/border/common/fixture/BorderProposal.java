package com.arryn.frontiermode.border.common.fixture;

import com.arryn.frontiermode.border.common.BorderRules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.UUID;

/**
 * A Border to be: its fields start at the defaults of a first Border, the caller sets what it wants, and
 * {@link BordersCrudFacet#applyProposal(BorderProposal)} validates it and makes the {@link Border}. Get one from
 * {@link BordersCrudFacet#getProposal()}. A proposal is used once: after it has been applied, every setter throws.
 */
// see wiki frontiermode/architecture/border/changes § Proposal identity and validation
public final class BorderProposal {

    private final BordersFixture fixture;

    private boolean consumed = false;

    // ============================================================
    // Identity & UX
    // ============================================================

    private UUID id;
    private String displayName;

    // ============================================================
    // Geometry
    // ============================================================

    private BlockPos center;
    private int radius;

    // ============================================================
    // Topology / progression
    // ============================================================

    private int layerIndex;

    // ============================================================
    // Construction
    // ============================================================

    BorderProposal(
            BordersFixture fixture
    ) {
        this.fixture = fixture;
        applyDefaults();
    }

    // ============================================================
    // Defaults (grouped)
    // ============================================================

    private void applyDefaults() {
        applyIdentityDefaults();
        applyGeometryDefaults();
        applyTopologyDefaults();
    }

    private void applyIdentityDefaults() {
        this.id = UUID.randomUUID();
        this.displayName = fixture.CRUD.getDefaultDisplayName();
    }

    /**
     * Defaults to the first Border's geometry: the rules' initial center and the radius for path
     * position 1.
     */
    private void applyGeometryDefaults() {
        //Level scope = ((LevelScope) fixture.scope()).level();
        Level level = fixture.resolveLevel();
        this.center = BorderRules.chooseInitialCenter(level);
        this.radius = BorderRules.radiusForPathPosition(level, 1);
    }

    private void applyTopologyDefaults() {
        this.layerIndex = 1;
    }



    // ============================================================
    // Fluent mutation API
    // ============================================================

    /**
     * Replaces the fresh id. A proposal that carries an existing Border's id replaces that Border. Use
     * {@link #insert(Border)} for that, which copies every field: setting the id alone keeps this proposal's own
     * default name, center and radius. Nothing enforces it.
     */
    public BorderProposal id(UUID id) {
        requireNotConsumed();
        this.id = id;
        return this;
    }

    /**
     * Not checked here: {@link BordersCrudFacet#applyProposal(BorderProposal)} rejects a blank name and one over {@link
     * com.arryn.frontiermode.border.common.BorderConstants#MAX_DISPLAY_NAME_LENGTH}.
     */
    public BorderProposal displayName(String name) {
        requireNotConsumed();
        this.displayName = name;
        return this;
    }

    public BorderProposal center(BlockPos center) {
        requireNotConsumed();
        this.center = center;
        return this;
    }

    public BorderProposal radius(int radius) {
        requireNotConsumed();
        this.radius = radius;
        return this;
    }

    public BorderProposal layerIndex(int layerIndex) {
        requireNotConsumed();
        this.layerIndex = layerIndex;
        return this;
    }

    // ============================================================
    // Insert
    // ============================================================

    /** Copies every field of {@code b}, id included, so that applying this proposal replaces it. */
    public BorderProposal insert (Border b){
        requireNotConsumed();

        id(b.id());
        displayName(b.displayName());
        center(b.center());
        radius(b.radius());
        layerIndex(b.layer());
        return this;
    }


// ============================================================
    // Actuation
    // ============================================================



    Border create() {
        requireNotConsumed();
        consumed = true;

        return new Border(
                id,
                displayName,
                center,
                radius,
                layerIndex
        );
    }

    // ============================================================
    // Internal helpers
    // ============================================================

    public void requireNotConsumed() {
        if (consumed) {
            throw new IllegalStateException(
                    "BorderProposal has already been applied"
            );
        }
    }

    // ============================================================
    // Accessors for logic / setting
    // ============================================================

    public UUID id() { return id; }
    public String displayName() { return displayName; }
    public BlockPos center() { return center; }
    public int radius() { return radius; }
    public int layerIndex() { return layerIndex; }
}
