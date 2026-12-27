package io.github.jmcjm.bte.shared.materials;

import io.github.jmcjm.bte.util.materials.LocalMaterialTag;
import lombok.Getter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

@Getter
public class SharedMaterialTag extends LocalMaterialTag {
    private final TagKey<Block> key;
    public SharedMaterialTag(TagKey<Block> key, String name) {
        super(name);
        this.key = key;
    }

    public static LocalMaterialTag ofString(String tag) {
        if (!tag.contains(":") ||
                (!tag.startsWith("#") && !tag.startsWith("bte"))
        ) {
            return null;
        }
        TagKey<Block> tagKey = TagKey.create(Registries.BLOCK, Identifier.parse(tag.startsWith("#") ? tag.substring(1) : tag));
        return new SharedMaterialTag(tagKey, tag);
    }

}
