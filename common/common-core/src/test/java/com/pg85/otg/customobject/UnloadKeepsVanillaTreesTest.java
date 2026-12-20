package com.pg85.otg.customobject;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.pg85.otg.constants.Constants;
import com.pg85.otg.customobject.config.CustomObjectResourcesManager;

class UnloadKeepsVanillaTreesTest {

    @Test
    void vanillaTreesResolveAfterUnloadingCustomObjects(@TempDir Path otgRoot) throws Exception {
        Path presets = Files.createDirectories(otgRoot.resolve(Constants.DIMENSION_PRESETS_FOLDER));
        Files.createDirectories(presets.resolve("Preset"));
        CustomObjectManager manager = new CustomObjectManager(true, otgRoot, presets, new CustomObjectResourcesManager());
        CustomObjectCollection objects = manager.getGlobalObjects();

        assertInstanceOf(TreeObject.class, objects.getObjectByName("Acacia", "Preset", otgRoot, manager, null, null, null));

        // /otg exportbo4data unloads after every exported structure.
        objects.unloadCustomObjectFiles();

        assertInstanceOf(TreeObject.class, objects.getObjectByName("Acacia", "Preset", otgRoot, manager, null, null, null));
        assertInstanceOf(TreeObject.class, objects.getObjectByName("BigTree", null, otgRoot, manager, null, null, null));
    }
}
