package com.pg85.otg.client.editor.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.*;
import java.util.function.Consumer;

public class TreeListWidget extends ScrollablePanel {

    private static final int INDENT = 10;
    private static final String EXPANDED = "\u25BC ";
    private static final String COLLAPSED = "\u25B6 ";

    private final List<TreeNode> allNodes = new ArrayList<>();
    private List<TreeNode> visibleNodes = new ArrayList<>();
    private int selectedIndex = -1;
    private Consumer<TreeNode> onSelect;

    public record TreeNode(String name, String fullPath, int depth, boolean isFolder, List<TreeNode> children) {
        private static final List<TreeNode> NO_CHILDREN = List.of();

        public static TreeNode folder(String name, String fullPath, int depth) {
            return new TreeNode(name, fullPath, depth, true, new ArrayList<>());
        }

        public static TreeNode file(String name, String fullPath, int depth) {
            return new TreeNode(name, fullPath, depth, false, NO_CHILDREN);
        }
    }

    private final Set<String> expandedPaths = new HashSet<>();

    public TreeListWidget(int x, int y, int width, int height, int itemHeight) {
        super(x, y, width, height, itemHeight);
    }

    public void setOnSelect(Consumer<TreeNode> onSelect) { this.onSelect = onSelect; }
    public int getSelectedIndex() { return selectedIndex; }

    public TreeNode getSelectedNode() {
        return (selectedIndex >= 0 && selectedIndex < visibleNodes.size())
            ? visibleNodes.get(selectedIndex) : null;
    }

    @Override
    protected int getTotalItemCount() {
        return visibleNodes.size();
    }

    /** Builds the tree from relative paths like "Trees/Oak/BigOak1.bo3", creating intermediate folders. */
    public void buildFromPaths(List<String> relativePaths) {
        allNodes.clear();
        expandedPaths.clear();

        Map<String, TreeNode> folderMap = new LinkedHashMap<>();
        TreeNode root = TreeNode.folder("", "", -1);
        folderMap.put("", root);

        for (String path : relativePaths) {
            String[] parts = path.replace('\\', '/').split("/");
            StringBuilder currentPath = new StringBuilder();

            TreeNode parent = root;
            for (int i = 0; i < parts.length - 1; i++) {
                if (!currentPath.isEmpty()) currentPath.append("/");
                currentPath.append(parts[i]);
                String folderPath = currentPath.toString();

                TreeNode folder = folderMap.get(folderPath);
                if (folder == null) {
                    folder = TreeNode.folder(parts[i], folderPath, i);
                    folderMap.put(folderPath, folder);
                    parent.children().add(folder);
                }
                parent = folder;
            }

            String fileName = parts[parts.length - 1];
            parent.children().add(TreeNode.file(fileName, path, parts.length - 1));
        }

        // Sort children: folders first, then files, both alphabetically
        sortChildren(root);
        allNodes.addAll(root.children());

        rebuildVisible();
    }

    private void sortChildren(TreeNode node) {
        if (!node.isFolder() || node.children().isEmpty()) return;
        node.children().sort((a, b) -> {
            if (a.isFolder() != b.isFolder()) return a.isFolder() ? -1 : 1;
            return a.name().compareToIgnoreCase(b.name());
        });
        for (TreeNode child : node.children()) sortChildren(child);
    }

    /**
     * Filter tree by search text. Matches file names (not folders).
     * Expands folders that contain matching files.
     */
    public void filter(String searchText) {
        if (searchText == null || searchText.isBlank()) {
            rebuildVisible();
            return;
        }

        String lower = searchText.toLowerCase();
        visibleNodes = new ArrayList<>();
        for (TreeNode node : allNodes) {
            collectMatching(node, lower, visibleNodes);
        }
        scrollOffset = 0;
        selectedIndex = -1;
    }

