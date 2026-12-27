package io.github.jmcjm.bte.customobject;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;

class UnloadKeepsVanillaTreesTest {

    @Test
    void vanillaTreesResolveAfterUnloadingCustomObjects(@TempDir Path bteRoot) throws Exception {
        Path presets = Files.createDirectories(bteRoot.resolve(Constants.DIMENSION_PRESETS_FOLDER));
        Files.createDirectories(presets.resolve("Preset"));
        CustomObjectManager manager = new CustomObjectManager(true, bteRoot, presets, new CustomObjectResourcesManager());
        CustomObjectCollection objects = manager.getGlobalObjects();

        assertInstanceOf(TreeObject.class, objects.getObjectByName("Acacia", "Preset", bteRoot, manager, null, null, null));

        // /bte exportbo4data unloads after every exported structure.
        objects.unloadCustomObjectFiles();

        assertInstanceOf(TreeObject.class, objects.getObjectByName("Acacia", "Preset", bteRoot, manager, null, null, null));
        assertInstanceOf(TreeObject.class, objects.getObjectByName("BigTree", null, bteRoot, manager, null, null, null));
    }
}
