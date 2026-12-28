package io.github.jmcjm.bte.config.settings.preset;

import io.github.jmcjm.bte.config.io.SettingsMap;
import io.github.jmcjm.bte.config.settings.ConfigSection;
import io.github.jmcjm.bte.config.settingtype.Setting;
import io.github.jmcjm.bte.config.settingtype.Settings;
import lombok.Builder;
import lombok.Getter;

/** What players can do in a dimension, and what they are told and given there. */
@Builder
@Getter
public class PlayerRuleSettings extends ConfigSection {
    /** The gravity of Minecraft. */
    public static final double DEFAULT_GRAVITY = 0.08;

    private final double gravityFactor;
    private final boolean playersCanBreakBlocks;
    private final boolean playersCanPlaceBlocks;
    private final boolean explosionsCanBreakBlocks;
    private final String welcomeMessage;
    private final String departMessage;
    private final String itemsToAddOnJoinDimension;
    private final String itemsToRemoveOnJoinDimension;
    private final String itemsToAddOnLeaveDimension;
    private final String itemsToRemoveOnLeaveDimension;
    private final String itemsToAddOnRespawn;

    public static final Setting<Double> GRAVITY_FACTOR = Settings.doubleSetting(
            "GravityFactor", DEFAULT_GRAVITY, 0, 1,
            t -> ((PlayerRuleSettings) t).getGravityFactor(),
            "How strongly everything falls, 0.08 by default. 0.04 is half the gravity: higher jumps, slower falls and less fall damage."
    );
    public static final Setting<Boolean> PLAYERS_CAN_BREAK_BLOCKS = Settings.booleanSetting(
            "PlayersCanBreakBlocks", true,
            t -> ((PlayerRuleSettings) t).isPlayersCanBreakBlocks(),
            "With false no player can break blocks in this dimension, not even in creative mode or as an operator."
    );
    public static final Setting<Boolean> PLAYERS_CAN_PLACE_BLOCKS = Settings.booleanSetting(
            "PlayersCanPlaceBlocks", true,
            t -> ((PlayerRuleSettings) t).isPlayersCanPlaceBlocks(),
            "With false no player can place blocks in this dimension, not even in creative mode or as an operator."
    );
    public static final Setting<Boolean> EXPLOSIONS_CAN_BREAK_BLOCKS = Settings.booleanSetting(
            "ExplosionsCanBreakBlocks", true,
            t -> ((PlayerRuleSettings) t).isExplosionsCanBreakBlocks(),
            "With false explosions break no blocks and start no fire in this dimension. They still hurt players and mobs."
    );
    public static final Setting<String> WELCOME_MESSAGE = Settings.stringSetting(
            "WelcomeMessage", "",
            t -> ((PlayerRuleSettings) t).getWelcomeMessage(),
            "The chat message for a player who enters this dimension or logs in there."
    );
    public static final Setting<String> DEPART_MESSAGE = Settings.stringSetting(
            "DepartMessage", "",
            t -> ((PlayerRuleSettings) t).getDepartMessage(),
            "The chat message for a player who leaves this dimension."
    );
    public static final Setting<String> ITEMS_TO_ADD_ON_JOIN_DIMENSION = Settings.stringSetting(
            "ItemsToAddOnJoinDimension", "",
            t -> ((PlayerRuleSettings) t).getItemsToAddOnJoinDimension(),
            "Items for a player who enters this dimension. Each item is { \"name\", \"amount\" }, with the name as in /give:",
            "{ \"minecraft:bread\", \"5\" }, { \"diamond_sword[enchantments={sharpness:5}]\", \"1\" }",
            "The format of OTG 1.12.2 works too: { \"diamond_sword\", \"1\", \"0\", \"{ench:[{id:16,lvl:5}]}\" }"
    );
    public static final Setting<String> ITEMS_TO_REMOVE_ON_JOIN_DIMENSION = Settings.stringSetting(
            "ItemsToRemoveOnJoinDimension", "",
            t -> ((PlayerRuleSettings) t).getItemsToRemoveOnJoinDimension(),
            "Items that a player who enters this dimension loses, also from the ender chest. The amount -1 takes all of them."
    );
    public static final Setting<String> ITEMS_TO_ADD_ON_LEAVE_DIMENSION = Settings.stringSetting(
            "ItemsToAddOnLeaveDimension", "",
            t -> ((PlayerRuleSettings) t).getItemsToAddOnLeaveDimension(),
            "Items for a player who leaves this dimension."
    );
    public static final Setting<String> ITEMS_TO_REMOVE_ON_LEAVE_DIMENSION = Settings.stringSetting(
            "ItemsToRemoveOnLeaveDimension", "",
            t -> ((PlayerRuleSettings) t).getItemsToRemoveOnLeaveDimension(),
            "Items that a player who leaves this dimension loses, also from the ender chest. The amount -1 takes all of them."
    );
    public static final Setting<String> ITEMS_TO_ADD_ON_RESPAWN = Settings.stringSetting(
            "ItemsToAddOnRespawn", "",
            t -> ((PlayerRuleSettings) t).getItemsToAddOnRespawn(),
            "Items for a player who respawns in this dimension after death."
    );

    public static PlayerRuleSettings getPlayerRuleSettings(SettingsMap reader) {
        return builder()
                .gravityFactor(reader.getSetting(GRAVITY_FACTOR))
                .playersCanBreakBlocks(reader.getSetting(PLAYERS_CAN_BREAK_BLOCKS))
                .playersCanPlaceBlocks(reader.getSetting(PLAYERS_CAN_PLACE_BLOCKS))
                .explosionsCanBreakBlocks(reader.getSetting(EXPLOSIONS_CAN_BREAK_BLOCKS))
                .welcomeMessage(reader.getSetting(WELCOME_MESSAGE))
                .departMessage(reader.getSetting(DEPART_MESSAGE))
                .itemsToAddOnJoinDimension(reader.getSetting(ITEMS_TO_ADD_ON_JOIN_DIMENSION))
                .itemsToRemoveOnJoinDimension(reader.getSetting(ITEMS_TO_REMOVE_ON_JOIN_DIMENSION))
                .itemsToAddOnLeaveDimension(reader.getSetting(ITEMS_TO_ADD_ON_LEAVE_DIMENSION))
                .itemsToRemoveOnLeaveDimension(reader.getSetting(ITEMS_TO_REMOVE_ON_LEAVE_DIMENSION))
                .itemsToAddOnRespawn(reader.getSetting(ITEMS_TO_ADD_ON_RESPAWN))
                .build();
    }

    public void writeSettings(SettingsMap writer) {
        writer.putSetting(GRAVITY_FACTOR, this);
        writer.putSetting(PLAYERS_CAN_BREAK_BLOCKS, this);
        writer.putSetting(PLAYERS_CAN_PLACE_BLOCKS, this);
        writer.putSetting(EXPLOSIONS_CAN_BREAK_BLOCKS, this);
        writer.putSetting(WELCOME_MESSAGE, this);
        writer.putSetting(DEPART_MESSAGE, this);
        writer.putSetting(ITEMS_TO_ADD_ON_JOIN_DIMENSION, this);
        writer.putSetting(ITEMS_TO_REMOVE_ON_JOIN_DIMENSION, this);
        writer.putSetting(ITEMS_TO_ADD_ON_LEAVE_DIMENSION, this);
        writer.putSetting(ITEMS_TO_REMOVE_ON_LEAVE_DIMENSION, this);
        writer.putSetting(ITEMS_TO_ADD_ON_RESPAWN, this);
    }

    @Override
    public String getSectionName() {
        return "Player Rule Settings";
    }
}
