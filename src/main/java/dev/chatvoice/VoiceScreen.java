package dev.chatvoice;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class VoiceScreen extends Screen {
    private final CompletableFuture<List<String>> voices = CompletableFuture.supplyAsync(Speech::voices);

    VoiceScreen() { super(Component.literal("Chat Voice")); }

    @Override
    protected void init() {
        int x = width / 2 - 100, y = height / 2 - 40;
        add(x, y, "Speak my chat: " + (Speech.enabled ? "ON" : "OFF"), () -> {
            Speech.enabled = !Speech.enabled;
            if (!Speech.enabled) Speech.FRAMES.clear();
            rebuildWidgets();
        });
        add(x, y + 24, "Voice: " + (Speech.voice.isEmpty() ? "Default" : Speech.voice), () -> {
            if (!voices.isDone()) return;   // still loading, click again
            List<String> v = voices.join();
            Speech.setVoice(v.get((v.indexOf(Speech.voice) + 1) % v.size()));
            rebuildWidgets();
        });
        add(x, y + 48, "Test (others will hear it)", () -> Speech.say("Hello, can you hear me?"));
        add(x, y + 72, "Done", this::onClose);
    }

    private void add(int x, int y, String label, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run()).bounds(x, y, 200, 20).build());
    }
}
