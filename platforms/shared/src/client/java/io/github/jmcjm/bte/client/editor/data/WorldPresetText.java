package io.github.jmcjm.bte.client.editor.data;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import io.github.jmcjm.bte.loader.WorldPresetConfigLoader;
import org.jspecify.annotations.Nullable;
import org.yaml.snakeyaml.DumperOptions.FlowStyle;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.error.Mark;
import org.yaml.snakeyaml.error.YAMLException;
import org.yaml.snakeyaml.nodes.MappingNode;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.NodeTuple;
import org.yaml.snakeyaml.nodes.ScalarNode;
import org.yaml.snakeyaml.nodes.SequenceNode;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Edits the text of a WorldPreset. Only the lines of changed values change; comments, unknown keys and everything else stay.
 * Values are compared as trees without what BTE reads as "not set": null, an empty block, the seed 0.
 */
final class WorldPresetText {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final ObjectMapper YAML = new ObjectMapper(new YAMLFactory()).configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    /** Getters that Jackson takes for fields. */
    private static final List<String> NOT_IN_THE_FILE = List.of("modpackConfig", "nonBTE");

    private record Edit(int start, int end, String text) {}

    private final String text;
    private final String lineEnd;
    private final List<Integer> origins;
    private final List<Edit> edits = new ArrayList<>();

    private WorldPresetText(String text, List<Integer> origins) {
        this.text = text;
        this.origins = origins;
        this.lineEnd = text.contains("\r\n") ? "\r\n" : "\n";
    }

    /** A new file with this preset. */
    static String write(WorldPresetConfig config) {
        return new WorldPresetText("", List.of()).block(tree(config), 0).stripLeading() + "\n";
    }

    /**
     * The text with the edits that lead from one preset to the other.
     *
     * @param origins for each dimension of {@code after} its place in {@code before}, or -1 for a new one
     */
    static String edit(String text, WorldPresetConfig before, WorldPresetConfig after, List<Integer> origins) throws IOException {
        WorldPresetConfig onDisk = WorldPresetConfigLoader.fromYamlString(text);
        if (onDisk == null) throw new IOException("the file is not a WorldPreset any more");
        ObjectNode from = tree(onDisk);
        ObjectNode old = tree(before), now = tree(after);
        if (!old.path("Dimensions").equals(now.path("Dimensions")) && !old.path("Dimensions").equals(from.path("Dimensions"))) {
            throw new IOException("its dimensions were changed outside of the editor. Open the world preset again");
        }
        ObjectNode to = merge(from, old, now);
        try {
            for (boolean wholeBlocks : new boolean[] { false, true }) {
                WorldPresetText editor = new WorldPresetText(text, origins);
                editor.editFile(from, to, wholeBlocks);
                String edited = editor.apply();
                WorldPresetConfig result = WorldPresetConfigLoader.fromYamlString(edited);
                if (result != null && tree(result).equals(to)) return edited;
            }
        } catch (YAMLException e) {
            throw new IOException(e.getMessage(), e);
        }
        String twice = keyThatIsThereTwice(text);
        throw new IOException(twice == null ? "the changes do not fit into the file" : "\"" + twice + "\" is in the file twice. Take one of them out");
    }

    private static @Nullable String keyThatIsThereTwice(String text) {
        Deque<Node> nodes = new ArrayDeque<>();
        new Yaml(new LoaderOptions()).composeAll(new StringReader(text)).forEach(nodes::add);
        while (!nodes.isEmpty()) {
            Node node = nodes.pop();
            if (node instanceof SequenceNode list) nodes.addAll(list.getValue());
            if (!(node instanceof MappingNode block)) continue;
            Set<String> names = new HashSet<>();
            for (NodeTuple entry : block.getValue()) {
                if (entry.getKeyNode() instanceof ScalarNode key && !names.add(key.getValue())) return key.getValue();
                nodes.add(entry.getValueNode());
            }
        }
        return null;
    }

    private static ObjectNode tree(WorldPresetConfig config) {
        ObjectNode tree = JSON.valueToTree(config);
        clean(tree);
        if (!tree.path("isModpackConfig").asBoolean()) tree.remove("isModpackConfig");
        return tree;
    }

    private static void clean(JsonNode node) {
        node.forEach(WorldPresetText::clean);
        if (!(node instanceof ObjectNode object)) return;
        object.remove(NOT_IN_THE_FILE);
        if (object.path("Seed").asLong() == 0) object.remove("Seed");
        object.properties().removeIf(field -> field.getValue().isNull() || field.getValue().isContainerNode() && field.getValue().isEmpty());
    }

    /** What is on disk, with the changes from one tree to the other. */
    private static ObjectNode merge(ObjectNode disk, ObjectNode before, ObjectNode after) {
        ObjectNode merged = disk.deepCopy();
        for (String name : names(before, after)) {
            JsonNode old = before.get(name), now = after.get(name);
            if (now == null) {
                if (old != null) merged.remove(name);
            } else if (!now.equals(old)) {
                merged.set(name, now instanceof ObjectNode block && old instanceof ObjectNode oldBlock && disk.get(name) instanceof ObjectNode diskBlock
                    ? merge(diskBlock, oldBlock, block) : now);
            }
        }
        return merged;
    }

