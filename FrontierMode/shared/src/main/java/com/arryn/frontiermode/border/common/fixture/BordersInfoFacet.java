package com.arryn.frontiermode.border.common.fixture;

import com.arryn.satchel.common.jig.level.LevelScope;
import net.minecraft.world.level.Level;

import java.util.UUID;


/**
 * Facts about the level's Border state itself: its level and scope, whether it is ready, whether its path was ever
 * seeded. Reached through {@code BorderAPI.INFO(Level)}. Border's own classes read the fixture and not this facet, so
 * that the facets do not depend on each other.
 */
public final class BordersInfoFacet {
    private final BordersFixture setting;

    BordersInfoFacet(BordersFixture setting){
        this.setting = setting;
    }

    public LevelScope scope() {
        return (LevelScope) setting.scope();
    }

    public Level level(){
        return ((LevelScope) setting.scope()).level();
    }

    public UUID scopeID() {
        return setting.scope().uuid();
    }

    public long revision() {
        return setting.revision();
    }

    /**
     * Whether this level's path has ever had a Border. {@code KeeperJigHandlers} reads this and not
     * {@code PATH.isEmpty()} before it grows the first one, since an admin may have removed them all.
     */
    public boolean seeded() {
        return setting.seeded();
    }

    /**
     * Whether the fixture has finished loading. {@code BorderAPI}'s facet resolvers can answer earlier than that, while
     * it is still hydrating, so a reader that caches the Borders asks this first.
     */
    public boolean isReady() {
        return setting.isReady();
    }

    //package private accessors

    /** The fixture itself. Package-private, a last resort. */

    BordersFixture owner() {
        return  setting;
    }

}
