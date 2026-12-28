package io.github.jmcjm.bte.client.editor.screen;

import io.github.jmcjm.bte.client.editor.widget.EditorText;
import io.github.jmcjm.bte.client.editor.widget.RowList;
import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig.BTEDimension;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Seed, time, portal and respawn of one dimension of a world preset. */
final class DimensionOptionsScreen extends EditorScreen {

    private final BTEDimension dimension;
    private final Consumer<BTEDimension> onDone;
    private RowList rows;
    private Button done;
    private Button cancel;

    /** @param dimension is changed; give it a copy */
    DimensionOptionsScreen(Component title, Screen parent, BTEDimension dimension, Consumer<BTEDimension> onDone) {
        super(title, parent);
        this.dimension = dimension;
        this.onDone = onDone;
    }

    @Override
    protected void create() {
        addTitle();
        rows = addRenderableWidget(new RowList());
        done = button(CommonComponents.GUI_DONE, () -> {
            onDone.accept(dimension);
            onClose();
        });
        cancel = button(CommonComponents.GUI_CANCEL, this::onClose);

        List<RowList.Row> list = new ArrayList<>();
        // Generators of other mods and of Minecraft always take the seed of the world.
        if (!dimension.isNonBTE()) list.add(seed());
        list.add(text("options.time_group", dimension.TimeGroup, value -> dimension.TimeGroup = value == null ? null : value.trim(), "options.time_group.own"));
        if (dimension.isNonBTE()) list.add(text("options.generator", dimension.NonOTGGeneratorSettings, value -> dimension.NonOTGGeneratorSettings = value));
        list.add(text("options.portal_blocks", dimension.PortalBlocks, value -> dimension.PortalBlocks = value));
        list.add(text("options.portal_color", dimension.PortalColor, value -> dimension.PortalColor = value));
        list.add(text("options.portal_mob", dimension.PortalMob, value -> dimension.PortalMob = value));
        list.add(text("options.portal_ignition", dimension.PortalIgnitionSource, value -> dimension.PortalIgnitionSource = value));
        Component respawn = EditorText.tr("options.respawn");
        list.add(new RowList.Row(respawn).tooltip(EditorText.tr("options.respawn.tooltip")).labelWidth(150)
            .addWide(CycleButton.onOffBuilder(Boolean.TRUE.equals(dimension.RespawnInDimension)).displayOnlyValue()
                .create(respawn, (button, value) -> dimension.RespawnInDimension = value)));
        rows.setRows(list, false);
    }

    private RowList.Row seed() {
        EditBox[] box = new EditBox[1];
        box[0] = EditorText.box(font, EditorText.tr("options.seed"), dimension.ownSeed().map(String::valueOf).orElse(""), text -> {
            try {
                dimension.Seed = text.isBlank() ? 0 : Long.parseLong(text.trim());
                box[0].setTextColor(EditBox.DEFAULT_TEXT_COLOR);
            } catch (NumberFormatException e) {
                box[0].setTextColor(EditorText.RED);
            }
            done.active = text.isBlank() || text.trim().matches("-?\\d{1,19}");
        });
        box[0].setHint(EditorText.gray(EditorText.tr("options.seed.world")));
        return new RowList.Row(EditorText.tr("options.seed")).tooltip(EditorText.tr("options.seed.tooltip")).labelWidth(150).addWide(box[0]);
    }

    private RowList.Row text(String key, @Nullable String value, Consumer<@Nullable String> onEdit) {
        return text(key, value, onEdit, "rules.default");
    }

    private RowList.Row text(String key, @Nullable String value, Consumer<@Nullable String> onEdit, String hint) {
        EditBox box = EditorText.box(font, EditorText.tr(key), value == null ? "" : value, text -> onEdit.accept(text.isBlank() ? null : text));
        box.setHint(EditorText.gray(EditorText.tr(hint)));
        return new RowList.Row(EditorText.tr(key)).tooltip(EditorText.tr(key + ".tooltip")).labelWidth(150).addWide(box);
    }

    @Override
    protected void arrange() {
        int w = Math.min(400, width - 2 * MARGIN);
        rows.updateSizeAndPosition(w, contentBottom() - contentTop(), (width - w) / 2, contentTop());
        placeFooter(0, 150, List.of(done, cancel));
    }
}
