package com.pg85.otg.test.materials;

import com.pg85.otg.util.materials.LocalMaterialTag;

/** LocalMaterialTag that only stores the name; tags are never resolved headless. */
public class TestMaterialTag extends LocalMaterialTag {

    public TestMaterialTag(String name) {
        super(name);
    }

    @Override
    public String toString() {
        return name;
    }
}
