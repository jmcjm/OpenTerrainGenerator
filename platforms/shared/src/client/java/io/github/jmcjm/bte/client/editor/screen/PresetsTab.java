package io.github.jmcjm.bte.client.editor.screen;

import io.github.jmcjm.bte.client.editor.data.BannerFile;
import io.github.jmcjm.bte.client.editor.widget.BannerView;
import io.github.jmcjm.bte.client.editor.widget.EditorText;
import io.github.jmcjm.bte.client.editor.widget.FactsView;
import io.github.jmcjm.bte.client.editor.widget.FactsView.Fact;
import io.github.jmcjm.bte.client.editor.widget.TextList;
import io.github.jmcjm.bte.presets.PresetBanner;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** One kind of preset on the start screen: search, list, and what there is to know about the selected one. */
abstract class PresetsTab<T> extends EditorTab {


    private static final Logger LOG = LoggerFactory.getLogger(PresetsTab.class);

    protected final StartScreen screen;
    private final EditBox search;
    private final TextList<Path> list = add(new TextList<>());
    private final StringWidget title;
    private final MultiLineTextWidget intro;
    private final BannerView banner;
    private final Button removeBanner;
    /** How to get a banner, or that the file is broken. */
    private final MultiLineTextWidget bannerNote;
    private final FactsView facts = add(new FactsView());
    private final MultiLineTextWidget description;

    private List<T> presets = List.of();
    private int x, y, width, height;

    protected PresetsTab(StartScreen screen) {
        this.screen = screen;
        search = add(EditorText.searchBox(font, EditorText.tr("search"), text -> fill(false)));
        list.setOnSelect(path -> selected());
        list.setOnOpen(path -> edit());
        title = add(new StringWidget(Component.empty(), font));
        intro = add(new MultiLineTextWidget(Component.empty(), font));
        banner = add(new BannerView(this::placeAgain));
        removeBanner = button(EditorText.tr("banner.remove"), this::askRemoveBanner);
        bannerNote = add(new MultiLineTextWidget(Component.empty(), font));
        description = add(new MultiLineTextWidget(Component.empty(), font));
    }

    /** From the disk, sorted by name. */
    protected abstract List<T> load();
    protected abstract Path path(T preset);
    protected abstract boolean isWorld();
    protected abstract List<Component> lines(T preset);
    protected abstract Component intro(@Nullable T preset);
    protected abstract List<Fact> facts(T preset);
    protected abstract String description(T preset);

    protected abstract boolean canEdit(T preset);
    protected abstract boolean canDelete(T preset);
    /** The folder of the DimensionPreset that Preview World shows, or null. */
    protected abstract @Nullable String previewFolder(T preset);

    abstract void edit();
    abstract void cloneSelected();
    abstract void askDelete();

    final @Nullable T getSelected() {
        Path selected = list.getSelectedValue();
        return selected == null ? null : presets.stream().filter(preset -> path(preset).equals(selected)).findFirst().orElse(null);
    }

    final @Nullable Path getSelectedPath() { return list.getSelectedValue(); }

    /** Reads the presets again and selects one. */
    final void reload(@Nullable Path wanted) {
        presets = load();
        if (wanted != null) search.setValue("");
        fill(true);
        Path selected = wanted != null ? wanted : list.getSelectedValue();
        if (presets.stream().noneMatch(preset -> path(preset).equals(selected))) {
            list.select(presets.isEmpty() ? null : path(presets.getFirst()));
        } else {
            list.select(selected);
        }
        if (wanted != null) list.reveal(wanted);
        selected();
    }

    private void fill(boolean keepPlace) {
        String wanted = search.getValue().toLowerCase(Locale.ROOT);
        List<TextList.Entry<Path>> entries = new ArrayList<>();
        for (T preset : presets) {
            List<Component> lines = lines(preset);
            if (lines.stream().anyMatch(line -> line.getString().toLowerCase(Locale.ROOT).contains(wanted))) {
                entries.add(new TextList.Entry<>(path(preset), lines, null, 0));
            }
        }
        list.setEntries(entries);
        if (!keepPlace) list.setScrollAmount(0);
        selected();
    }

    protected void selected() {
        T preset = getSelected();
        title.setMessage(preset == null ? EditorText.tr("start.nothing_selected") : lines(preset).getFirst());
        intro.setMessage(EditorText.gray(intro(preset)));
        facts.setFacts(preset == null ? List.of() : facts(preset));
        description.setMessage(EditorText.gray(Component.literal(preset == null ? "" : description(preset))));
        banner.show(preset == null ? null : PresetBanner.of(path(preset), isWorld()));
        placeAgain();
        screen.updateButtons();
    }

    private void placeAgain() {
        if (width > 0) arrange(x, y, width, height);
    }

