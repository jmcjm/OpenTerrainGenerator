package com.pg85.otg.client.editor.widget;

import com.pg85.otg.config.dimensions.WorldPresetConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;

/**
 * Edits one dimension slot. Overworld: allowNonOTG (OTG preset or another world type);
 * Nether/End: allowVanilla (OTG preset or null = vanilla); custom: OTG preset only.
 */
public class DimensionSlotWidget {

    private static final List<String> BUILT_IN_NON_OTG_TYPES = List.of(
        "normal", "flat", "amplified", "large_biomes"
    );
    private static final int PORTAL_LABEL_WIDTH = 90;
    private static final int COMPACT_PORTAL_LABEL_WIDTH = 84;

    private final WorldPresetConfig.OTGDimension dim;
    private final boolean allowNonOTG;
    private final boolean allowVanilla;
    private final List<String> otgPresets;
    private final Runnable onChanged;
    private final Runnable onStructureChanged;

    private int x, y, width;
    /** Short screens: tighter rows and the four portal fields in two columns. */
    private boolean compact;
    private boolean usingNonOTG;
    private boolean usingVanilla;

    public DimensionSlotWidget(WorldPresetConfig.OTGDimension dim,
                               boolean allowNonOTG, boolean allowVanilla,
                               List<String> otgPresets,
                               Runnable onChanged,
                               Runnable onStructureChanged) {
        this.dim = dim;
        this.allowNonOTG = allowNonOTG;
        this.allowVanilla = allowVanilla;
        this.otgPresets = otgPresets;
        this.onChanged = onChanged;
        this.onStructureChanged = onStructureChanged;

        if (dim instanceof WorldPresetConfig.OTGOverWorld ow) {
            this.usingNonOTG = ow.NonOTGWorldType != null && !ow.NonOTGWorldType.isBlank();
        }
        this.usingVanilla = !usingNonOTG && (dim.PresetFolderName == null || dim.PresetFolderName.isBlank());
    }

    public void setCompact(boolean compact) { this.compact = compact; }

    private int rowStep() { return compact ? 20 : 24; }

    /** Height init() lays out, for the given mode. */
    public int contentHeight(boolean compactLayout) {
        if (!allowNonOTG && dim.isNonOTG()) return 18;
        int step = compactLayout ? 20 : 24;
        int h = 0;
        if (allowNonOTG || allowVanilla) h += step;
        if (usingNonOTG) h += 2 * step;
        else if (!usingVanilla) h += step;
        h += step;                       // seed
        h += compactLayout ? 40 : 80;    // portal fields
        return h + 18;                   // RespawnInDimension
    }

