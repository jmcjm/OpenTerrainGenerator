package io.github.jmcjm.bte.shared.util;

import io.github.jmcjm.bte.util.minecraft.EntityNames;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;

import java.util.Locale;
import java.util.Optional;

/**
 * Finds the entity type a preset names: the id as written first, then BTE's table of old names.
 */
public final class EntityTypeResolver {

    private EntityTypeResolver() {
    }

    public static Optional<EntityType<?>> resolve(String written) {
        if (written == null || written.isBlank()) {
            return Optional.empty();
        }
        // The table maps current ids to the 1.12 ones (vindicator -> vindication_illager), so a name the
        // game knows must win over it.
        Optional<EntityType<?>> asWritten = lookup(written);
        if (asWritten.isPresent()) {
            return asWritten;
        }
        String alias = EntityNames.toInternalName(written);
        return alias.equals(written) ? Optional.empty() : lookup(alias);
    }

    private static Optional<EntityType<?>> lookup(String name) {
        Identifier id = Identifier.tryParse(name.trim().toLowerCase(Locale.ROOT));
        return id == null ? Optional.empty() : BuiltInRegistries.ENTITY_TYPE.getOptional(id);
    }
}