    /** Takes a dropped picture as the banner of the selected preset. */
    final void drop(List<Path> files) {
        T preset = getSelected();
        Path picture = files.stream().filter(file -> file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")).findFirst().orElse(null);
        if (preset == null || picture == null) {
            AskScreen.show(AskScreen.notice(screen, EditorText.tr("banner.failed"), EditorText.tr(preset == null ? "start.nothing_selected" : "banner.not_png")));
            return;
        }
        Component name = lines(preset).getFirst();
        Path target = PresetBanner.of(path(preset), isWorld());
        if (Files.exists(target)) {
            AskScreen.show(AskScreen.confirm(screen, EditorText.tr("banner.replace", name), EditorText.tr("banner.replace.text"), EditorText.tr("banner.replace.yes"), () -> setBanner(picture, target)));
        } else {
            setBanner(picture, target);
        }
    }

    private void setBanner(Path picture, Path target) {
        AskScreen.show(screen);
        try {
            BannerFile.set(picture, target);
        } catch (BannerFile.BadPictureException e) {
            AskScreen.show(AskScreen.notice(screen, EditorText.tr("banner.failed"), e.getText()));
        } catch (IOException e) {
            LOG.error("Could not set the banner {}", target, e);
            AskScreen.show(AskScreen.notice(screen, EditorText.tr("banner.failed"), Component.literal(String.valueOf(e.getMessage()))));
        }
        selected();
    }

    private void askRemoveBanner() {
        T preset = getSelected();
        Path file = PresetBanner.of(path(preset), isWorld());
        AskScreen.show(AskScreen.confirm(screen, EditorText.tr("banner.remove.title", lines(preset).getFirst()), EditorText.tr("start.delete.file", file.getFileName().toString()),
            EditorText.tr("banner.remove"), () -> {
                AskScreen.show(screen);
                try {
                    Files.deleteIfExists(file);
                } catch (IOException e) {
                    LOG.error("Could not delete {}", file, e);
                    AskScreen.show(AskScreen.notice(screen, EditorText.tr("delete_failed", file.getFileName().toString()), Component.literal(String.valueOf(e.getMessage()))));
                }
                selected();
            }));
    }

    /** Another screen or tab is in front. */
    final void hidePicture() {
        banner.clear();
    }

    private int listWidth() { return Math.min(280, width * 45 / 100); }
    private int detailsWidth() { return width - listWidth() - 3 * GAP; }

    @Override
    protected void opened() {
        reload(null);
    }

    @Override
    protected void arrange(int x, int y, int width, int height) {
        boolean isResized = width != this.width;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        if (isResized) {
            selected();
            return;
        }
        int left = listWidth();
        place(search, x, y, left, 20);
        list.updateSizeAndPosition(left, height - 24, x, y + 24);

        int detailsX = x + left + 3 * GAP;
        int w = detailsWidth();
        int bottom = y + height;
        EditorScreen.placeLabel(title, detailsX, y, w);
        int top = y + 13;
        banner.setVisible(banner.hasPicture());
        if (banner.hasPicture()) {
            banner.place(detailsX, top, w, height * (height < 220 ? 30 : height < 400 ? 45 : 60) / 100);
            top += banner.getHeight() + 6;
        }
        // Also for a file that cannot be shown, or nobody could get rid of it here.
        removeBanner.setVisible(banner.hasFile());
        if (banner.hasFile()) {
            bottom -= 24;
            place(removeBanner, detailsX, bottom + 4, Math.min(110, w), 20);
        }
        bannerNote.setMessage(getSelected() == null || banner.hasFile() && !banner.isBroken() ? Component.empty()
            : banner.isBroken() ? EditorText.tr("banner.broken").withColor(EditorText.RED) : EditorText.gray(EditorText.tr("banner.hint")));
        bannerNote.setVisible(!bannerNote.getMessage().getString().isEmpty());
        if (bannerNote.isVisible()) {
            bannerNote.setMaxWidth(w).setMaxRows(2);
            bottom -= bannerNote.getHeight() + 4;
            bannerNote.setPosition(detailsX, bottom + 4);
        }
        top = placeText(intro, detailsX, top, w, bottom);
        facts.place(detailsX, top, w, bottom - top);
        top += facts.getHeight() + 4;
        placeText(description, detailsX, top, w, bottom);
    }

    /** @return where the next text begins */
    private static int placeText(MultiLineTextWidget text, int x, int y, int width, int bottom) {
        int rows = (bottom - y) / 9;
        boolean isShown = rows > 0 && !text.getMessage().getString().isEmpty();
        text.setVisible(isShown);
        if (!isShown) return y;
        text.setMaxWidth(width).setMaxRows(rows).setPosition(x, y);
        return y + text.getHeight() + 6;
    }
}