    public void init(int x, int y, int width, Consumer<Button> addButton, Consumer<EditBox> addEditBox) {
        this.x = x;
        this.y = y;
        this.width = width;

        var font = Minecraft.getInstance().font;
        int row = y;

        if (!allowNonOTG && dim.isNonOTG()) {
            String name = dim.DimensionName != null ? dim.DimensionName + " — " : "";
            Button label = Button.builder(
                Component.literal(name + "Non-OTG: " + dim.NonOTGWorldType),
                b -> {}
            ).bounds(x, row, width, 18).build();
            label.active = false;
            addButton.accept(label);
            return;
        }

        if (allowNonOTG) {
            Button otgBtn = Button.builder(
                Component.literal((usingNonOTG ? "( ) " : "(●) ") + "OTG Preset"),
                b -> setUsingNonOTG(false)
            ).bounds(x, row, 130, 18).build();
            Button nonOtgBtn = Button.builder(
                Component.literal((usingNonOTG ? "(●) " : "( ) ") + "Non-OTG Type"),
                b -> setUsingNonOTG(true)
            ).bounds(x + 135, row, 140, 18).build();
            addButton.accept(otgBtn);
            addButton.accept(nonOtgBtn);
            row += rowStep();
        } else if (allowVanilla) {
            Button vanillaBtn = Button.builder(
                Component.literal((usingVanilla ? "[✓] " : "[ ] ") + "Use vanilla"),
                b -> setUsingVanilla(!usingVanilla)
            ).bounds(x, row, 160, 18).build();
            addButton.accept(vanillaBtn);
            row += rowStep();
        }

        if (usingNonOTG) {
            String label = "Type: " + currentNonOTGType();
            Button typeBtn = Button.builder(
                Component.literal(label),
                b -> cycleNonOTGType()
            ).bounds(x, row, 240, 18).build();
            addButton.accept(typeBtn);
            row += rowStep();

            // NonOTGGeneratorSettings text field (optional JSON for flat)
            var ow = (WorldPresetConfig.OTGOverWorld) dim;
            EditBox settingsBox = new EditBox(font, x + 160, row, Math.min(200, width - 160), 16, Component.empty());
            settingsBox.setMaxLength(4096);
            settingsBox.setValue(ow.NonOTGGeneratorSettings == null ? "" : ow.NonOTGGeneratorSettings);
            settingsBox.setResponder(v -> { ow.NonOTGGeneratorSettings = v.isEmpty() ? null : v; onChanged.run(); });
            addEditBox.accept(settingsBox);
            row += rowStep();
        } else if (!usingVanilla) {
            if (!dim.isNonOTG()
                    && (dim.PresetFolderName == null || dim.PresetFolderName.isBlank())
                    && !otgPresets.isEmpty()) {
                dim.PresetFolderName = otgPresets.get(0);
                onChanged.run();
            }
            String label = "Preset: " + (dim.PresetFolderName == null ? "(none)" : dim.PresetFolderName);
            Button presetBtn = Button.builder(
                Component.literal(label),
                b -> cycleOtgPreset()
            ).bounds(x, row, 240, 18).build();
            addButton.accept(presetBtn);
            row += rowStep();
        }

        EditBox seedBox = new EditBox(font, x + 60, row, Math.min(180, width - 60), 16, Component.empty());
        seedBox.setMaxLength(32);
        seedBox.setValue(String.valueOf(dim.Seed));
        seedBox.setResponder(val -> {
            try { dim.Seed = Long.parseLong(val); onChanged.run(); } catch (NumberFormatException ignored) {}
        });
        addEditBox.accept(seedBox);
        row += rowStep();

        portalField(font, 0, row, dim.PortalBlocks,          v -> { dim.PortalBlocks = blankToNull(v); onChanged.run(); }, addEditBox);
        portalField(font, 1, row, dim.PortalColor,           v -> { dim.PortalColor = blankToNull(v); onChanged.run(); }, addEditBox);
        portalField(font, 2, row, dim.PortalMob,             v -> { dim.PortalMob = blankToNull(v); onChanged.run(); }, addEditBox);
        portalField(font, 3, row, dim.PortalIgnitionSource,  v -> { dim.PortalIgnitionSource = blankToNull(v); onChanged.run(); }, addEditBox);
        row += compact ? 40 : 80;

        boolean respawn = Boolean.TRUE.equals(dim.RespawnInDimension);
        Button respawnBtn = Button.builder(
            Component.literal((respawn ? "[✓] " : "[ ] ") + "RespawnInDimension"),
            b -> { dim.RespawnInDimension = !Boolean.TRUE.equals(dim.RespawnInDimension); onChanged.run(); onStructureChanged.run(); }
        ).bounds(x, row, 200, 18).build();
        addButton.accept(respawnBtn);
    }

    /** Label position of portal field index (0-3); compact puts two fields on each row. */
    private int portalX(int index) {
        return compact ? x + (index % 2) * (width / 2) : x;
    }

    private int portalY(int index, int top) {
        return top + (compact ? index / 2 : index) * 20;
    }