    private static Set<String> names(ObjectNode first, ObjectNode second) {
        Set<String> names = new LinkedHashSet<>();
        first.fieldNames().forEachRemaining(names::add);
        second.fieldNames().forEachRemaining(names::add);
        return names;
    }

    // Edits

    private void editFile(ObjectNode from, ObjectNode to, boolean wholeBlocks) {
        Iterator<Node> documents = new Yaml(new LoaderOptions()).composeAll(new StringReader(text)).iterator();
        if (!documents.hasNext() || !(documents.next() instanceof MappingNode root)) throw new YAMLException("no settings in the file");
        editBlock(root, from, to, wholeBlocks);
    }

    private void editBlock(MappingNode block, ObjectNode from, ObjectNode to, boolean wholeBlocks) {
        List<String> added = new ArrayList<>();
        for (String name : names(from, to)) {
            JsonNode old = from.get(name), now = to.get(name);
            if (now != null && now.equals(old)) continue;
            NodeTuple entry = entry(block, name);
            if (entry == null) {
                if (now != null) added.add(name);
            } else if (!wholeBlocks && entry.getValueNode() instanceof SequenceNode list && list.getFlowStyle() == FlowStyle.BLOCK) {
                editDimensions(entry, list, old instanceof ArrayNode array ? array : JsonNodeFactory.instance.arrayNode(),
                    now instanceof ArrayNode array ? array : JsonNodeFactory.instance.arrayNode());
            } else if (now == null) {
                remove(block, entry);
            } else if (!wholeBlocks && entry.getValueNode() instanceof MappingNode inner && now instanceof ObjectNode object) {
                editBlock(inner, old instanceof ObjectNode oldObject ? oldObject : JsonNodeFactory.instance.objectNode(), object, false);
            } else {
                replace(block, entry, now);
            }
        }
        // After the edits inside of the last entry, which end at the same place.
        for (String name : added) add(block, name, to.get(name));
    }

    /** BTE uses the last one when a key is there twice. */
    private static @Nullable NodeTuple entry(MappingNode block, String name) {
        return block.getValue().stream().filter(entry -> entry.getKeyNode() instanceof ScalarNode key && key.getValue().equals(name))
            .reduce((first, second) -> second).orElse(null);
    }

    private static boolean isFlow(MappingNode block) { return block.getFlowStyle() == FlowStyle.FLOW; }

    private void replace(MappingNode block, NodeTuple entry, JsonNode value) {
        int start = start(entry.getValueNode());
        // A block begins on a line of its own.
        while (value.isContainerNode() ? Character.isWhitespace(text.charAt(start - 1)) : text.charAt(start - 1) == ' ') start--;
        edit(start, end(entry.getValueNode()), isFlow(block) ? " " + value : value(value, column(entry.getKeyNode())));
    }

    private void add(MappingNode block, String name, JsonNode value) {
        if (isFlow(block)) {
            int close = offset(block.getEndMark()) - 1;
            edit(close, close, (block.getValue().isEmpty() ? "" : ", ") + name + ": " + value);
        } else {
            int column = column(block.getValue().getFirst().getKeyNode());
            insertLines(nextLine(end(block)), " ".repeat(column) + name + ":" + value(value, column));
        }
    }

    private void remove(MappingNode block, NodeTuple entry) {
        List<NodeTuple> entries = block.getValue();
        int index = entries.indexOf(entry);
        int start = start(entry.getKeyNode()), end = end(entry.getValueNode());
        if (isFlow(block)) {
            if (index > 0) edit(end(entries.get(index - 1).getValueNode()), end, "");
            else edit(start, entries.size() > 1 ? start(entries.get(1).getKeyNode()) : end, "");
            return;
        }
        int line = lineStart(start);
        int next = nextLine(end);
        if (text.substring(line, start).isBlank()) {
            edit(line, next, "");
        } else if (index + 1 < entries.size() && text.substring(next, start(entries.get(index + 1).getKeyNode())).isBlank()) {
            // Behind the dash of a list; the next entry takes its place.
            edit(start, start(entries.get(index + 1).getKeyNode()), "");
        } else {
            edit(start, lineStop(end), "");
        }
    }

