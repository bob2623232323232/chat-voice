package dev.chatvoice;

import net.fabricmc.loader.api.FabricLoader;
import javax.sound.sampled.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

public class Speech {
    public static final Queue<short[]> FRAMES = new ConcurrentLinkedQueue<>();
    public static volatile boolean enabled = true;
    public static volatile String voice = "";   // empty = system default
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "chatvoice");
        t.setDaemon(true);
        return t;
    });
    private static final String OS = System.getProperty("os.name").toLowerCase(Locale.ROOT);
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("chatvoice.txt");

    static void load() {
        try { voice = Files.readString(FILE).strip(); } catch (Exception ignored) { }
    }

    static void setVoice(String v) {
        voice = v;
        try { Files.writeString(FILE, v); } catch (Exception ignored) { }
    }

    public static void say(String text) {
        if (!enabled) return;
        WORKER.submit(() -> {
            try { synth(text); } catch (Exception e) { e.printStackTrace(); }
        });
    }

    private static String powershell(String script) {
        return Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
    }

    private static void synth(String text) throws Exception {
        Path in = Files.createTempFile("tts", ".txt");
        Path out = Files.createTempFile("tts", ".wav");
        try {
            // the message goes through a file, never onto the command line
            Files.writeString(in, " " + text);
            List<String> cmd = new ArrayList<>();
            if (OS.contains("win")) {
                String pick = voice.isEmpty() ? "" : "$s.SelectVoice('" + voice.replace("'", "''") + "');";
                cmd.addAll(List.of("powershell", "-NoProfile", "-EncodedCommand", powershell(
                    "Add-Type -AssemblyName System.Speech;$s=New-Object System.Speech.Synthesis.SpeechSynthesizer;" + pick
                    + "$s.SetOutputToWaveFile('" + out.toString().replace("'", "''") + "');"
                    + "$s.Speak([IO.File]::ReadAllText('" + in.toString().replace("'", "''") + "'));$s.Dispose()")));
            } else if (OS.contains("mac")) {
                cmd.addAll(List.of("say", "-f", in.toString(), "-o", out.toString(), "--data-format=LEI16@48000"));
                if (!voice.isEmpty()) cmd.addAll(List.of("-v", voice));
            } else {
                cmd.addAll(List.of("espeak-ng", "-f", in.toString(), "-w", out.toString()));
                if (!voice.isEmpty()) cmd.addAll(List.of("-v", voice));
            }
            new ProcessBuilder(cmd).inheritIO().start().waitFor();
            queue(out);
        } finally {
            Files.deleteIfExists(in);
            Files.deleteIfExists(out);
        }
    }

    // convert to 48 kHz mono and cut into the 20 ms frames voice chat uses
    private static void queue(Path wav) throws Exception {
        try (AudioInputStream src = AudioSystem.getAudioInputStream(wav.toFile())) {
            float rate = src.getFormat().getSampleRate();
            int ch = src.getFormat().getChannels();
            AudioFormat pcm = new AudioFormat(rate, 16, ch, true, false);
            byte[] b = AudioSystem.getAudioInputStream(pcm, src).readAllBytes();
            int n = b.length / (2 * ch);
            int total = (int) (n * 48000L / rate);
            for (int start = 0; start < total; start += 960) {
                short[] f = new short[960];
                for (int i = 0; i < 960 && start + i < total; i++) {
                    int p = Math.min(n - 1, (int) ((start + i) * (double) rate / 48000)) * 2 * ch;
                    f[i] = (short) ((b[p] & 255) | (b[p + 1] << 8));
                }
                FRAMES.add(f);
            }
        }
    }

    static List<String> voices() {
        List<String> list = new ArrayList<>();
        list.add("");
        try {
            List<String> cmd = OS.contains("win")
                ? List.of("powershell", "-NoProfile", "-EncodedCommand", powershell(
                    "Add-Type -AssemblyName System.Speech;(New-Object System.Speech.Synthesis.SpeechSynthesizer).GetInstalledVoices()|%{$_.VoiceInfo.Name}"))
                : OS.contains("mac") ? List.of("say", "-v", "?") : List.of("espeak-ng", "--voices");
            Process p = new ProcessBuilder(cmd).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            for (String line : new String(p.getInputStream().readAllBytes()).split("\\R")) {
                if (line.isBlank()) continue;
                if (OS.contains("win")) list.add(line.strip());
                else if (OS.contains("mac")) list.add(line.split("\\s{2,}|\\s+[a-z]{2}_")[0].strip());
                else {
                    String[] c = line.strip().split("\\s+");
                    if (c.length > 1 && !c[0].equals("Pty")) list.add(c[1]);
                }
            }
        } catch (Exception e) { e.printStackTrace(); }
        return list;
    }
}
