package io.github.jmcjm.bte.test.materials;

import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.LocalMaterialTag;
import io.github.jmcjm.bte.util.materials.MaterialProperty;

import java.util.Objects;

public class TestMaterialData extends LocalMaterialData {

    private final String registryName;
    private final boolean solid;
    private final boolean liquid;
    private final boolean air;

    private TestMaterialData(String registryName, boolean solid, boolean liquid, boolean air) {
        super(registryName);
        this.registryName = registryName;
        this.solid = solid;
        this.liquid = liquid;
        this.air = air;
    }

    public static TestMaterialData solid(String name) {
        return new TestMaterialData(name, true, false, false);
    }

    public static TestMaterialData liquid(String name) {
        return new TestMaterialData(name, false, true, false);
    }

    public static TestMaterialData air(String name) {
        return new TestMaterialData(name, false, false, true);
    }

    public static TestMaterialData nonSolid(String name) {
        return new TestMaterialData(name, false, false, false);
    }

    @Override
    public <T extends Comparable<T>> LocalMaterialData withProperty(MaterialProperty<T> state, T value) {
        return this;
    }

    @Override
    public String getName() {
        return registryName;
    }

    @Override
    public String getRegistryName() {
        return registryName;
    }

    @Override
    public boolean canSnowFallOn() {
        return solid;
    }

    @Override
    public boolean canFall() {
        // Falling blocks are not simulated headless.
        return false;
    }

    @Override
    public boolean isMaterial(LocalMaterialData material) {
        if (material == null) {
            return false;
        }
        return this.registryName.equals(material.getRegistryName());
    }

    @Override
    public boolean isBlockTag(LocalMaterialTag tag) {
        return false;
    }

    @Override
    public boolean isLiquid() {
        return liquid;
    }

    @Override
    public boolean isSolid() {
        return solid;
    }

    @Override
    public boolean isEmptyOrAir() {
        return air || isEmpty();
    }

    @Override
    public boolean isNonCaveAir() {
        return air && !"minecraft:cave_air".equals(registryName);
    }

    @Override
    public boolean isAir() {
        return air;
    }

    @Override
    public boolean isEmpty() {
        return isBlank;
    }

    @Override
    public LocalMaterialData rotate(int rotateTimes) {
        return this;
    }

    @Override
    public LocalMaterialData legalOrPersistentLeaves(boolean leaveIllegalLeaves) {
        return this;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (other == null || getClass() != other.getClass()) {
            return false;
        }
        TestMaterialData that = (TestMaterialData) other;
        return solid == that.solid &&
               liquid == that.liquid &&
               air == that.air &&
               Objects.equals(registryName, that.registryName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(registryName, solid, liquid, air);
    }

    @Override
    public String toString() {
        return registryName;
    }
}
