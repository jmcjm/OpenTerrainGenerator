package io.github.jmcjm.bte.client.editor.data;

import java.util.ArrayList;
import java.util.List;

/**
 * A resource line of a biome file as the editor holds it. A line the user takes out stays in the list as deleted: the
 * save removes only lines it finds as a deleted entry, and leaves lines it does not know alone.
 */
public class ResourceEntry {

    private String line;
    private final String originalLine;
    private boolean deleted;

    private ResourceEntry(String line, String originalLine) {
        this.line = line.trim();
        this.originalLine = originalLine;
    }

    /** A line that stands in the file. */
    public ResourceEntry(String line) {
        this(line, line.trim());
    }

    /** A line that the file does not have yet. */
    public static ResourceEntry added(String line) {
        return new ResourceEntry(line, null);
    }

    public ResourceEntry copy() {
        ResourceEntry copy = new ResourceEntry(line, originalLine);
        copy.deleted = deleted;
        return copy;
    }

    /** A list in which the entry is deleted; the given list stays as it is. */
    public static List<ResourceEntry> without(List<ResourceEntry> entries, ResourceEntry entry) {
        List<ResourceEntry> result = new ArrayList<>(entries);
        ResourceEntry deleted = entry.copy();
        deleted.deleted = true;
        result.set(entries.indexOf(entry), deleted);
        return result;
    }

    /** The same line of the file with another text. */
    public ResourceEntry withLine(String newLine) {
        return new ResourceEntry(newLine, originalLine);
    }

    public String getLine() { return line; }
    /** The line as it was loaded, or null for a new one. It tells the save which line of the file this is. */
    public String getOriginalLine() { return originalLine; }
    public boolean isDeleted() { return deleted; }

    public void setLine(String line) {
        this.line = line.trim();
    }

    public void setDeleted(boolean deleted) {
        this.deleted = deleted;
    }

    public String getFunctionName() {
        int parenIdx = line.indexOf('(');
        return parenIdx > 0 ? line.substring(0, parenIdx) : line;
    }
}
