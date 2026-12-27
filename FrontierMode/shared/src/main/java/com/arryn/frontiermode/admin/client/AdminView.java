package com.arryn.frontiermode.admin.client;

import com.arryn.frontiermode.admin.common.DebugViewTick;
import com.arryn.frontiermode.admin.common.Role;
import com.arryn.frontiermode.border.BorderAPI;
import com.arryn.frontiermode.border.common.fixture.Border;
import com.arryn.frontiermode.boss.BossMarkers;
import com.arryn.frontiermode.sentinel.SentinelMarkers;
import com.arryn.satchel.common.platform.PlatformBound;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The debug view: one toggle, like F3, that shows what a playtester wants to see: a colored marker above bosses,
 * Sentinels and Ferals, the name tag on bosses, the damage of each hit the player lands, and the border rings. Each
 * line folder draws the markers, the numbers and the rings ({@code AdminViewMarkers}, {@code AdminViewHits},
 * {@code AdminViewRings}) from what {@code DebugViewTick} holds, which they read through this class.
 *
 * <p>It is entirely client-side and per player: nothing is sent, the server never sets the flags, and normal play shows
 * none of it. {@code /admin debug view <true|false>}, operators only, default off, not persisted.
 *
 * <p>The client already knows which mobs to mark: bosses and Sentinels through the synced {@link BossMarkers} and
 * {@link SentinelMarkers}, Ferals by position. While the view is on, each tick {@link #mark} rebuilds the set of marked
 * mobs and their roles and shows the name tag on each boss's local copy, again every tick in case the server resends
 * it. The tick and all of the state, the on/off flag included, belong to {@code DebugViewTick}, a Trinket on the client
 * player host, which puts back what it touched when the view goes off. So the view ends with the player's scope: a
 * quit, a new world and a join to a server each start with it off, and a change of dimension keeps it. This class keeps
 * no state.
 *
 * <p>It draws markers and not vanilla's glow outline, because the outline is drawn only from an entity flag the server
 * syncs: {@code Entity#setGlowingTag} on the client writes the flag's own current value back.
 *
 * <p>The command is registered on the client's command dispatcher by each line's {@code AdminViewClient}. The client's
 * and the server's commands are separate, so this one runs locally whatever the server's own {@code /admin} holds, and
 * only for an operator (permission level 2), as that one does.
 */
// see wiki frontiermode/architecture/admin-tools § Debug view
@PlatformBound(reason = "commands")
public final class AdminView {

    // How long a hit number stays on show: 2 seconds.
    private static final int HIT_TICKS = 40;

    private AdminView() {
    }

    /** Registers {@code /admin debug view <true|false>} on the client command dispatcher. */
    public static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("admin")
                        // The source carries the player's own synced permission level, so this is the same
                        // operator gate the server's /admin tree has.
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.literal("debug")
                                .then(Commands.literal("view")
                                        .then(Commands.argument("visible", BoolArgumentType.bool())
                                                .executes(ctx -> {
                                                    boolean value = BoolArgumentType.getBool(ctx, "visible");
                                                    Player player = Minecraft.getInstance().player;
                                                    Optional<DebugViewTick> view = player == null
                                                            ? Optional.empty() : DebugViewTick.of(player);
                                                    if (view.isEmpty()) {
                                                        ctx.getSource().sendFailure(Component.literal(
                                                                "[Admin][Debug] The view is not ready yet: the"
                                                                        + " player's scope is not up. Try again in a moment."));
                                                        return 0;
                                                    }
                                                    view.get().set(value);
                                                    ctx.getSource().sendSuccess(
                                                            () -> Component.literal("[Admin][Debug] View: "
                                                                    + (value ? "ON" : "OFF")),
                                                            false);
                                                    return 1;
                                                })
                                        )
                                )
                        )
        );
    }

    /** The mobs to mark this frame and their roles; empty while the view is off or the player's scope isn't ready. */
    public static Map<Mob, Role> marked() {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return Map.of();
        }
        return DebugViewTick.of(player).map(DebugViewTick::marked).orElse(Map.of());
    }

    /** The hit numbers to draw this frame; empty while the view is off or the player's scope isn't ready. */
    public static Map<LivingEntity, DebugViewTick.Hit> hits() {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return Map.of();
        }
        return DebugViewTick.of(player).map(DebugViewTick::hits).orElse(Map.of());
    }

    /** The Borders to draw rings for, in the local player's level; empty while the view is off or not ready. */
    public static List<Border> rings() {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return List.of();
        }
        return DebugViewTick.of(player).map(view -> view.rings(player.level())).orElse(List.of());
    }

    /**
     * Rebuilds {@code marked} for this tick and records in {@code touched} each entity it set a name tag
     * visible on. Called every client tick by {@code DebugViewTick} while the view is on.
     */
    public static void mark(Level level, Map<Mob, Role> marked, Set<Entity> touched) {
        if (!(level instanceof ClientLevel clientLevel)) {
            return;
        }
        marked.clear();
        for (Entity entity : clientLevel.entitiesForRendering()) {
            if (!(entity instanceof Mob mob)) {
                continue;
            }
            Role role = roleOf(mob);
            if (role == null) {
                continue;
            }
            marked.put(mob, role);
            if (role.tagged()) {
                mob.setCustomNameVisible(true);
                touched.add(mob);
            }
        }
    }

    /**
     * Counts each hit number down a tick, dropping the spent and the removed, then compares each living entity's health
     * with its reading from the tick before. A drop whose last damage source names {@code player} shows the amount lost
     * on that entity for 40 ticks, in place of any number it has. A rise updates the reading and shows nothing, and an
     * entity seen for the first time is read and shows nothing. Called every client tick by {@code DebugViewTick} while
     * the view is on.
     */
    // see wiki frontiermode/architecture/admin-tools § Debug view
    public static void trackHits(Player player, Map<LivingEntity, Float> readings,
                                 Map<LivingEntity, DebugViewTick.Hit> hits) {
        if (!(player.level() instanceof ClientLevel clientLevel)) {
            return;
        }
        hits.values().forEach(DebugViewTick.Hit::tick);
        hits.entrySet().removeIf(entry -> entry.getKey().isRemoved() || !entry.getValue().onShow());
        for (Entity entity : clientLevel.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living)) {
                continue;
            }
            float health = living.getHealth();
            Float before = readings.put(living, health);
            if (before == null || health >= before) {
                continue;
            }
            var source = living.getLastDamageSource();
            if (source != null && source.getEntity() == player) {
                float amount = before - health;
                hits.put(living, new DebugViewTick.Hit(amount, HIT_TICKS));
            }
        }
    }

    // A boss first, then a sentinel (a sentinel in the Wilds is Feral-tagged too), then a Feral.
    private static Role roleOf(Mob mob) {
        if (BossMarkers.isLiveBoss(mob)) {
            return Role.BOSS;
        }
        if (SentinelMarkers.isSentinel(mob)) {
            return Role.SENTINEL;
        }
        return isFeral(mob) ? Role.FERAL : null;
    }

    /**
     * Feral by position: the client holds no Feral record (MobData is server-only). Every real hostile past the
     * Frontier is Feral, so a {@code MONSTER}-category mob other than a Slime, standing where
     * {@code BorderAPI.frontierDistanceAt} is positive (the client computes it from the Borders fixture it
     * holds from the bundle's first parcel), is marked. Exact except at the edges; the Inspect Stick shows the record.
     */
    private static boolean isFeral(Mob mob) {
        return mob.getType().getCategory() == MobCategory.MONSTER
                && !(mob instanceof Slime)
                && BorderAPI.frontierDistanceAt(mob.level(), mob.blockPosition()) > 0;
    }
}
