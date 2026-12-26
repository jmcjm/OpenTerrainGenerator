package com.pg85.otg.client.editor.screen;

import com.pg85.otg.client.editor.data.BiomeLineParser;
import com.pg85.otg.client.editor.data.BiomeObjects;
import com.pg85.otg.client.editor.data.BiomeObjects.Addition;
import com.pg85.otg.client.editor.data.BiomeObjects.Kind;
import com.pg85.otg.client.editor.data.BiomeObjects.Target;
import com.pg85.otg.client.editor.data.ResourceEntry;
import com.pg85.otg.client.editor.widget.EditorText;
import com.pg85.otg.client.editor.widget.ScrollableListWidget;
import com.pg85.otg.customobject.CustomObject;
import com.pg85.otg.customobject.bo4.BO4;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;

/** Asks by which kind of line, in which line and with which chance an object comes into a biome. */
public class AddObjectScreen extends Screen {

    private final Screen parent;
    private final String objectName;
    private final CustomObject object;
    private final List<ResourceEntry> entries;
    private final BiomeLineParser parser;
    private final Consumer<Addition> onAdd;

    private final ScrollableListWidget targetList = new ScrollableListWidget(14);
    private Kind kind;
    private List<Target> targets = List.of();
    private int target;
    private String chance;
    private String tries = "1";
    private Addition result;
    private String misfit;
    private boolean startSwitch;
    private Button addButton;

    public AddObjectScreen(Screen parent, String biomeName, String objectName, CustomObject object, List<ResourceEntry> entries,
                    BiomeLineParser parser, Consumer<Addition> onAdd) {
        super(Component.literal("Add " + objectName + " to " + biomeName));
        this.parent = parent;
        this.objectName = objectName;
        this.object = object;
        this.entries = entries;
        this.parser = parser;
        this.onAdd = onAdd;
        choose(object instanceof BO4 ? Kind.CUSTOM_STRUCTURE : Kind.CUSTOM_OBJECT);
    }

    private void choose(Kind newKind) {
        kind = newKind;
        targets = BiomeObjects.targets(entries, kind, parser);
        misfit = BiomeObjects.misfit(kind, object, parser.structureType());
        target = 0;
        startSwitch = BiomeObjects.isStartSwitch(kind, parser);
        chance = kind == Kind.CUSTOM_STRUCTURE && !startSwitch ? "1" : "100";
        update();
    }

    private void update() {
        result = BiomeObjects.add(entries, kind, targets.get(target), objectName, chance, tries, parser);
        if (addButton != null) addButton.active = misfit == null && result.error() == null;
    }

    @Override
    protected void init() {
        int gap = 4;
        int kindW = Math.min(110, (width - 20 - 3 * gap) / 4);
        int x = (width - 4 * kindW - 3 * gap) / 2;
        for (Kind choice : Kind.values()) {
            Button button = Button.builder(Component.literal(choice.function), btn -> {
                choose(choice);
                targetList.reveal(0);
                rebuildWidgets();
            }).bounds(x, 22, kindW, 20).build();
            button.active = choice != kind;
            addRenderableWidget(button);
            x += kindW + gap;
        }

        targetList.setBounds(10, 58, width - 20, height - 58 - 92);
        targetList.setItems(targets.stream().map(t -> EditorText.clip(font, t.title(), width - 36)).toList());
        targetList.setSelectedIndex(target);
        targetList.setOnSelect(index -> {
            target = index;
            rebuildWidgets();
        });

        int fieldY = height - 84;
        int fieldX = 10;
        if (startSwitch) {
            addRenderableWidget(Button.builder(Component.literal(chance.equals("0") ? "Only branches may enter" : "Can start in this biome"), btn -> {
                chance = chance.equals("0") ? "100" : "0";
                rebuildWidgets();
            }).bounds(fieldX, fieldY - 2, 150, 20).build());
        } else if (kind.hasChance()) fieldX = addField("Chance %", fieldX, fieldY, chance, text -> chance = text);
        if (kind == Kind.TREE && targets.get(target).entry() == null) addField("Tries per chunk", fieldX, fieldY, tries, text -> tries = text);

        addButton = addRenderableWidget(Button.builder(Component.literal("Add"), btn -> {
            onAdd.accept(result);
            minecraft.gui.setScreen(parent);
        }).bounds(width / 2 - 84, height - 28, 80, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Cancel"), btn -> onClose())
            .bounds(width / 2 + 4, height - 28, 80, 20).build());
        update();
    }

    /** @return where the next field starts */
    private int addField(String label, int x, int y, String value, Consumer<String> onText) {
        int labelW = font.width(label);
        EditBox box = new EditBox(font, x + labelW + 6, y, 60, 16, Component.literal(label));
        box.setValue(value);
        box.setResponder(text -> {
            onText.accept(text);
            update();
        });
        addRenderableWidget(box);
        addRenderableWidget(new StringWidget(x, y + 4, labelW, 9, Component.literal(label), font));
        return x + labelW + 6 + 60 + 14;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        targetList.render(graphics);
        super.extractRenderState(graphics);
        graphics.centeredText(font, EditorText.clip(font, title.getString(), width - 20), width / 2, 7, 0xFFFFFFFF);
        graphics.text(font, "Where", 10, 47, 0xFF888888);
        if (!kind.hasChance()) {
            graphics.text(font, EditorText.clip(font, "CustomObject has no chance: the object's own file sets how often it comes.", width - 20),
                10, height - 80, 0xFF888888);
        }

        String problem = misfit != null ? misfit : result.error();
        graphics.text(font, problem != null ? "Not possible:" : "Result:", 10, height - 60, 0xFF888888);
        graphics.text(font, EditorText.clip(font, problem != null ? problem : result.changed().getLine(), width - 20),
            10, height - 48, problem != null ? 0xFFFF5555 : 0xFF66CC66);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (targetList.mouseClicked(event.x(), event.y())) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaH, double deltaV) {
        if (targetList.mouseScrolled(mouseX, mouseY, deltaV)) return true;
        return super.mouseScrolled(mouseX, mouseY, deltaH, deltaV);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (targetList.mouseDragged(event.x(), event.y())) return true;
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (targetList.mouseReleased()) return true;
        return super.mouseReleased(event);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
