package io.github.jmcjm.bte.client.editor.data;

import java.util.Objects;

/** A setting and its value in the editor; it is dirty while that differs from the file. */
public class PropertyValue {
    private final PropertyDefinition definition;
    private String value;
    private String savedValue;

    public PropertyValue(PropertyDefinition definition, String value) {
        this.definition = definition;
        this.value = value;
        this.savedValue = value;
    }

    /** A copy with the same value, dirty when this one is. */
    public PropertyValue copy() {
        PropertyValue copy = new PropertyValue(definition, savedValue);
        copy.value = value;
        return copy;
    }

    public PropertyDefinition getDefinition() { return definition; }
    public String getValue() { return value; }
    public boolean isDirty() { return !Objects.equals(value, savedValue); }
    public void setValue(String value) { this.value = value; }
    public void clearDirty() { this.savedValue = value; }
}
