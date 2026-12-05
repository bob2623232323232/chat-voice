package dev.chatvoice;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;

public class ChatVoice implements ClientModInitializer {
    private boolean open;

    @Override
    public void onInitializeClient() {
        Speech.load();
        ClientSendMessageEvents.CHAT.register(Speech::say);
        ClientCommandRegistrationCallback.EVENT.register((d, a) ->
            d.register(ClientCommandManager.literal("tts").executes(c -> { open = true; return 1; })));
        // opened next tick, after the chat screen has closed
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (open) { open = false; mc.setScreen(new VoiceScreen()); }
        });
    }
}
