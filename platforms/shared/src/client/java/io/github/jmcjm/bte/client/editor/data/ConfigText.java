package io.github.jmcjm.bte.client.editor.data;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A config file as it is on disk. An edit changes its own line; every other byte stays. */
final class ConfigText {

    private static final Pattern LINE = Pattern.compile("([^\\r\\n]*)(\\r\\n|\\r|\\n|$)");

    /** Text and line end, one char per byte (ISO 8859-1), so that bytes which are not UTF-8 survive too. */
    private record Line(String text, String end) {}

    private final List<Line> lines = new ArrayList<>();
    private String lineEnd = System.lineSeparator();

    private ConfigText(byte[] content) {
        Matcher matcher = LINE.matcher(new String(content, StandardCharsets.ISO_8859_1));
        while (matcher.find() && !matcher.group().isEmpty()) {
            lines.add(new Line(matcher.group(1), matcher.group(2)));
        }
        if (!lines.isEmpty() && !lines.getFirst().end().isEmpty()) lineEnd = lines.getFirst().end();
    }

    static ConfigText read(Path file) throws IOException {
        // Not made anew from a few changed keys: without the rest, and without ConfigVersion, it would read as a different config.
        if (!Files.exists(file)) throw new NoSuchFileException(file.toString(), null, "the file was moved or deleted");
        return new ConfigText(Files.readAllBytes(file));
    }

    void write(Path file) throws IOException {
        StringBuilder text = new StringBuilder();
        for (Line line : lines) text.append(line.text()).append(line.end());
        ConfigWriter.writeReplacing(file, text.toString().getBytes(StandardCharsets.ISO_8859_1));
    }

    int size() { return lines.size(); }

    /** The line without the white space around it. */
    String trimmed(int index) {
        return new String(lines.get(index).text().trim().getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);
    }

    /**
     * All settings by their name as written; a name that is there twice has the last value, as in the game. A setting with
     * its old name is under the new one, and wins over a line that has the new one already.
     */
    Map<String, String> settings() {
        Map<String, String> settings = new LinkedHashMap<>();
        for (int i = 0; i < lines.size(); i++) {
            String line = trimmed(i);
            if (isSetting(line)) {
                settings.put(nameOf(line), line.substring(line.indexOf(':') + 1).trim());
            }
        }
        DimensionPresetOperations.LEGACY_KEY_ALIASES.forEach((old, name) -> {
            String value = settings.remove(old);
            if (value != null) settings.put(name, value);
        });
        return settings;
    }

    /** The rule of FileSettingsReader: a line where "(" comes first is a function, such as BiomeGroup(...). */
    private static boolean isSetting(String line) {
        int colon = line.indexOf(':');
        int bracket = line.indexOf('(');
        return colon >= 0 && !line.startsWith("#") && !line.startsWith("<") && (bracket < 0 || colon < bracket);
    }

    private static String nameOf(String setting) {
        return setting.substring(0, setting.indexOf(':')).trim();
    }

    /** Changes the values, and puts settings that the file does not have at its end. */
    void set(Map<String, String> changes) {
        Map<String, String> missing = new LinkedHashMap<>(changes);
        for (int i = 0; i < lines.size(); i++) {
            String line = trimmed(i);
            String name = isSetting(line) ? DimensionPresetOperations.LEGACY_KEY_ALIASES.get(nameOf(line)) : null;
            if (name != null && changes.containsKey(name)) replace(i, name + ": " + changes.get(name));
        }
        for (var change : changes.entrySet()) {
            for (int i = lines.size() - 1; i >= 0; i--) {
                String line = trimmed(i);
                if (!isSetting(line) || !nameOf(line).equalsIgnoreCase(change.getKey())) continue;
                replace(i, line.substring(0, line.indexOf(':')) + ": " + change.getValue());
                missing.remove(change.getKey());
                break;
            }
        }
        if (missing.isEmpty()) return;
        insert(lines.size(), "");
        insert(lines.size(), "# Added by OTG Editor");
        missing.forEach((name, value) -> insert(lines.size(), name + ": " + value));
    }

    void replace(int index, String text) {
        Line line = lines.get(index);
        String old = line.text().trim();
        int start = line.text().indexOf(old);
        lines.set(index, new Line(line.text().substring(0, start) + encoded(text) + line.text().substring(start + old.length()), line.end()));
    }

    void insert(int index, String text) {
        if (index == lines.size() && index > 0 && lines.getLast().end().isEmpty()) {
            lines.set(index - 1, new Line(lines.getLast().text(), lineEnd));
        }
        lines.add(index, new Line(encoded(text), lineEnd));
    }

    void remove(int index) {
        lines.remove(index);
    }

    private static String encoded(String text) {
        return new String(text.getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1);
    }
}
