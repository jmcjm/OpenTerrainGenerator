package io.github.jmcjm.bte.fabric.portals.components;

import io.github.jmcjm.bte.constants.Constants;
import org.ladysnake.cca.api.v3.component.ComponentKey;
import org.ladysnake.cca.api.v3.component.ComponentRegistry;
import org.ladysnake.cca.api.v3.entity.EntityComponentFactoryRegistry;
import org.ladysnake.cca.api.v3.entity.EntityComponentInitializer;
import org.ladysnake.cca.api.v3.entity.RespawnCopyStrategy;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

public class BTEComponents implements EntityComponentInitializer {

    public static final ComponentKey<BTEPlayerComponent> BTE_PLAYER = ComponentRegistry.getOrCreate(
            Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, "bte_player"),
            BTEPlayerComponent.class
    );

    @Override
    public void registerEntityComponentFactories(EntityComponentFactoryRegistry registry) {
        registry.registerForPlayers(
                BTE_PLAYER,
                BTEPlayerComponentImpl::new,
                RespawnCopyStrategy.ALWAYS_COPY
        );
    }

    public static BTEPlayerComponent get(Player player) {
        return BTE_PLAYER.get(player);
    }
}
