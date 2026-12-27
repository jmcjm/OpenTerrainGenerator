package io.github.jmcjm.bte.client.editor.widget;

import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** The object files of a preset in their folders. */
public final class ObjectTree extends TextList<ObjectTree.Node> {

    /** @param path relative to the Objects folder, with "/" */
    public record Node(String path, boolean isFolder) {
        String name() { return path.substring(path.lastIndexOf('/') + 1); }
        int depth() { return (int) path.chars().filter(c -> c == '/').count(); }
    }

    private static final class Folder {
        final TreeMap<String, Folder> folders = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        final List<String> files = new ArrayList<>();
    }

    private final Folder root = new Folder();
    private final Set<String> open = new HashSet<>();
    private String search = "";
    private Predicate<String> filter = path -> true;
    private Consumer<String> onFile = path -> {};

    public ObjectTree(List<String> paths) {
        for (String path : paths) {
            Folder folder = root;
            String[] parts = path.split("/");
            for (int i = 0; i < parts.length - 1; i++) folder = folder.folders.computeIfAbsent(parts[i], name -> new Folder());
            folder.files.add(path);
        }
        setOnClick(node -> {
            if (!node.isFolder()) return;
            if (!open.remove(node.path())) open.add(node.path());
            refresh();
        });
        setOnSelect(node -> {
            if (!node.isFolder()) onFile.accept(node.path());
        });
        refresh();
    }

    public void setOnFile(Consumer<String> onFile) { this.onFile = onFile; }

    /** Shows only matching files, with all their folders open while there is a search text. */
    public void setSearch(String text) {
        search = text.toLowerCase(Locale.ROOT);
        refresh();
        setScrollAmount(0);
    }

    public void setFilter(Predicate<String> filter) {
        this.filter = filter;
        refresh();
        setScrollAmount(0);
    }

    /** Opens the folders of a file and selects it, without telling the listener. */
    public void show(String path) {
        for (int slash = path.indexOf('/'); slash >= 0; slash = path.indexOf('/', slash + 1)) open.add(path.substring(0, slash));
        refresh();
        select(new Node(path, false));
        reveal(new Node(path, false));
    }

    private void refresh() {
        List<Entry<Node>> entries = new ArrayList<>();
        addFolder(entries, root, "");
        setEntries(entries);
    }

    /** @return whether it has a file to show */
    private boolean addFolder(List<Entry<Node>> entries, Folder folder, String path) {
        boolean hasFile = false;
        for (var child : folder.folders.entrySet()) {
            Node node = new Node(path + child.getKey(), true);
            boolean isOpen = !search.isEmpty() || open.contains(node.path());
            List<Entry<Node>> inside = new ArrayList<>();
            if (!addFolder(inside, child.getValue(), node.path() + "/")) continue;
            hasFile = true;
            entries.add(entry(node, (isOpen ? "\u25BC " : "\u25B6 ") + node.name()));
            if (isOpen) entries.addAll(inside);
        }
        for (String file : folder.files) {
            Node node = new Node(file, false);
            if (!filter.test(file) || !node.name().toLowerCase(Locale.ROOT).contains(search)) continue;
            hasFile = true;
            entries.add(entry(node, objectName(file)));
        }
        return hasFile;
    }

    private static Entry<Node> entry(Node node, String text) {
        return new Entry<>(node, List.of(Component.literal(text)), null, node.depth());
    }

    /** The name by which biomes call the object. */
    public static String objectName(String path) {
        String name = path.substring(path.lastIndexOf('/') + 1);
        int dot = name.lastIndexOf('.');
        return dot >= 0 ? name.substring(0, dot) : name;
    }
}
