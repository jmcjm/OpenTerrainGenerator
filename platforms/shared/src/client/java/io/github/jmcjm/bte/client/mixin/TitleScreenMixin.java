package io.github.jmcjm.bte.client.mixin;

import io.github.jmcjm.bte.client.editor.screen.StartScreen;
import io.github.jmcjm.bte.util.BTEVersion;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.FriendsButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {

    private static final int BTE_GAP = 4;
    private static final int BTE_MARGIN = 2;

    @Shadow
    private FriendsButton friends;

    protected TitleScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void bte$addEditorButton(CallbackInfo ci) {
        Component label = Component.literal("BTStudio");
        int buttonWidth = font.width(label) + 10;
        int buttonHeight = 20;

        // The small icon row (friends, language, accessibility, plus whatever the loader
        // or other mods put there) is the one place on the title screen with free room.
        List<AbstractWidget> row = new ArrayList<>();
        List<AbstractWidget> others = new ArrayList<>();
        for (GuiEventListener child : children()) {
            if (child instanceof AbstractWidget widget) {
                if (friends != null && widget.getY() == friends.getY() && widget.getHeight() == friends.getHeight()) {
                    row.add(widget);
                } else {
                    others.add(widget);
                }
            }
        }

        int x;
        int y;
        if (!row.isEmpty()) {
            int left = Integer.MAX_VALUE;
            int right = Integer.MIN_VALUE;
            for (AbstractWidget widget : row) {
                left = Math.min(left, widget.getX());
                right = Math.max(right, widget.getRight());
            }
            int shift = (buttonWidth + BTE_GAP) / 2;
            x = right + BTE_GAP - shift;
            y = friends.getY() + (friends.getHeight() - buttonHeight) / 2;
            if (left - shift >= 0 && x + buttonWidth <= width && !bte$overlapsAny(others, x, y, buttonWidth, buttonHeight)) {
                for (AbstractWidget widget : row) {
                    widget.setX(widget.getX() - shift);
                }
            } else {
                x = width - buttonWidth - BTE_MARGIN;
                y = BTE_MARGIN;
            }
        } else {
            x = width - buttonWidth - BTE_MARGIN;
            y = BTE_MARGIN;
        }

        addRenderableWidget(Button.builder(
            label,
            btn -> minecraft.gui.setScreen(new StartScreen(this))
        ).bounds(x, y, buttonWidth, buttonHeight)
            .tooltip(Tooltip.create(Component.literal("BetterTerrainEngine " + BTEVersion.NAME))).build());
    }

    private static boolean bte$overlapsAny(List<AbstractWidget> widgets, int x, int y, int w, int h) {
        for (AbstractWidget widget : widgets) {
            if (widget.isVisible()
                && x < widget.getRight() && widget.getX() < x + w
                && y < widget.getBottom() && widget.getY() < y + h) {
                return true;
            }
        }
        return false;
    }
}
