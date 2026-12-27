package io.github.jmcjm.bte.shared.biome.colors;

import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.biome.BiomeColorRule;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The grass and foliage colour rules of BTE biomes, sent to a client when it joins: the biome reaches the
 * client through registry sync, which has no room for a colour that follows the noise.
 */
public record BiomeColorsPayload(Map<String, BiomeColorRules> rules) implements CustomPacketPayload {

    public static final Type<BiomeColorsPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("bte", "biome_colors"));
    public static final StreamCodec<FriendlyByteBuf, BiomeColorsPayload> CODEC =
        CustomPacketPayload.codec(BiomeColorsPayload::write, BiomeColorsPayload::read);

    // Bumped on any change to the layout below; a client that reads another version keeps vanilla colours.
    static final int FORMAT_VERSION = 1;
    private static final int MAX_BIOMES = 65536;
    private static final int MAX_LAYERS = 1024;

    private static final byte NONE = 0;
    private static final byte LEGACY = 1;
    private static final byte LAYERS = 2;

    @Override
    public Type<BiomeColorsPayload> type() {
        return TYPE;
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeVarInt(FORMAT_VERSION);
        buf.writeVarInt(this.rules.size());
        for (Map.Entry<String, BiomeColorRules> entry : this.rules.entrySet()) {
            buf.writeUtf(entry.getKey());
            writeRule(buf, entry.getValue().grass());
            writeRule(buf, entry.getValue().foliage());
        }
    }

    // A payload this client cannot read gives vanilla colours, never a disconnect: the game drops the connection
    // when a decoder throws or leaves bytes unread, so whatever is left is skipped.
    private static BiomeColorsPayload read(FriendlyByteBuf buf) {
        try {
            int version = buf.readVarInt();
            if (version != FORMAT_VERSION) {
                BTELog.warn("Server sent grass and foliage colour rules in format {}, this OTG reads {}; vanilla colours are kept",
                    version, FORMAT_VERSION);
                return unreadable(buf);
            }
            int size = readCount(buf, MAX_BIOMES);
            Map<String, BiomeColorRules> rules = new LinkedHashMap<>();
            for (int i = 0; i < size; i++) {
                String biome = buf.readUtf();
                BiomeColorRule grass = readRule(buf);
                BiomeColorRule foliage = readRule(buf);
                rules.put(biome, new BiomeColorRules(grass, foliage));
            }
            if (buf.isReadable()) {
                throw new IllegalArgumentException(buf.readableBytes() + " bytes left over");
            }
            return new BiomeColorsPayload(rules);
        } catch (RuntimeException e) {
            BTELog.warn("Could not read the server's grass and foliage colour rules ({}); vanilla colours are kept", e.toString());
            return unreadable(buf);
        }
    }

    private static BiomeColorsPayload unreadable(FriendlyByteBuf buf) {
        buf.skipBytes(buf.readableBytes());
        return new BiomeColorsPayload(Map.of());
    }

    private static int readCount(FriendlyByteBuf buf, int max) {
        int count = buf.readVarInt();
        if (count < 0 || count > max || count > buf.readableBytes()) {
            throw new IllegalArgumentException("bad count " + count);
        }
        return count;
    }

    private static void writeRule(FriendlyByteBuf buf, BiomeColorRule rule) {
        if (rule == null) {
            buf.writeByte(NONE);
        } else if (rule.isLegacy()) {
            buf.writeByte(LEGACY);
            buf.writeInt(rule.getBelow());
            buf.writeInt(rule.getAbove());
        } else {
            buf.writeByte(LAYERS);
            int[] colors = rule.getColors();
            float[] maxNoise = rule.getMaxNoise();
            buf.writeVarInt(colors.length);
            for (int i = 0; i < colors.length; i++) {
                buf.writeInt(colors[i]);
                buf.writeFloat(maxNoise[i]);
            }
        }
    }

    private static BiomeColorRule readRule(FriendlyByteBuf buf) {
        byte kind = buf.readByte();
        if (kind == LEGACY) {
            return BiomeColorRule.legacy(buf.readInt(), buf.readInt());
        }
        if (kind == LAYERS) {
            int count = readCount(buf, MAX_LAYERS);
            int[] colors = new int[count];
            float[] maxNoise = new float[count];
            for (int i = 0; i < count; i++) {
                colors[i] = buf.readInt();
                maxNoise[i] = buf.readFloat();
            }
            return BiomeColorRule.layers(colors, maxNoise);
        }
        if (kind != NONE) {
            throw new IllegalArgumentException("unknown rule kind " + kind);
        }
        return null;
    }
}
