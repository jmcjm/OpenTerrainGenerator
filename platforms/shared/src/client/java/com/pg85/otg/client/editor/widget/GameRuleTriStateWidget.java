package com.pg85.otg.client.editor.widget;

import com.pg85.otg.client.editor.data.PropertyType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import org.jspecify.annotations.Nullable;
import java.util.function.Consumer;

/**
 * Tri-state editor for one GameRule: booleans default/true/false, integers default/custom + input.
 * "default" = null value in YAML (don't override vanilla).
 */
public class GameRuleTriStateWidget {

    public static final int ROW_HEIGHT = 18;

    private static final int NAME_W = 170;
    private static final int RADIO_DEFAULT_W = 60;
    private static final int RADIO_BOOL_W = 50;
    private static final int MIN_NAME_W = 60;
    /** Room right of the radios: the "false" radio, or the INT value box. */
    private static final int TAIL_W = 70;

    private final String ruleName;
    private final PropertyType type;
    private final Consumer<Object> onChange;

    private int x, y, width;
    private int nameW = NAME_W;
    private @Nullable Object currentValue;

    private @Nullable EditBox intEditBox;

    public GameRuleTriStateWidget(String ruleName, PropertyType type, @Nullable Object currentValue,
                                   Consumer<Object> onChange) {
        this.ruleName = ruleName;
        this.type = type;
        this.currentValue = currentValue;
        this.onChange = onChange;
    }

    /** Positions the widget and, for INT type, lazily creates the EditBox on first call. */
    public void init(int x, int y, int width) {
        this.x = x;
        this.y = y;
        this.width = width;
        // Narrow lists give up name width first, so the radios and the value box stay on screen
        nameW = Math.max(MIN_NAME_W, Math.min(NAME_W, width - RADIO_DEFAULT_W - RADIO_BOOL_W - TAIL_W));

        if (type == PropertyType.INT) {
            int ebX = x + nameW + RADIO_DEFAULT_W + RADIO_BOOL_W + 10;
            if (intEditBox == null) {
                var font = Minecraft.getInstance().font;
                intEditBox = new EditBox(font, ebX, y, 60, 14, Component.empty());
                intEditBox.setValue(currentValue instanceof Integer i ? i.toString() : "");
                intEditBox.setEditable(currentValue instanceof Integer);
                intEditBox.setResponder(val -> {
                    if (!(currentValue instanceof Integer)) return;
                    try {
                        int parsed = Integer.parseInt(val);
                        currentValue = parsed;
                        onChange.accept(parsed);
                    } catch (NumberFormatException ignored) {
                        // keep last valid value, don't push to callback
                    }
                });
            } else {
                intEditBox.setX(ebX);
                intEditBox.setY(y);
            }
        }
    }

    public @Nullable EditBox getEditBox() {
        return intEditBox;
    }

    public String getRuleName() {
        return ruleName;
    }

    public void render(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        var font = Minecraft.getInstance().font;
        g.text(font, EditorText.clip(font, ruleName, nameW - 4), x, y + 5, 0xFFCCCCCC);

        int rx = x + nameW;
        renderRadio(g, rx, y, currentValue == null, "default");

        if (type == PropertyType.BOOLEAN) {
            renderRadio(g, rx + RADIO_DEFAULT_W,           y, Boolean.TRUE.equals(currentValue),  "true");
            renderRadio(g, rx + RADIO_DEFAULT_W + RADIO_BOOL_W, y, Boolean.FALSE.equals(currentValue), "false");
        } else {
            renderRadio(g, rx + RADIO_DEFAULT_W, y, currentValue instanceof Integer, "custom");
            // EditBox rendered by MC widget system (registered by caller)
        }
    }

    private void renderRadio(GuiGraphicsExtractor g, int rx, int ry, boolean selected, String label) {
        var font = Minecraft.getInstance().font;
        int cx = rx + 5;
        int cy = ry + 7;
        int r = 4;
        g.fill(cx - r, cy - r, cx + r, cy + r, 0xFF333333);
        g.outline(cx - r, cy - r, 2 * r, 2 * r, 0xFF666666);
        if (selected) {
            g.fill(cx - r + 2, cy - r + 2, cx + r - 2, cy + r - 2, 0xFF66CC66);
        }
        g.text(font, label, rx + 12, ry + 5, selected ? 0xFF66CC66 : 0xFFAAAAAA);
    }

    public boolean mouseClicked(double mx, double my) {
        if (my < y || my > y + ROW_HEIGHT) return false;
        int rx = x + nameW;

        if (clickInRadio(mx, rx)) { setValue(null); return true; }

        if (type == PropertyType.BOOLEAN) {
            if (clickInRadio(mx, rx + RADIO_DEFAULT_W)) { setValue(Boolean.TRUE); return true; }
            if (clickInRadio(mx, rx + RADIO_DEFAULT_W + RADIO_BOOL_W)) { setValue(Boolean.FALSE); return true; }
        } else {
            if (clickInRadio(mx, rx + RADIO_DEFAULT_W)) {
                if (!(currentValue instanceof Integer)) setValue(0);
                return true;
            }
        }
        return false;
    }

    private boolean clickInRadio(double mx, int rx) {
        return mx >= rx && mx <= rx + 50;
    }

    private void setValue(@Nullable Object newValue) {
        currentValue = newValue;
        onChange.accept(newValue);
        if (intEditBox != null) {
            intEditBox.setEditable(newValue instanceof Integer);
            if (newValue instanceof Integer i) {
                intEditBox.setValue(i.toString());
            } else {
                intEditBox.setValue("");
            }
        }
    }
}
