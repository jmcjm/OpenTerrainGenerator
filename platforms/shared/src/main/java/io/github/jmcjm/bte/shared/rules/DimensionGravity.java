package io.github.jmcjm.bte.shared.rules;

import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.shared.platform.GameInternals;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;

/**
 * {@code GravityFactor}. Living entities have attributes for it, which the game sends to every client, so players move
 * as they expect. Everything else falls by a fixed number in its own class; BTE adds the difference before it ticks.
 */
final class DimensionGravity {

    private static final Identifier MODIFIER = Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, "dimension_gravity");
    /** The range of the attribute. */
    private static final double MAX_SAFE_FALL = 1024;

    private DimensionGravity() {}

    /** Called before the levels tick. */
    static void tick(MinecraftServer server) {
        boolean isRunning = server.tickRateManager().runsNormally();
        for (ServerLevel level : server.getAllLevels()) {
            double gravity = gravity(level);
            if (gravity == 1) {
                // Only a player keeps the modifiers in another dimension.
                level.players().forEach(DimensionGravity::release);
                continue;
            }
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof LivingEntity living) {
                    apply(living, gravity);
                } else if (isRunning && level.isPositionEntityTicking(entity.blockPosition())) {
                    correct(entity, gravity);
                }
            }
        }
    }

    private static double gravity(ServerLevel level) {
        DimensionRules rules = DimensionRulesManager.get(level.dimension());
        return rules == null ? 1 : rules.gravity();
    }

    private static void release(ServerPlayer player) {
        remove(player, Attributes.GRAVITY);
        remove(player, Attributes.SAFE_FALL_DISTANCE);
        remove(player, Attributes.FALL_DAMAGE_MULTIPLIER);
    }

    private static void remove(LivingEntity entity, Holder<Attribute> attribute) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance != null && instance.hasModifier(MODIFIER)) instance.removeModifier(MODIFIER);
    }

    private static void apply(LivingEntity entity, double gravity) {
        AttributeInstance own = entity.getAttribute(Attributes.GRAVITY);
        if (own == null) return;
        AttributeModifier present = own.getModifier(MODIFIER);
        if (present != null && present.amount() == gravity - 1) return;
        set(own, gravity - 1, Operation.ADD_MULTIPLIED_TOTAL);
        AttributeInstance safeFall = entity.getAttribute(Attributes.SAFE_FALL_DISTANCE);
        if (safeFall != null) set(safeFall, safeFall(safeFall.getBaseValue(), gravity) - safeFall.getBaseValue(), Operation.ADD_VALUE);
        AttributeInstance damage = entity.getAttribute(Attributes.FALL_DAMAGE_MULTIPLIER);
        if (damage != null) set(damage, gravity * gravity - 1, Operation.ADD_MULTIPLIED_TOTAL);
    }

    private static void set(AttributeInstance attribute, double amount, Operation operation) {
        attribute.addOrUpdateTransientModifier(new AttributeModifier(MODIFIER, amount, operation));
    }

    /**
     * The height that does no harm. 1.12.2 changed a fall of d blocks into (d + 3) * gravity - 3 / gravity, took off the
     * safe height of the game and multiplied the rest with the gravity. This is the same formula solved for d. With
     * more gravity than usual it also hurt players who only jumped; here one block is always safe.
     */
    static double safeFall(double usual, double gravity) {
        if (gravity == 0) return MAX_SAFE_FALL;
        return Math.clamp((usual + 3 / gravity) / gravity - 3, Math.min(usual, 1), MAX_SAFE_FALL);
    }

    private static void correct(Entity entity, double gravity) {
        double own = entity.getGravity();
        if (own == 0 || entity.isPassenger() || !GameInternals.ticksNext(entity) || !fallsNow(entity)) return;
        entity.addDeltaMovement(0, own * (1 - gravity), 0);
        // Clients count with the usual gravity, so they need the real speed in every tick.
        if (!entity.onGround()) entity.needsSync = true;
    }

    private static boolean fallsNow(Entity entity) {
        return switch (entity) {
            // A stuck arrow comes loose when it gets a speed.
            case AbstractArrow arrow -> arrow.getDeltaMovement().lengthSqr() > 0;
            // The game of the player moves it, and that one knows only the usual gravity.
            case AbstractBoat boat -> !(boat.getControllingPassenger() instanceof Player) && !boat.isInWater() && !boat.isInLava();
            case ItemEntity item -> !item.isInWater() && !item.isInLava();
            case ExperienceOrb orb -> !orb.isInWater();
            // These fly without gravity, and 1.12.2 left the hook alone.
            case ShulkerBullet bullet -> false;
            case FishingHook hook -> false;
            default -> true;
        };
    }
}
