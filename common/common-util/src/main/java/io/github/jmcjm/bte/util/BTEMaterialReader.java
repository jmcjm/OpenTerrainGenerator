package io.github.jmcjm.bte.util;

import io.github.jmcjm.bte.config.fallbacks.BlockFallbacks;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.util.materials.LocalMaterialBase;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.LocalMaterialTag;
import io.github.jmcjm.bte.util.materials.MaterialProperty;

public final class BTEMaterialReader {
    private static IMaterialReader materialReader = new DummyMaterialReader();
    public static void set(IMaterialReader materialReader)
    {
        BTEMaterialReader.materialReader = new FallbackMaterialReader(materialReader);
    }

    /**
     * Gets the material reader - assumes there is only one MaterialReader shared by every preset
     * It applies the Fallbacks.ini of the preset entered with {@link BlockFallbacks#enter()}.
     * @return The material reader
     */
    public static IMaterialReader get()
    {
        return BTEMaterialReader.materialReader;
    }

    private record FallbackMaterialReader(IMaterialReader reader) implements IMaterialReader {

        @Override
        public LocalMaterialData readMaterial(String material) throws InvalidConfigException {
            LocalMaterialData replacement = BlockFallbacks.current().replace(material, this.reader);
            return replacement != null ? replacement : this.reader.readMaterial(material);
        }

        @Override
        public LocalMaterialData readDerivedMaterial(String material) {
            LocalMaterialData replacement = BlockFallbacks.current().replace(material, this.reader);
            return replacement != null ? replacement : this.reader.readDerivedMaterial(material);
        }

        @Override
        public LocalMaterialTag readTag(String tag) throws InvalidConfigException {
            return this.reader.readTag(tag);
        }
    }

    private static class DummyMaterialReader implements IMaterialReader {

        @Override
        public LocalMaterialData readMaterial(String material) throws InvalidConfigException {
            return new DummyMaterialData(material);
        }

        @Override
        public LocalMaterialTag readTag(String tag) throws InvalidConfigException {
            return new DummyMaterialTag(tag);
        }

        @Override
        public LocalMaterialBase read(String input) throws InvalidConfigException {
            if (input.startsWith("bte")) {
                return readTag(input);
            }
            return readMaterial(input);
        }
    }

    private static class DummyMaterialData extends LocalMaterialData {

        private final String name;

        public DummyMaterialData(String name) {
            super(name);
            this.name = name;
        }

        @Override
        public <T extends Comparable<T>> LocalMaterialData withProperty(MaterialProperty<T> state, T value) {
            return null;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public String getRegistryName() {
            return "minecraft:"+ name;
        }

        @Override
        public boolean canSnowFallOn() {
            return false;
        }

        @Override
        public boolean canFall() {
            return false;
        }

        @Override
        public boolean isMaterial(LocalMaterialData material) {
            return false;
        }

        @Override
        public boolean isBlockTag(LocalMaterialTag tag) {
            return false;
        }

        @Override
        public boolean isLiquid() {
            return false;
        }

        @Override
        public boolean isSolid() {
            return false;
        }

        @Override
        public boolean isEmptyOrAir() {
            return false;
        }

        @Override
        public boolean isNonCaveAir() {
            return false;
        }

        @Override
        public boolean isAir() {
            return false;
        }

        @Override
        public boolean isEmpty() {
            return false;
        }

        @Override
        public LocalMaterialData rotate(int rotateTimes) {
            return this;
        }

        @Override
        public boolean equals(Object other) {
            return false;
        }

        @Override
        public int hashCode() {
            return 0;
        }

        @Override
        public LocalMaterialData legalOrPersistentLeaves(boolean leaveIllegalLeaves) {
            return this;
        }
    }
    private static class DummyMaterialTag extends LocalMaterialTag {

        public DummyMaterialTag(String name) {
            super(name);
        }

        @Override
        public String toString() {
            return name;
        }
    }
}
