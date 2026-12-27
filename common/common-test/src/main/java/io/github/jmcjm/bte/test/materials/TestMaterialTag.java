package io.github.jmcjm.bte.test.materials;

import io.github.jmcjm.bte.util.materials.LocalMaterialTag;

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
