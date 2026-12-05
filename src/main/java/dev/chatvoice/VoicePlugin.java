package dev.chatvoice;

import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MergeClientSoundEvent;

public class VoicePlugin implements VoicechatPlugin {
    @Override
    public String getPluginId() { return "chatvoice"; }

    @Override
    public void registerEvents(EventRegistration r) {
        r.registerEvent(MergeClientSoundEvent.class, e -> {
            short[] frame = Speech.FRAMES.poll();
            if (frame != null) e.mergeAudio(frame);
        });
    }
}
