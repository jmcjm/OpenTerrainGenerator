package io.github.jmcjm.bte.shared.rules;

import io.github.jmcjm.bte.shared.platform.GameInternals;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Messages and items for players who enter and leave dimensions. The save of a player holds the dimension that was
 * handled last. It is written together with the inventory, so nothing is given twice or missed when a player relogs,
 * dies or the server crashes, whatever way leads into the other dimension. Spectators are left alone: the note stays
 * as it is until they play again, and then counts for the dimension they are in.
 */
public final class PlayerVisits {

    /** Noted for a new player who starts as a spectator, and so has not entered any dimension yet. */
    private static final String NOWHERE = "";

    private PlayerVisits() {}

    /** A player has logged in. */
    public static void loggedIn(ServerPlayer player) {
        if (!DimensionRulesManager.hasVisitRules()) return;
        boolean isNew = player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) == 0;
        if (GameInternals.visitedDimension(player) == null) {
            if (!isNew) {
                // A player from before BTE noted dimensions, or before this world had such rules.
                note(player);
            } else if (player.isSpectator()) {
                GameInternals.setVisitedDimension(player, NOWHERE);
            }
        }
        if (!update(player) && !player.isSpectator()) welcome(player);
    }

    /** A living player is in another dimension now. */
    public static void changedDimension(ServerPlayer player) {
        if (DimensionRulesManager.hasVisitRules()) update(player);
    }

    /** The game mode of a player has changed, maybe from spectator, and maybe in another dimension than the noted one. */
    public static void changedGameMode(ServerPlayer player) {
        if (!DimensionRulesManager.hasVisitRules()) return;
        if (GameInternals.visitedDimension(player) == null) note(player);
        else update(player);
    }

    /** @param hasDied false for a player who came back from the End alive */
    public static void respawned(ServerPlayer player, boolean hasDied) {
        if (!DimensionRulesManager.hasVisitRules()) return;
        update(player);
        DimensionRules rules = DimensionRulesManager.get(player.level().dimension());
        if (hasDied && rules != null && !player.isSpectator()) exchange(player, List.of(), rules.itemsOnRespawn());
    }

    /** Lets the player leave the noted dimension and enter the current one, if they differ. */
    private static boolean update(ServerPlayer player) {
        // The inventory of a dead player is gone; the respawn comes here again.
        if (player.isDeadOrDying() || player.isSpectator()) return false;
        String visited = GameInternals.visitedDimension(player);
        if (player.level().dimension().identifier().toString().equals(visited)) return false;
        note(player);

        DimensionRules left = rules(visited);
        if (left != null) {
            tell(player, left.departMessage());
            exchange(player, left.itemsLostOnLeave(), left.itemsOnLeave());
        }
        welcome(player);
        DimensionRules entered = DimensionRulesManager.get(player.level().dimension());
        if (entered != null) exchange(player, entered.itemsLostOnJoin(), entered.itemsOnJoin());
        return true;
    }

    private static @Nullable DimensionRules rules(@Nullable String dimension) {
        Identifier id = dimension == null ? null : Identifier.tryParse(dimension);
        return id == null ? null : DimensionRulesManager.get(ResourceKey.<Level>create(Registries.DIMENSION, id));
    }

    private static void note(ServerPlayer player) {
        GameInternals.setVisitedDimension(player, player.level().dimension().identifier().toString());
    }

    private static void welcome(ServerPlayer player) {
        DimensionRules rules = DimensionRulesManager.get(player.level().dimension());
        if (rules != null) tell(player, rules.welcomeMessage());
    }

    private static void tell(ServerPlayer player, @Nullable String message) {
        if (message != null) player.sendSystemMessage(Component.literal(message));
    }

    private static void exchange(ServerPlayer player, List<RuleItem> lost, List<RuleItem> added) {
        boolean hasLost = false;
        for (RuleItem item : lost) hasLost |= item.takeFrom(player);
        added.forEach(item -> item.giveTo(player));
        if (hasLost) tell(player, "Items have been removed from your inventory");
        if (!added.isEmpty()) tell(player, "Items have been added to your inventory");
        if (hasLost || !added.isEmpty()) player.containerMenu.broadcastChanges();
    }
}