    private void portalField(net.minecraft.client.gui.Font font, int index, int top,
                             String value, Consumer<String> setter, Consumer<EditBox> addEditBox) {
        int labelW = compact ? COMPACT_PORTAL_LABEL_WIDTH : PORTAL_LABEL_WIDTH;
        int boxW = compact ? width / 2 - labelW - 6 : Math.min(220, width - labelW);
        EditBox box = new EditBox(font, portalX(index) + labelW, portalY(index, top), boxW, 16, Component.empty());
        box.setMaxLength(128);
        box.setValue(value == null ? "" : value);
        box.setResponder(setter);
        addEditBox.accept(box);
    }

    private String currentNonOTGType() {
        if (!(dim instanceof WorldPresetConfig.OTGOverWorld ow)) return "normal";
        return ow.NonOTGWorldType == null ? "normal" : ow.NonOTGWorldType;
    }

    private void cycleNonOTGType() {
        if (!(dim instanceof WorldPresetConfig.OTGOverWorld ow)) return;
        String current = currentNonOTGType();
        int idx = BUILT_IN_NON_OTG_TYPES.indexOf(current);
        // If value is custom (e.g. "biomesoplenty"), cycle starts from 0
        int next = (idx + 1) % BUILT_IN_NON_OTG_TYPES.size();
        ow.NonOTGWorldType = BUILT_IN_NON_OTG_TYPES.get(next);
        onChanged.run();
        onStructureChanged.run();
    }

    private void cycleOtgPreset() {
        if (otgPresets.isEmpty()) return;
        int idx = otgPresets.indexOf(dim.PresetFolderName);
        int next = (idx + 1) % otgPresets.size();
        dim.PresetFolderName = otgPresets.get(next);
        onChanged.run();
        onStructureChanged.run();
    }

    private void setUsingNonOTG(boolean useNonOTG) {
        if (!(dim instanceof WorldPresetConfig.OTGOverWorld ow)) return;
        this.usingNonOTG = useNonOTG;
        if (useNonOTG) {
            if (ow.NonOTGWorldType == null) ow.NonOTGWorldType = "normal";
            ow.PresetFolderName = null;
            this.usingVanilla = false;
        } else {
            ow.NonOTGWorldType = null;
            ow.NonOTGGeneratorSettings = null;
            if ((ow.PresetFolderName == null || ow.PresetFolderName.isBlank()) && !otgPresets.isEmpty()) {
                ow.PresetFolderName = otgPresets.get(0);
            }
        }
        onChanged.run();
        onStructureChanged.run();
    }

    private void setUsingVanilla(boolean vanilla) {
        this.usingVanilla = vanilla;
        if (vanilla) {
            dim.PresetFolderName = null;
        } else if (!otgPresets.isEmpty()) {
            dim.PresetFolderName = otgPresets.get(0);
        }
        onChanged.run();
        onStructureChanged.run();
    }

    public void render(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        if (!allowNonOTG && dim.isNonOTG()) {
            return; // read-only label already rendered as a widget button in init()
        }

        var font = Minecraft.getInstance().font;
        int row = y;

        // Mode selector row (OTG/Non-OTG or Use vanilla) — mirrors init()
        if (allowNonOTG || allowVanilla) row += rowStep();

        // Preset/type row — ONLY when not vanilla
        if (!usingVanilla) {
            row += rowStep();
            if (usingNonOTG) {
                g.text(font, "Generator Settings (JSON):", x, row + 4, 0xFF888888);
                row += rowStep();
            }
        }

        g.text(font, "Seed:", x, row + 4, 0xFFAAAAAA);
        row += rowStep();

        // Portal config (always rendered — matches init())
        String[] portalLabels = {"Portal Blocks:", "Portal Color:", "Portal Mob:", "Ignition Source:"};
        for (int i = 0; i < portalLabels.length; i++) {
            g.text(font, portalLabels[i], portalX(i), portalY(i, row) + 4, 0xFFAAAAAA);
        }
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s;
    }
}
