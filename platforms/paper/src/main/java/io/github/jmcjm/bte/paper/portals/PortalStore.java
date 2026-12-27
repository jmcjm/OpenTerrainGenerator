package io.github.jmcjm.bte.paper.portals;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import io.github.jmcjm.bte.util.BTELog;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The portals of a world and the file they are kept in. The file is separate from {@code bte_world_data.json}, because
 * the mod refuses that file when it has a field the mod does not know. It is written at every change: a portal the file
 * has and the world lost is noticed, a portal the file lacks may not be.
 */
final class PortalStore {
    private static final String FILE = "otg_paper_portals.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private record StoredPortal(String level, int x, int y, int z, String axis, int width, int height,
                                @Nullable String dimension, List<String> frame) {}

    private record StoredPortals(int version, List<StoredPortal> portals) {}

    private final Path file;
    private final Set<Portal> portals = new LinkedHashSet<>();
    private final Map<ResourceKey<Level>, Long2ObjectOpenHashMap<Portal>> byPosition = new HashMap<>();

    PortalStore(Path worldFolder) {
        this.file = worldFolder.resolve(FILE);
        load();
    }

    List<Portal> all() {
        return List.copyOf(this.portals);
    }

    boolean contains(Portal portal) {
        return this.portals.contains(portal);
    }

    /** The portal that has a portal block at {@code pos} on record. */
    @Nullable Portal at(ResourceKey<Level> level, BlockPos pos) {
        Long2ObjectOpenHashMap<Portal> positions = this.byPosition.get(level);
        return positions == null ? null : positions.get(pos.asLong());
    }

    void add(Portal portal) {
        for (BlockPos pos : portal.fillPositions()) {
            Portal previous = at(portal.level(), pos);
            if (previous != null) {
                forget(previous);
            }
        }
        index(portal);
        save();
    }

    void remove(Portal portal) {
        if (this.portals.contains(portal)) {
            forget(portal);
            save();
        }
    }

    private void index(Portal portal) {
        this.portals.add(portal);
        Long2ObjectOpenHashMap<Portal> positions = this.byPosition.computeIfAbsent(portal.level(), k -> new Long2ObjectOpenHashMap<>());
        for (BlockPos pos : portal.fillPositions()) {
            positions.put(pos.asLong(), portal);
        }
    }

    private void forget(Portal portal) {
        this.portals.remove(portal);
        Long2ObjectOpenHashMap<Portal> positions = this.byPosition.get(portal.level());
        for (BlockPos pos : portal.fillPositions()) {
            positions.remove(pos.asLong(), portal);
        }
    }

    private void load() {
        if (!Files.exists(this.file)) return;
        try {
            StoredPortals stored = GSON.fromJson(Files.readString(this.file), StoredPortals.class);
            if (stored == null || stored.portals() == null) {
                throw new JsonParseException("no list of portals");
            }
            int unreadable = 0;
            for (StoredPortal portal : stored.portals()) {
                try {
                    index(read(portal));
                } catch (RuntimeException e) {
                    unreadable++;
                    BTELog.error("Could not read an OTG portal in {}: {}, {}", this.file, portal, e);
                }
            }
            BTELog.info("Loaded {} OTG portals", this.portals.size());
            if (unreadable > 0) {
                Files.copy(this.file, freeBackup());
                save();
            }
        } catch (IOException | JsonParseException e) {
            BTELog.error("Could not read {}, OTG keeps it as a backup: {}", this.file, e);
            try {
                Files.move(this.file, freeBackup());
            } catch (IOException moveError) {
                BTELog.error("Could not rename {}: {}", this.file, moveError);
            }
        }
    }

    private Path freeBackup() {
        Path backup = this.file.resolveSibling(FILE + ".backup");
        for (int i = 2; Files.exists(backup); i++) {
            backup = this.file.resolveSibling(FILE + ".backup" + i);
        }
        BTELog.error("Keeping a copy of the unreadable file as {}", backup);
        return backup;
    }

    private static Portal read(StoredPortal stored) {
        Set<Block> frame = stored.frame().stream()
                .map(id -> BuiltInRegistries.BLOCK.getOptional(Identifier.parse(id)).orElseThrow()).collect(Collectors.toSet());
        return new Portal(level(stored.level()), new BlockPos(stored.x(), stored.y(), stored.z()),
                Direction.Axis.valueOf(stored.axis()), stored.width(), stored.height(),
                stored.dimension() == null ? null : level(stored.dimension()), frame);
    }

    private static ResourceKey<Level> level(String id) {
        return ResourceKey.create(Registries.DIMENSION, Identifier.parse(id));
    }

    private void save() {
        List<StoredPortal> stored = new ArrayList<>();
        for (Portal portal : this.portals) {
            stored.add(new StoredPortal(portal.level().identifier().toString(),
                    portal.corner().getX(), portal.corner().getY(), portal.corner().getZ(),
                    portal.axis().name(), portal.width(), portal.height(),
                    portal.dimension() == null ? null : portal.dimension().identifier().toString(),
                    portal.frame().stream().map(block -> BuiltInRegistries.BLOCK.getKey(block).toString()).sorted().toList()));
        }
        Path temporary = this.file.resolveSibling(FILE + ".tmp");
        try {
            Files.writeString(temporary, GSON.toJson(new StoredPortals(1, stored)));
            Files.move(temporary, this.file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            BTELog.error("Could not save the OTG portals to {}: {}", this.file, e);
        }
    }
}
