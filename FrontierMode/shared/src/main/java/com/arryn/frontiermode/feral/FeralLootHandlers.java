package com.arryn.frontiermode.feral;


/**
 * Feral's no-free-loot rule: a Feral mob drops nothing, however it dies. The re-entry kill would be the way to cheat
 * (lure it across the border and let the sweep kill it, with no risk taken), and a kill in combat drops through the
 * same vanilla death path, so both are closed and nothing has to tell them apart. Experience counts as loot too.
 *
 * <p>The consumers of {@link FeralDrops} and {@link FeralExperience}. The ingress's resolvers ask for the Feral record,
 * so no other mob reaches here, and a consumer only vetoes.
 */
// see wiki frontiermode/architecture/feral/spawning § No free loot
final class FeralLootHandlers {

    private FeralLootHandlers() {
    }

    static void onFeralDrops(FeralDrops event) {
        event.suppress();
    }

    static void onFeralExperience(FeralExperience event) {
        event.suppress();
    }
}
