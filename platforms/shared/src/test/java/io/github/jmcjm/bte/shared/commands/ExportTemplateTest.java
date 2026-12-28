package io.github.jmcjm.bte.shared.commands;

import io.github.jmcjm.bte.config.fallbacks.BlockFallbacks;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.customobject.CustomObjectManager;
import io.github.jmcjm.bte.customobject.bo4.BO4;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.customobject.creator.ObjectType;
import io.github.jmcjm.bte.shared.materials.SharedMaterialReader;
import io.github.jmcjm.bte.shared.materials.SharedMaterials;
import io.github.jmcjm.bte.test.preset.TestDimensionPresetLoader;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExportTemplateTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        TestDimensionPresetLoader.initHeadless(Path.of(System.getProperty("bte.resourcesDir")));
        BTEMaterialReader.set(new SharedMaterialReader());
        SharedMaterials.init();
    }

    // All presets share a global object, so it follows no rules.
    @ParameterizedTest
    @CsvSource({"false, 1", "true, 0"})
    void templateFollowsTheRulesOfThePreset(boolean isGlobal, int blocks, @TempDir Path root) throws Exception {
        Path presets = root.resolve(Constants.DIMENSION_PRESETS_FOLDER);
        Path objects = Files.createDirectories(presets.resolve("Preset").resolve(Constants.OBJECTS_FOLDER));
        Files.writeString(presets.resolve("Preset").resolve(Constants.FALLBACKS_FILE), "BlockFallback(gone:moss,minecraft:stone)\n");
        Files.writeString(objects.resolve("Base.BO4Template"), "SettingsMode: WriteDisable\nReplaceWithSurfaceBlock: gone:moss\nBlock(0,0,0,gone:moss)\n");
        CustomObjectResourcesManager resources = new CustomObjectResourcesManager();
        CustomObjectManager manager = new CustomObjectManager(true, root, presets, resources);

        BO4 template = (BO4) ExportCommand.loadNamedTemplate(ObjectType.BO4, "Base", "Preset", isGlobal, root, manager,
                BTEMaterialReader.get(), resources, mod -> false);

        assertEquals(isGlobal, template.getConfig().blockFallbacks == BlockFallbacks.NONE);
        assertEquals(blocks, template.getConfig().getBlockFunctions("Preset", root, manager, BTEMaterialReader.get(), resources, mod -> false).length);
    }
}
