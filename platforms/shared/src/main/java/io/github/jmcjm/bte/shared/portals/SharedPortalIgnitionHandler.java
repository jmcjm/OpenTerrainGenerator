package io.github.jmcjm.bte.shared.portals;

import io.github.jmcjm.bte.shared.gen.SharedBTEChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

import java.util.List;

public final class SharedPortalIgnitionHandler {

    private SharedPortalIgnitionHandler() {}

    public static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hitResult) {
        if (level.isClientSide()) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel serverLevel)) return InteractionResult.PASS;

        Ignition ignition = findIgnition(player, serverLevel, hand, hitResult);
        if (ignition == null) return InteractionResult.PASS;

        ignition.frame().placePortalBlocks(ignition.target().portalKey());
        useIgnitionSource(player, hand);
        return InteractionResult.SUCCESS;
    }

    /** An empty frame that a click lights, and the destination its blocks and the item stand for. */
    public record Ignition(PortalTarget target, SharedBTEPortalBlock.PortalSize frame) {}

    /** What a click on a block with the held item would light, or null. Changes nothing. */
    public static @Nullable Ignition findIgnition(Player player, ServerLevel serverLevel, InteractionHand hand, BlockHitResult hitResult) {
        List<PortalTarget> targets = PortalTargetResolver.resolveTargets();

        if (serverLevel.dimension() != Level.OVERWORLD &&
            !(serverLevel.getChunkSource().getGenerator() instanceof SharedBTEChunkGenerator) &&
            targets.stream().noneMatch(t -> t.levelKey().equals(serverLevel.dimension()))) {
            return null;
        }

        ItemStack stack = player.getItemInHand(hand);
        BlockPos hitPos = hitResult.getBlockPos();
        BlockPos portalPos = hitPos.relative(hitResult.getDirection());

        for (PortalTarget target : targets) {
            if (!isIgnitionSource(stack, target.ignitionSource())) {
                continue;
            }

            boolean adjacentToFrame = false;
            for (Direction dir : Direction.values()) {
                if (SharedPortalConfigResolver.isFrameBlock(serverLevel.getBlockState(portalPos.relative(dir)), target.frameBlocks())) {
                    adjacentToFrame = true;
                    break;
                }
            }

            if (!adjacentToFrame) {
                continue;
            }

            SharedBTEPortalBlock.PortalSize frame = SharedBTEPortalBlock.findEmptyFrame(serverLevel, portalPos, target.frameBlocks(),
                    target.minWidth(), target.maxWidth(), target.minHeight(), target.maxHeight());
            if (frame != null) {
                return new Ignition(target, frame);
            }
        }

        return null;
    }

    /** The sound, the swing and the wear of lighting a portal with the held item. */
    public static void useIgnitionSource(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        player.playSound(SoundEvents.FLINTANDSTEEL_USE, 1.0F, 1.0F);
        player.swing(hand, SwingAnimation.DEFAULT, false);

        if (!player.isCreative()) {
            if (stack.isDamageableItem()) {
                stack.hurtAndBreak(1, player,
                        hand == InteractionHand.MAIN_HAND
                                ? net.minecraft.world.entity.EquipmentSlot.MAINHAND
                                : net.minecraft.world.entity.EquipmentSlot.OFFHAND);
            } else {
                stack.shrink(1);
            }
        }
    }

    private static boolean isIgnitionSource(ItemStack stack, String ignitionSource) {
        if (ignitionSource == null || ignitionSource.isEmpty()) return false;
        Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return itemId.toString().equals(ignitionSource);
    }
}
