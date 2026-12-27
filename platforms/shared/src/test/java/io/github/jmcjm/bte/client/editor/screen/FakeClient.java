package io.github.jmcjm.bte.client.editor.screen;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.systems.RenderSystem;
import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.test.engine.TestBTEEngine;
import net.minecraft.SharedConstants;
import net.minecraft.client.GameNarrator;
import net.minecraft.client.InputType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import sun.misc.Unsafe;

import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** As much of the client as screens need, which cannot start without a window. All letters are 6 wide, like most of the game's. */
class FakeClient implements BeforeEachCallback, AfterEachCallback {

    private static final Unsafe UNSAFE = unsafe();

    Path bteRoot;
    private Object engineBefore;
    private Language languageBefore;

    private static class Client extends Minecraft {
        private Client() { super(null); }
        @Override public void onTextInputFocusChange(GuiEventListener widget, boolean focused) {}
        @Override public SoundManager getSoundManager() { return allocate(Silence.class); }
        @Override public GameNarrator getNarrator() { return allocate(Mute.class); }
        /** Work of other threads that wants to show its result. */
        @Override public void execute(Runnable task) {}
    }

    private static class Silence extends SoundManager {
        private Silence() { super(null); }
        @Override public SoundEngine.PlayResult play(SoundInstance sound) { return SoundEngine.PlayResult.NOT_STARTED; }
    }

    private static class Mute extends GameNarrator {
        private Mute() { super(null); }
        @Override public boolean isActive() { return false; }
    }

    private static class Screens extends Gui {
        private Screen shown;
        private Screens() { super(null, null, null); }
        @Override public Screen screen() { return shown; }
        @Override public void setScreen(Screen screen) {
            int width = shown == null ? 640 : shown.width, height = shown == null ? 360 : shown.height;
            shown = screen;
            if (screen == null) return;
            screen.added();
            screen.init(width, height);
        }
    }

    private static class Texts extends Language {
        private final Map<String, String> texts = new HashMap<>();
        private final Language game = Language.getInstance();
        @Override public String getOrDefault(String key, String other) { return texts.getOrDefault(key, game.getOrDefault(key, other)); }
        @Override public boolean has(String key) { return texts.containsKey(key) || game.has(key); }
        @Override public boolean isDefaultRightToLeft() { return false; }
        @Override public FormattedCharSequence getVisualOrder(FormattedText text) { return game.getVisualOrder(text); }
    }

    private static Unsafe unsafe() {
        try {
            Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            return (Unsafe) field.get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T allocate(Class<T> type) {
        try {
            return (T) UNSAFE.allocateInstance(type);
        } catch (InstantiationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object set(Class<?> owner, Object target, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        Object before = field.get(target);
        field.set(target, value);
        return before;
    }

    @Override
    public void beforeEach(ExtensionContext context) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Font font = new Font(null);
        set(Font.class, font, "splitter", new StringSplitter((letter, style) -> 6));
        Client client = allocate(Client.class);
        set(Minecraft.class, client, "font", font);
        set(Minecraft.class, client, "gui", allocate(Screens.class));
        set(Minecraft.class, client, "lastInputType", InputType.MOUSE);
        set(Minecraft.class, null, "instance", client);
        set(RenderSystem.class, null, "renderThread", Thread.currentThread());
        bteRoot = Files.createTempDirectory("bte");
        engineBefore = set(BTE.class, null, "Engine", new TestBTEEngine(bteRoot));

        languageBefore = Language.getInstance();
        Texts texts = new Texts();
        try (var json = new InputStreamReader(FakeClient.class.getResourceAsStream("/assets/bte/lang/en_us.json"), StandardCharsets.UTF_8)) {
            JsonParser.parseReader(json).getAsJsonObject().entrySet().forEach(text -> texts.texts.put(text.getKey(), text.getValue().getAsString()));
        }
        Language.inject(texts);
    }

    @Override
    public void afterEach(ExtensionContext context) throws Exception {
        Language.inject(languageBefore);
        set(Minecraft.class, null, "instance", null);
        set(BTE.class, null, "Engine", engineBefore);
    }

    static Screen shown() {
        return Minecraft.getInstance().gui.screen();
    }

    static void show(Screen screen, int width, int height) {
        Minecraft.getInstance().gui.setScreen(screen);
        screen.resize(width, height);
    }
}
