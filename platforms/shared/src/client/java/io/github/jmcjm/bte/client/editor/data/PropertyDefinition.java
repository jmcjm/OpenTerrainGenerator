package io.github.jmcjm.bte.client.editor.data;

import java.util.List;
import java.util.Objects;
import java.util.function.UnaryOperator;

public record PropertyDefinition(
    String name,
    PropertyType type,
    PropertyCategory category,
    String defaultValue,
    String min,
    String max,
    List<String> enumValues,
    String comment,
    UnaryOperator<String> asRead
) {

    public PropertyDefinition(String name, PropertyType type, PropertyCategory category, String defaultValue, String min, String max,
                              List<String> enumValues, String comment) {
        this(name, type, category, defaultValue, min, max, enumValues, comment, text -> text);
    }

    /** Whether BTE reads both as the same value, for example 1 and 1.0, or a number above the largest one and that one. */
    public boolean isSame(String first, String second) {
        return Objects.equals(first, second) || first != null && second != null && asRead.apply(first.trim()).equals(asRead.apply(second.trim()));
    }
}
