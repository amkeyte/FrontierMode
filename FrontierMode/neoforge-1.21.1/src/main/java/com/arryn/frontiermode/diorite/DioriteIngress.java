package com.arryn.frontiermode.diorite;

import com.arryn.frontiermode.FrontierKeys;
import com.arryn.satchel.common.ingress.IngressConfig;
import com.arryn.satchel.common.ingress.ModuleSignal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.Optional;

/**
 * {@code neoforge-1.21.1}'s ingress for the diorite module: NeoForge's tool-modification event translated to
 * {@link BlockStripped}, with {@link DioriteConsumers} installed. It listens at lowest priority and does not receive
 * cancelled firings, so a mod that cancels the change wins. The mod entry registers {@link #build()} through a lambda,
 * server side, so this class loads when the server side boots.
 */
public final class DioriteIngress {

    private DioriteIngress() {
    }

    public static IngressConfig build() {
        IngressConfig ingress = new IngressConfig(FrontierKeys.DIORITE_INGRESS);
        ingress.priority(EventPriority.LOWEST).translate(BlockEvent.BlockToolModificationEvent.class,
                BlockStripped.class, DioriteIngress::resolveStripped, ForgeBlockStripped::new);
        ingress.consumers(DioriteConsumers.declare());
        return ingress;
    }

    /** Only reads the event's values and hands them to the shared test; the position when the firing strips. */
    private static Optional<BlockPos> resolveStripped(BlockEvent.BlockToolModificationEvent event) {
        ItemAbility action = event.getItemAbility();
        BlockState original = event.getState();
        // The block's own answer is asked of the block, not the state, so the event is not fired again.
        boolean strips = BlockStripped.strips(action == ItemAbilities.AXE_STRIP, event.isSimulated(), original,
                event.getFinalState(),
                () -> original.getBlock().getToolModifiedState(original, event.getContext(), action, true));
        return strips ? Optional.of(event.getPos()) : Optional.empty();
    }

    /** {@link BlockStripped} over NeoForge's tool-modification event. */
    static final class ForgeBlockStripped extends ModuleSignal<BlockEvent.BlockToolModificationEvent, BlockPos>
            implements BlockStripped {

        private final Level level;
        private final Direction face;

        ForgeBlockStripped(BlockEvent.BlockToolModificationEvent forgeEvent, BlockPos pos) {
            super(forgeEvent, pos);
            // From the use context: the event's own level is a LevelAccessor, and its player can be null (a machine).
            this.level = forgeEvent.getContext().getLevel();
            this.face = forgeEvent.getContext().getClickedFace();
        }

        @Override
        public Level level() {
            return level;
        }

        @Override
        public Direction face() {
            return face;
        }
    }
}