    private void editDimensions(NodeTuple entry, SequenceNode list, ArrayNode from, ArrayNode to) {
        List<Node> items = readableItems(list, from);
        int firstLine = dashLine(list.getValue().getFirst());
        String dash = " ".repeat(text.indexOf('-', firstLine) - firstLine);
        int next = 0;
        int place = firstLine;
        for (int i = 0; i < to.size(); i++) {
            int partner = origins.get(i);
            if (partner < 0) {
                // Behind the comments of a removed one, which stay.
                int kept = origins.stream().skip(i).filter(origin -> origin >= 0).findFirst().orElse(items.size());
                for (; next < kept; next++) {
                    removeItem(items.get(next));
                    place = nextLine(end(items.get(next)));
                }
                insertLines(place, dash + "- " + block(to.get(i), dash.length() + 2).stripLeading());
                continue;
            }
            for (; next < partner; next++) removeItem(items.get(next));
            if (!from.get(partner).equals(to.get(i))) editBlock((MappingNode) items.get(partner), (ObjectNode) from.get(partner), (ObjectNode) to.get(i), false);
            next = partner + 1;
            place = nextLine(end(items.get(partner)));
        }
        for (; next < items.size(); next++) removeItem(items.get(next));
        if (to.isEmpty() && items.size() == list.getValue().size()) {
            // An empty value would be null, and not an empty list.
            int colon = text.indexOf(':', offset(entry.getKeyNode().getEndMark())) + 1;
            edit(colon, colon, " []");
        }
    }

    /** The items that BTE uses. It skips those with a mistake; they stay in the file. */
    private List<Node> readableItems(SequenceNode list, ArrayNode used) {
        JsonNode all;
        try {
            all = JSON.valueToTree(YAML.readValue(text, WorldPresetConfig.class).Dimensions);
        } catch (IOException e) {
            throw new YAMLException(e);
        }
        clean(all);
        List<Node> items = new ArrayList<>();
        for (int i = 0; i < all.size() && items.size() < used.size(); i++) {
            if (all.get(i).equals(used.get(items.size()))) items.add(list.getValue().get(i));
        }
        if (items.size() < used.size()) throw new YAMLException("the dimensions in the file cannot be told apart");
        return items;
    }

    private void removeItem(Node item) {
        edit(dashLine(item), nextLine(end(item)), "");
    }

    private int dashLine(Node item) {
        int line = lineStart(start(item));
        while (!text.substring(line).stripLeading().startsWith("-")) line = lineStart(line - 1);
        return line;
    }

    // Text of values

    private String value(JsonNode value, int column) {
        return value instanceof ObjectNode && !value.isEmpty() ? lineEnd + block(value, column + 2)
            : value instanceof ArrayNode && !value.isEmpty() ? lineEnd + list(value, column) : " " + value;
    }

    /** A string in JSON is one in YAML too. */
    private String block(JsonNode block, int column) {
        List<String> lines = new ArrayList<>();
        block.properties().forEach(field -> lines.add(" ".repeat(column) + field.getKey() + ":" + value(field.getValue(), column)));
        return String.join(lineEnd, lines);
    }

    private String list(JsonNode items, int column) {
        List<String> lines = new ArrayList<>();
        items.forEach(item -> lines.add(" ".repeat(column) + "- " + block(item, column + 2).stripLeading()));
        return String.join(lineEnd, lines);
    }

    // Places in the text

    /** Marks count code points. */
    private int offset(Mark mark) { return text.offsetByCodePoints(0, mark.getIndex()); }
    private int start(Node node) { return offset(node.getStartMark()); }
    private static int column(Node node) { return node.getStartMark().getColumn(); }

    /** The mark at the end of a block is where the next one begins, behind comments that do not belong to it. */
    private int end(Node node) {
        if (node instanceof MappingNode block && !isFlow(block)) return end(block.getValue().getLast().getValueNode());
        if (node instanceof SequenceNode list && list.getFlowStyle() != FlowStyle.FLOW) return end(list.getValue().getLast());
        int end = offset(node.getEndMark());
        while (end > start(node) && Character.isWhitespace(text.charAt(end - 1))) end--;
        return end;
    }

    private int lineStart(int offset) { return Math.max(text.lastIndexOf('\n', offset - 1), text.lastIndexOf('\r', offset - 1)) + 1; }

    private int lineStop(int offset) {
        while (offset < text.length() && text.charAt(offset) != '\n' && text.charAt(offset) != '\r') offset++;
        return offset;
    }

    private int nextLine(int offset) {
        int stop = lineStop(offset);
        return text.startsWith("\r\n", stop) ? stop + 2 : Math.min(stop + 1, text.length());
    }

    private void insertLines(int lineStart, String lines) {
        boolean isAfterBreak = lineStart == 0 || text.charAt(lineStart - 1) == '\n' || text.charAt(lineStart - 1) == '\r';
        edit(lineStart, lineStart, isAfterBreak ? lines + lineEnd : lineEnd + lines);
    }

    private void edit(int start, int end, String replacement) { edits.add(new Edit(start, end, replacement)); }

    private String apply() {
        StringBuilder result = new StringBuilder();
        int position = 0;
        edits.sort(Comparator.comparingInt(Edit::start));
        for (Edit edit : edits) {
            if (edit.start() > position) result.append(text, position, edit.start());
            result.append(edit.text());
            position = Math.max(position, edit.end());
        }
        return result.append(text, position, text.length()).toString();
    }
}
