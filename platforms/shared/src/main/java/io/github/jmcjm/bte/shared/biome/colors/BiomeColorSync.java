package io.github.jmcjm.bte.shared.biome.colors;

import io.github.jmcjm.bte.config.settings.biome.BiomeVisualSettings;
import io.github.jmcjm.bte.util.biome.BiomeColorRule;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Server side: the colour rules of every registered BTE biome. Client side: where a received payload goes.
 */
public final class BiomeColorSync {

    private static final Map<String, BiomeColorRules> SERVER_RULES = new ConcurrentHashMap<>();
    private static volatile Consumer<BiomeColorsPayload> clientReceiver;

    private BiomeColorSync() {
    }

    public static void record(String biomeId, BiomeVisualSettings visualSettings) {
        BiomeColorRule grass = visualSettings.getGrassColorRule();
        BiomeColorRule foliage = visualSettings.getFoliageColorRule();
        if (grass == null && foliage == null) {
            SERVER_RULES.remove(biomeId);
        } else {
            SERVER_RULES.put(biomeId, new BiomeColorRules(grass, foliage));
        }
    }

    /** Called when a server stops: the next one records the biomes of its own registry load. */
    public static void clear() {
        SERVER_RULES.clear();
    }

    public static BiomeColorsPayload payload() {
        return new BiomeColorsPayload(new LinkedHashMap<>(SERVER_RULES));
    }

    public static void setClientReceiver(Consumer<BiomeColorsPayload> receiver) {
        clientReceiver = receiver;
    }

    /** Called by a loader's network handler; does nothing where no client part is installed. */
    public static void receive(BiomeColorsPayload payload) {
        Consumer<BiomeColorsPayload> receiver = clientReceiver;
        if (receiver != null) {
            receiver.accept(payload);
        }
    }
}
