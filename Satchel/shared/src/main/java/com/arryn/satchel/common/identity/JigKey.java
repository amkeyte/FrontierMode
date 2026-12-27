package com.arryn.satchel.common.identity;



import com.arryn.satchel.common.jig.guts.SatchelJig;
import com.arryn.satchel.common.jig.guts.SatchelScope;

import java.util.UUID;

/**
 * Names a jig. A module keeps one as a constant, builds its jig config with it and finds its jig with it.
 */
public final class JigKey<J extends SatchelJig<? extends SatchelScope>>
        extends SatchelKey<J> {

    /** Names a jig of class {@code type}. The id comes from the name. */
    public JigKey(String name, Class<J> type) {
        super(name, type);
    }

    /**
     * For a key read back from somewhere that also stored its id.
     *
     * @throws IllegalStateException if {@code id} is not the one {@code name} gives
     */
    public JigKey(UUID id, String name, Class<J> type) {
        super(id, name, type);
    }

     /**
      * Checks that {@code key} is a jig key and {@code jig} a jig of exactly the class the key names. A
      * subclass does not pass.
      *
      * @throws IllegalStateException if they don't match
      */
     public static void validateTypes(Object key, Object jig) {

        if (!(key instanceof JigKey<?> jk)) {
            throw new IllegalStateException("Key is not a JigKey: " + key);
        }

        if (!(jig instanceof SatchelJig<?> sj)) {
            throw new IllegalStateException("Object is not a SatchelJig: " + jig);
        }

        Class<?> keyType = jk.type;
        Class<?> jigType = sj.getClass();

        if (keyType != jigType) {
            throw new IllegalStateException(
                    "JigKey type mismatch: key=" + keyType.getName() +
                            ", jig=" + jigType.getName()
            );
        }
    }
}
