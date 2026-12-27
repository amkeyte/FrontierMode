package com.arryn.satchel.common.tracking;

import com.arryn.satchel.Satchel;
import com.arryn.satchel.common.ingress.GlobalConsumers;
import com.arryn.satchel.common.ingress.MobDespawnCheck;
import com.arryn.satchel.common.jig.config.JigPolicies;
import com.arryn.satchel.common.jig.guts.ScopeInfo;
import com.arryn.satchel.common.jig.guts.ScopeInfoImpl;
import com.arryn.satchel.common.trinket.Order;
import com.arryn.satchel.common.trinket.Ticking;
import com.arryn.satchel.common.util.out.OUT;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.Set;

/**
 * {@link MobDespawnCheck} in a real game -- see {@link SatchelHealth}. A line's hook is what a unit test
 * cannot reach, and one that did not attach fails silently, so the probe calls vanilla's own despawn check on mobs of
 * its own and reads what is left:
 * <ul>
 *   <li><b>a mob nobody keeps</b>, far from every player, is heard and despawned, which is what makes the next case
 *   prove something;</li>
 *   <li><b>a kept mob</b> in the same place is heard, stays, and has its idle time restarted;</li>
 *   <li><b>the Wither</b>, which overrides the check, is heard too.</li>
 * </ul>
 * The mobs are built and never added to the level, so no player sees one and nothing else tracks it. Once per world,
 * from the level host's tick, the first time the level holds a player who is not spectating, since vanilla despawns by
 * the distance to one. On Peaceful the same run shows that a keep holds against the Peaceful removal.
 *
 * <p>
 * The check is shared. A line installs {@link #consumers()} on a server ingress; the consumer keeps no state, and tells
 * the probe's mobs from the rest by their entity tags.
 */
// see SAT_207
final class MobDespawnHealthCheck {

    private MobDespawnHealthCheck() {}

    private static final String MODULE = "satchel_health";

    /** Entity tags: one marks a mob of the probe's, one asks for it to be kept, one records that it was heard. */
    private static final String PROBE = "satchel_health.despawn_probe";
    private static final String KEEP = "satchel_health.despawn_keep";
    private static final String HEARD = "satchel_health.despawn_heard";

    /** Further than any mob's despawn distance, and than a test world's players are from each other. */
    private static final double FAR = 100_000.0D;

    static void register() {
        Satchel.contributeLevelTrinket(MODULE, JigPolicies.SideApplicability.SERVER, Order.LATE,
                DespawnProbe.class, DespawnProbe::new);
    }

    /** The probe's consumer, which a line's server ingress installs. */
    static GlobalConsumers consumers() {
        GlobalConsumers consumers = new GlobalConsumers();
        consumers.listenForAll(MobDespawnCheck.class, MobDespawnHealthCheck::onCheck);
        return consumers;
    }

    private static void onCheck(MobDespawnCheck check) {
        Set<String> tags = check.mob().getTags();
        if (!tags.contains(PROBE)) return;
        check.mob().addTag(HEARD);
        if (tags.contains(KEEP)) check.keep();
    }

    private static void violation(String message) {
        SatchelHealth.violation("[SatchelHealth] VIOLATION: despawn check " + message);
    }

    public static final class DespawnProbe implements Ticking {

        @Override
        public void onTickAfter(ScopeInfo info) {
            Level level = ScopeInfoImpl.of(info).level();
            Optional<? extends Player> player = level.players().stream().filter(p -> !p.isSpectator()).findFirst();
            if (player.isEmpty()) return;
            if (!SatchelHealth.firstTime("despawn:server")) return;

            run(level, player.get());
        }

        private static void run(Level level, Player player) {
            Mob control = farFrom(player, EntityType.ZOMBIE.create(level));
            control.checkDespawn();
            if (!heard(control)) {
                violation("was not heard: the line's hook on vanilla's check is not attached, so no mob can be kept");
                return;
            }
            if (!control.isRemoved()) {
                violation("probe's unkept mob, far from every player, was not despawned, so the probe shows nothing "
                        + "about a keep");
                return;
            }

            Mob kept = farFrom(player, EntityType.ZOMBIE.create(level));
            kept.addTag(KEEP);
            kept.setNoActionTime(100);
            kept.checkDespawn();

            Mob wither = farFrom(player, EntityType.WITHER.create(level));
            wither.addTag(KEEP);
            wither.checkDespawn();

            boolean ok = true;
            if (!heard(kept) || kept.isRemoved()) {
                violation("did not keep a mob a consumer kept: heard " + heard(kept) + ", removed " + kept.isRemoved());
                ok = false;
            } else if (kept.getNoActionTime() != 0) {
                violation("left a kept mob's idle time at " + kept.getNoActionTime() + ", expected 0");
                ok = false;
            }
            if (!heard(wither)) {
                violation("was not heard for the Wither, which overrides vanilla's check");
                ok = false;
            }

            if (ok) {
                OUT.info("[SatchelHealth] despawn check probe: an unkept mob was despawned, a kept one stayed with its "
                        + "idle time restarted, and the Wither was asked about too (difficulty "
                        + level.getDifficulty() + ")");
            }
        }

        private static Mob farFrom(Player player, Mob mob) {
            mob.setPos(player.getX() + FAR, player.getY(), player.getZ());
            mob.addTag(PROBE);
            return mob;
        }

        private static boolean heard(Mob mob) {
            return mob.getTags().contains(HEARD);
        }
    }
}
