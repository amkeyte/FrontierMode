package com.arryn.frontiermode.border.common.fixture;

import com.arryn.frontiermode.core.RecordChange;
import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.fixture.SatchelFixture;
import com.arryn.satchel.common.jig.level.LevelScope;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;

import java.util.*;

/**
 * Border's persisted state for one level: the Borders, and the path, which is the order they were grown in. Reach it
 * only through the four facets, from {@code BorderAPI.PATH/CRUD/RULES/INFO(Level)}, and never by holding a
 * {@code BordersFixture}.
 *
 * <p>The compiler cannot hold that. The class is public because Satchel's {@code FixtureKey<T>} needs {@code T}
 * accessible where the key is made and used ({@code FrontierKeys}, {@code BordersBundle}, {@code BorderJig}), and
 * {@code SatchelBundle.get(FixtureKey<T>)} is open to everyone.
 */
// see wiki frontiermode/architecture/border/runtime § Runtime state
public final class BordersFixture
        extends SatchelFixture {

    private static final String KEY_BORDERS = "borders";
    // The ids of the path's Borders, first to tip.
    private static final String KEY_BORDER_PATH = "border_path";
    // Whether this level's path has ever had a Border: set in BordersPathFacet.grow(), cleared by nothing. An empty
    // path alone cannot tell a new world from one whose Borders an admin removed, so
    // KeeperJigHandlers.onBordersScopeLoaded checks this before it grows the first Border.
    private static final String KEY_SEEDED = "seeded";
    /**
     * Not readiness-gated on its own -- reach only through {@code BorderAPI.PATH(Level)}, never
     * by holding a {@code BordersFixture} reference directly.
     */
    public final BordersPathFacet PATH = new BordersPathFacet(this);

    /**
     * Not readiness-gated on its own -- reach only through {@code BorderAPI.CRUD(Level)}, never
     * by holding a {@code BordersFixture} reference directly.
     */
    public final BordersCrudFacet CRUD = new BordersCrudFacet(this);

    /**
     * Not readiness-gated on its own -- reach only through {@code BorderAPI.RULES(Level)}, never
     * by holding a {@code BordersFixture} reference directly.
     */
    public final BordersRulesFacet RULES = new BordersRulesFacet(this);

    /**
     * Not readiness-gated on its own -- reach only through {@code BorderAPI.INFO(Level)}, never
     * by holding a {@code BordersFixture} reference directly.
     */
    public final BordersInfoFacet INFO = new BordersInfoFacet(this);

    // ---------------------------------------------------------------------
    // Persistence
    // ---------------------------------------------------------------------
    final List<UUID> borderPath = new ArrayList<>();
    private final List<Border> borders;
    private boolean seeded = false;

    // ---------------------------------------------------------------------
    // Construction + persistence registration
    // ---------------------------------------------------------------------
    private String lastLoggedPathSummary;

    public BordersFixture() {
        this.borders = new ArrayList<>();

        // Explicit persistence registration
        registerCustom(
                KEY_BORDERS,
                this::saveBorders,
                this::loadBorders
        );

        registerCustom(
                KEY_SEEDED,
                tag -> tag.putBoolean(KEY_SEEDED, seeded),
                tag -> {
                    if (tag.contains(KEY_SEEDED)) {
                        seeded = tag.getBoolean(KEY_SEEDED);
                    }
                }
        );
    }

    private void saveBorders(CompoundTag root) {
        Satchel.requireServer();

        ListTag list = new ListTag();
        for (Border border : borders) {
            list.add(saveBorder(border));
        }
        root.put(KEY_BORDERS, list);

        ListTag pathTag = new ListTag();
        for (UUID id : borderPath) {
            pathTag.add(NbtUtils.createUUID(id));
        }
        root.put(KEY_BORDER_PATH, pathTag);
    }

    private void loadBorders(CompoundTag root) {
        // Both lists are cleared first, whether or not the blob carries their keys: this callback runs
        // again on every client refresh with no lifecycle transition between, so a load replaces what is
        // here. Appending would duplicate the whole path, and everything read from its order or size
        // would be wrong (indexOf, the tip, the next radius).
        borders.clear();
        borderPath.clear();

        if (root.contains(KEY_BORDERS, Tag.TAG_LIST)) {
            ListTag list = root.getList(KEY_BORDERS, Tag.TAG_COMPOUND);
            for (Tag t : list) {
                borders.add(loadBorder((CompoundTag) t));
            }
        }

        // border path
        if (root.contains(KEY_BORDER_PATH, Tag.TAG_LIST)) {
            ListTag pathTag = root.getList(KEY_BORDER_PATH, Tag.TAG_INT_ARRAY);
            for (Tag tag : pathTag) {
                borderPath.add(NbtUtils.loadUUID(tag));
            }
        }
        // Diagnostic: compare this line on the server and on a connected client after the path grows. A load runs on
        // every client parcel, so it is logged only when the summary changes.
        String pathSummary = "size=" + borderPath.size()
                + ", tip=" + (borderPath.isEmpty() ? "none" : borderPath.get(borderPath.size() - 1));
        if (!pathSummary.equals(lastLoggedPathSummary)) {
            lastLoggedPathSummary = pathSummary;
            OUT.info("[Border] loadBorders(): borderPath after load: " + pathSummary);
        }
    }

    private static CompoundTag saveBorder(Border b) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("id", b.id());
        tag.putInt("x", b.center().getX());
        tag.putInt("y", b.center().getY());
        tag.putInt("z", b.center().getZ());
        tag.putInt("radius", b.radius());
        tag.putInt("layer", b.layer());

        //[Arryn] possibly change displayName default to something useful "Unknown" or something.
        if (b.displayName() != null) {
            tag.putString("displayName", b.displayName());
        }
        return tag;
    }

    private static Border loadBorder(CompoundTag tag) {
        return new Border(
                tag.getUUID("id"),
                tag.getString("displayName"),
                new BlockPos(
                        tag.getInt("x"),
                        tag.getInt("y"),
                        tag.getInt("z")
                ),
                tag.getInt("radius"),
                tag.getInt("layer")
        );
    }

    // ---------------------------------------------------------------------
    // Queries
    // ---------------------------------------------------------------------

    boolean seeded() {
        return seeded;
    }

    /**
     * Marks this level's path as seeded, for good. {@link BordersPathFacet}'s two {@code grow} forms call it when they
     * append, so every way a path grows is covered. See {@code KEY_SEEDED}.
     */
    void markSeeded() {
        if (!seeded) {
            seeded = true;
        }
    }

    // ---------------------------------------------------------------------
    // Lifecycle
    // ---------------------------------------------------------------------
    @Override
    public void onLoaded() {
        super.onLoaded();

        OUT.info("[Border] onLoaded(): Borders loaded: " + borders.size());
    }



    List<Border> all() {
        return Collections.unmodifiableList(borders);
    }

    // ------------------------------------------------------------------
    // New proposal entry
    // ------------------------------------------------------------------

    Optional<Border> get(UUID id) {
        return borders.stream()
                .filter(b -> b.id().equals(id))
                .findFirst();
    }

    RecordChange remove(UUID id) {
        Satchel.requireServer();

        if (!borders.removeIf(b -> b.id().equals(id))) {
            return RecordChange.NO_RECORD;
        }

        // Referential integrity only
        borderPath.removeIf(pathId -> pathId.equals(id));

        markDirty();
        return RecordChange.DONE;
    }

    void markPathDirty() {
        Satchel.requireServer();
        markDirty();
    }

    /** The level this fixture belongs to. */
    Level resolveLevel() {
        if (!(scope() instanceof LevelScope levelScope)) {
            throw new IllegalStateException("Non level scope.");
        }
        return levelScope.level();
    }

    // ------------------------------------------------------------------
    // Accept path
    // ------------------------------------------------------------------
    Border accept(BorderProposal proposal) {
        Satchel.requireServer();

        Border border = proposal.create();

        borders.removeIf(b -> b.id().equals(border.id()));
        borders.add(border);

        markDirty();
        return border;
    }
}