    private boolean collectMatching(TreeNode node, String filter, List<TreeNode> out) {
        if (node.isFolder()) {
            List<TreeNode> matchingChildren = new ArrayList<>();
            boolean hasMatch = false;
            for (TreeNode child : node.children()) {
                if (collectMatching(child, filter, matchingChildren)) {
                    hasMatch = true;
                }
            }
            if (hasMatch) {
                out.add(node);
                out.addAll(matchingChildren);
            }
            return hasMatch;
        } else {
            if (node.name().toLowerCase().contains(filter)) {
                out.add(node);
                return true;
            }
            return false;
        }
    }

    private void rebuildVisible() {
        visibleNodes = new ArrayList<>();
        for (TreeNode node : allNodes) {
            addVisible(node);
        }
        clampScroll();
    }

    private void addVisible(TreeNode node) {
        visibleNodes.add(node);
        if (node.isFolder() && expandedPaths.contains(node.fullPath())) {
            for (TreeNode child : node.children()) {
                addVisible(child);
            }
        }
    }

    public int getTotalFileCount() {
        return countFiles(allNodes);
    }

    private int countFiles(List<TreeNode> nodes) {
        int count = 0;
        for (TreeNode n : nodes) {
            if (n.isFolder()) count += countFiles(n.children());
            else count++;
        }
        return count;
    }

    public void render(GuiGraphicsExtractor graphics) {
        if (visibleNodes.isEmpty()) return;
        Font font = Minecraft.getInstance().font;

        graphics.fill(x, y, x + width, y + height, 0xFF1E1E1E);

        int maxVisible = getMaxVisible();
        clampScroll();

        graphics.enableScissor(x, y, x + width, y + height);
        for (int i = 0; i < maxVisible && (i + scrollOffset) < visibleNodes.size(); i++) {
            int idx = i + scrollOffset;
            TreeNode node = visibleNodes.get(idx);
            int iy = y + i * itemHeight;

            if (idx == selectedIndex) {
                graphics.fill(x, iy, x + width, iy + itemHeight, 0xFF2A3A4A);
                graphics.fill(x, iy, x + 3, iy + itemHeight, 0xFF4A8AFF);
            }

            int indent = x + 4 + node.depth() * INDENT;
            int textColor = idx == selectedIndex ? 0xFFFFFFFF : 0xFFAAAAAA;

            if (node.isFolder()) {
                boolean expanded = expandedPaths.contains(node.fullPath());
                String prefix = expanded ? EXPANDED : COLLAPSED;
                int folderColor = idx == selectedIndex ? 0xFFFFCC44 : 0xFFCCAA33;
                graphics.text(font, prefix + node.name(), indent, iy + (itemHeight - 8) / 2, folderColor);
            } else {
                graphics.text(font, node.name(), indent, iy + (itemHeight - 8) / 2, textColor);
            }
        }
        graphics.disableScissor();

        renderScrollbar(graphics);
    }

    public boolean mouseClicked(double mouseX, double mouseY) {
        if (!isInBounds(mouseX, mouseY)) return false;
        if (handleScrollbarClick(mouseX, mouseY)) return true;

        int clicked = (int) ((mouseY - y) / itemHeight) + scrollOffset;
        if (clicked < 0 || clicked >= visibleNodes.size()) return false;

        TreeNode node = visibleNodes.get(clicked);

        if (node.isFolder()) {
            if (expandedPaths.contains(node.fullPath())) {
                expandedPaths.remove(node.fullPath());
            } else {
                expandedPaths.add(node.fullPath());
            }
            rebuildVisible();
            return true;
        } else {
            selectedIndex = clicked;
            if (onSelect != null) onSelect.accept(node);
            return true;
        }
    }

    public boolean mouseDragged(double mouseX, double mouseY) {
        return handleScrollbarDrag(mouseX, mouseY);
    }

    public boolean mouseReleased() {
        return handleScrollbarRelease();
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return handleMouseScrolled(mouseX, mouseY, delta);
    }
}
