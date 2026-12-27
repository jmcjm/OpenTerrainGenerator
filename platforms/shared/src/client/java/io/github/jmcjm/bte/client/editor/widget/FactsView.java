package io.github.jmcjm.bte.client.editor.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

import java.util.List;

/** What there is to know about something: a gray name and a value on each line, the values in one column. */
public final class FactsView extends AbstractWidget {

    private static final int LINE = 13;

    /** @param key of the name in the language file */
    public record Fact(String key, Component value) {}

    private final Font font = Minecraft.getInstance().font;
    private List<Fact> facts = List.of();

    public FactsView() {
        super(0, 0, 100, 0, Component.empty());
        this.active = false;
    }

    public void setFacts(List<Fact> facts) {
        this.facts = facts;
        height = facts.size() * LINE;
    }

    /** Leaves out the lines that have no room. */
    public void place(int x, int y, int width, int maxHeight) {
        setRectangle(width, Math.min(facts.size(), Math.max(0, maxHeight / LINE)) * LINE, x, y);
        setVisible(getHeight() > 0);
    }

    private int nameWidth() {
        return facts.stream().mapToInt(fact -> font.width(EditorText.tr(fact.key()))).max().orElse(0) + 10;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
        int valueX = getX() + nameWidth();
        for (int i = 0; i * LINE < getHeight(); i++) {
            Fact fact = facts.get(i);
            int y = getY() + i * LINE + 2;
            String value = fact.value().getString();
            String shown = EditorText.clip(font, value, getRight() - valueX);
            graphics.text(font, EditorText.tr(fact.key()), getX(), y, EditorText.GRAY);
            graphics.text(font, shown, valueX, y, EditorText.WHITE);
            int mouseX = graphics.mouseX(), mouseY = graphics.mouseY();
            if (!shown.equals(value) && mouseX >= getX() && mouseX < getRight() && mouseY >= y - 2 && mouseY < y - 2 + LINE) {
                graphics.setTooltipForNextFrame(font, font.split(fact.value(), 220), mouseX, mouseY);
            }
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        for (Fact fact : facts) output.add(NarratedElementType.HINT, EditorText.tr(fact.key()).append(" ").append(fact.value()));
    }
}
