package io.github.jmcjm.bte.client.colors;

import io.github.jmcjm.bte.shared.biome.colors.BiomeColorRules;
import io.github.jmcjm.bte.shared.biome.colors.BiomeColorSync;
import io.github.jmcjm.bte.shared.biome.colors.BiomeColorsPayload;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.biome.BiomeColorRule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.synth.Noise;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The colour rules the server sent for its BTE biomes. They belong to the connection they came with: on any
 * other server, or before they arrive, grass and leaves keep vanilla's colour.
 */
public final class ClientBiomeColors {

    // 1.12's OTGBiome and vanilla's swamp grass sample this noise (seed 2345) at this scale. Built here because
    // Biome.BIOME_INFO_NOISE is marked for removal.
    private static final Noise BIOME_INFO_NOISE = new SimplexNoise(new WorldgenRandom(new LegacyRandomSource(2345L)), true);
    private static final double NOISE_SCALE = 0.0225D;

    private record State(ClientPacketListener connection, Map<String, BiomeColorRules> rules,
                         Map<Biome, Optional<BiomeColorRules>> byBiome) {
    }

    private static volatile State state;

    private ClientBiomeColors() {
    }

    /** Routes the loaders' payload handlers here; called once when the client starts. */
    public static void install() {
        BiomeColorSync.setClientReceiver(ClientBiomeColors::accept);
    }

    public static void accept(BiomeColorsPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        state = new State(minecraft.getConnection(), Map.copyOf(payload.rules()), new ConcurrentHashMap<>());
        BTELog.info("Received grass and foliage colour rules for {} BTE biomes", payload.rules().size());
        ClientLevel level = minecraft.level;
        if (level != null) {
            level.clearTintCaches();
            minecraft.levelExtractor.allChanged();
        }
    }

    /** Called every client tick: rules of a closed connection are dropped. */
    public static void dropStale() {
        State current = state;
        if (current != null && Minecraft.getInstance().getConnection() != current.connection()) {
            state = null;
        }
    }

    public static int grassColor(Biome biome, double x, double z, int vanillaColor) {
        BiomeColorRules rules = rulesFor(biome);
        return rules == null || rules.grass() == null ? vanillaColor : apply(rules.grass(), x, z, vanillaColor);
    }

    public static int foliageColor(Biome biome, double x, double z, int vanillaColor) {
        BiomeColorRules rules = rulesFor(biome);
        return rules == null || rules.foliage() == null ? vanillaColor : apply(rules.foliage(), x, z, vanillaColor);
    }

    private static int apply(BiomeColorRule rule, double x, double z, int vanillaColor) {
        double noise = BIOME_INFO_NOISE.get(x * NOISE_SCALE, z * NOISE_SCALE);
        // The vanilla colour carries the alpha the renderer expects; BTE colours are plain RGB.
        return (vanillaColor & 0xFF000000) | (rule.apply(noise, vanillaColor) & 0xFFFFFF);
    }

    private static BiomeColorRules rulesFor(Biome biome) {
        State current = state;
        if (current == null) {
            return null;
        }
        Minecraft minecraft = Minecraft.getInstance();
        // Read once: section compile threads run while the render thread may clear the level.
        ClientLevel level = minecraft.level;
        if (minecraft.getConnection() != current.connection() || level == null) {
            return null;
        }
        return current.byBiome().computeIfAbsent(biome, b -> {
            Identifier id = level.registryAccess().lookupOrThrow(Registries.BIOME).getKey(b);
            return Optional.ofNullable(id == null ? null : current.rules().get(id.toString()));
        }).orElse(null);
    }
}
