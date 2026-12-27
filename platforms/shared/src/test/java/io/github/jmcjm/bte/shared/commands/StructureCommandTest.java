package io.github.jmcjm.bte.shared.commands;

import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.customobject.CustomObjectManager;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.customobject.structures.bo4.BO4CustomStructure;
import io.github.jmcjm.bte.customobject.structures.bo4.BO4CustomStructureCoordinate;
import io.github.jmcjm.bte.shared.materials.SharedMaterialReader;
import io.github.jmcjm.bte.shared.materials.SharedMaterials;
import io.github.jmcjm.bte.test.preset.TestDimensionPresetLoader;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.bo3.Rotation;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StructureCommandTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        TestDimensionPresetLoader.initHeadless(Path.of(System.getProperty("otg.resourcesDir")));
        BTEMaterialReader.set(new SharedMaterialReader());
        SharedMaterials.init();
    }

    // After a restart, a BO4 world holds its trees as BO4 structures too.
    @ParameterizedTest
    @ValueSource(strings = {"BO3", "BO4"})
    void describesTheObjectOfASavedStructure(String type, @TempDir Path root) throws Exception {
        Path presets = root.resolve(Constants.DIMENSION_PRESETS_FOLDER);
        Path objects = Files.createDirectories(presets.resolve("Preset").resolve(Constants.OBJECTS_FOLDER));
        Files.writeString(objects.resolve("Oak." + type), "SettingsMode: WriteDisable\nAuthor: Somebody\nDescription: An oak\nBlock(0,0,0,STONE)\n");
        CustomObjectResourcesManager resources = new CustomObjectResourcesManager();
        CustomObjectManager manager = new CustomObjectManager(true, root, presets, resources);
        BO4CustomStructure saved = new BO4CustomStructure(1L,
                new BO4CustomStructureCoordinate("Preset", null, "Oak", Rotation.NORTH, 0, (short) 64, 0, 0, false, false, null),
                root, manager, BTEMaterialReader.get(), resources, mod -> false);

        String text = StructureCommand.describe(saved, saved.start.getObject(root, manager, BTEMaterialReader.get(), resources, mod -> false),
                ChunkCoordinate.fromChunkCoords(0, 0));

        assertEquals("-- " + type + " Info --\nName: Oak\nAuthor: Somebody\nDescription: An oak", text);
    }
}
