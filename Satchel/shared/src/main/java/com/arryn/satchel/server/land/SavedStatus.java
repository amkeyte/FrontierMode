package com.arryn.satchel.server.land;

import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.TagType;
import net.minecraft.nbt.visitors.SkipAll;

/**
 * Reads one thing from a saved chunk as it streams past, how far it was generated, and stops there. A chunk that is not
 * in the file leaves it empty.
 */
public final class SavedStatus implements SkipAll {

    private static final String FULL = "minecraft:full";

    private String status = "";

    /** Whether the chunk was saved fully generated. False if it is not in the file. */
    public boolean isFull() {
        return status.equals(FULL);
    }

    @Override
    public EntryResult visitEntry(TagType<?> type) {
        return type == StringTag.TYPE ? EntryResult.ENTER : EntryResult.SKIP;
    }

    @Override
    public EntryResult visitEntry(TagType<?> type, String name) {
        return name.equals("Status") ? EntryResult.ENTER : EntryResult.SKIP;
    }

    @Override
    public ValueResult visit(String value) {
        status = value;
        return ValueResult.HALT;
    }
}
