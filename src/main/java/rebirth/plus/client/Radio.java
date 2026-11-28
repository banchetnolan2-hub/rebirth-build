package rebirth.plus.client;

import com.mojang.blaze3d.audio.OggAudioStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import rebirth.plus.RebirthPlus;

import javax.sound.sampled.AudioFormat;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** Radio REBIRTH : musiques du serveur (.ogg et .mp3, telechargees par morceaux) + disques vanilla. Sert aussi aux enceintes. */
public final class Radio {
    private static final Map<String, byte[]> CACHE = new LinkedHashMap<>();
    /** telechargements en cours : morceau -> parties recues */
    private static final Map<String, byte[][]> PARTS = new HashMap<>();
    private static final Map<String, Integer> GOT = new HashMap<>();
    private static final Map<String, List<Consumer<byte[]>>> WAIT = new HashMap<>();
    private static String loading;
    public static String playing;
    private static SoundInstance sound;

    private Radio() {}

    public static String pretty(String track) {
        String s = track;
        String low = s.toLowerCase(Locale.ROOT);
        if (low.endsWith(".ogg") || low.endsWith(".mp3")) s = s.substring(0, s.length() - 4);
        if (s.startsWith("joueurs/")) s = s.substring(8);
        return s.replace('_', ' ');
    }

    /** demande les octets d'un morceau (cache, sinon telechargement) */
    public static void fetch(String track, Consumer<byte[]> cb) {
        byte[] c = CACHE.get(track);
        if (c != null) { cb.accept(c); return; }
        boolean first = !WAIT.containsKey(track);
        WAIT.computeIfAbsent(track, k -> new ArrayList<>()).add(cb);
        if (first) ClientHooks.action("radio_get", "track", track);
    }

    public static void play(String track) {
        stop();
        loading = track;
        fetch(track, data -> { if (track.equals(loading)) { loading = null; start(track, data); } });
    }

    public static void playDisc(String name, SoundEvent ev) {
        stop();
        sound = new SimpleSoundInstance(ev.getLocation(), SoundSource.RECORDS, Settings.volume / 100f, 1f,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        playing = "Disque • " + name;
        Minecraft.getInstance().getSoundManager().play(sound);
    }

    public static void onChunk(String track, int index, int total, byte[] bytes) {
        if (track.startsWith("hd:") || track.startsWith("vh:")) { Photos.onChunk(track, index, total, bytes); return; }
        if (index < 0 || index >= total || !WAIT.containsKey(track)) return;
        byte[][] parts = PARTS.computeIfAbsent(track, k -> new byte[total][]);
        if (parts.length != total) { parts = new byte[total][]; PARTS.put(track, parts); GOT.put(track, 0); }
        if (parts[index] == null) { parts[index] = bytes; GOT.merge(track, 1, Integer::sum); }
        if (GOT.getOrDefault(track, 0) == total) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            for (byte[] p : parts) out.writeBytes(p);
            byte[] data = out.toByteArray();
            CACHE.put(track, data);
            while (CACHE.size() > 6) CACHE.remove(CACHE.keySet().iterator().next());
            PARTS.remove(track); GOT.remove(track);
            List<Consumer<byte[]>> l = WAIT.remove(track);
            if (l != null) for (Consumer<byte[]> cb : l) cb.accept(data);
        }
    }

    public static String loading() { return loading; }

    public static float progress() {
        if (loading == null) return 0;
        byte[][] p = PARTS.get(loading);
        return p == null || p.length == 0 ? 0 : GOT.getOrDefault(loading, 0) / (float) p.length;
    }

    private static void start(String track, byte[] data) {
        sound = new Stream(track, data, null, 0, 0);
        playing = pretty(track);
        Minecraft.getInstance().getSoundManager().play(sound);
        Toasts.push("toast", "Radio REBIRTH", "♫ " + playing, 0xFF5FA2, "♫");
    }

    public static void stop() {
        if (sound != null) Minecraft.getInstance().getSoundManager().stop(sound);
        sound = null; playing = null; loading = null;
    }

    public static boolean active() {
        return sound != null && Minecraft.getInstance().getSoundManager().isActive(sound);
    }

    public static void tick() {
        if (playing != null && sound != null && !active() && loading == null) {
            // laisse 2 s au moteur pour demarrer avant de considerer le morceau termine
            if (++idle > 40) { sound = null; playing = null; idle = 0; }
        } else idle = 0;
        Upload.tick();
    }
    private static int idle = 0;

    /** flux audio d'un morceau : ogg ou mp3, en mono pour les enceintes (son positionne), avec un saut au debut */
    public static AudioStream open(String track, byte[] data, boolean mono, double skipSeconds) throws IOException {
        AudioStream s = track.toLowerCase(Locale.ROOT).endsWith(".mp3") ? new Mp3Stream(data) : new OggAudioStream(new ByteArrayInputStream(data));
        if (mono) s = new MonoStream(s);
        if (skipSeconds > 0.2) {
            AudioFormat f = s.getFormat();
            long bytes = (long) (skipSeconds * f.getSampleRate()) * f.getChannels() * 2;
            while (bytes > 0) {
                ByteBuffer b = s.read((int) Math.min(bytes, 65536));
                if (b == null || b.remaining() == 0) break;
                bytes -= b.remaining();
            }
        }
        return s;
    }

    /** Son dont le flux audio vient de la memoire : non positionne (radio) ou a la position d'une enceinte. */
    public static final class Stream extends AbstractTickableSoundInstance {
        private final String track;
        private final byte[] data;
        private final BlockPos at;
        private final double skip;
        private final int range;

        public Stream(String track, byte[] data, BlockPos at, double skip, int range) {
            super(RebirthPlus.RADIO.get(), SoundSource.RECORDS, SoundInstance.createUnseededRandom());
            this.track = track; this.data = data; this.at = at; this.skip = skip; this.range = range;
            this.looping = false;
            if (at == null) {
                this.relative = true;
                this.attenuation = Attenuation.NONE;
                this.volume = Settings.volume / 100f;
                this.x = 0; this.y = 0; this.z = 0;
            } else {
                this.relative = false;
                this.attenuation = Attenuation.LINEAR;
                this.volume = Math.max(0.5f, range / 16f);
                this.x = at.getX() + 0.5; this.y = at.getY() + 0.5; this.z = at.getZ() + 0.5;
            }
        }

        @Override
        public void tick() { if (at == null) this.volume = Math.max(0.001f, Settings.volume / 100f); }

        public void end() { stop(); }

        @Override
        public CompletableFuture<AudioStream> getStream(SoundBufferLibrary lib, Sound s, boolean loop) {
            try {
                return CompletableFuture.completedFuture(open(track, data, at != null, skip));
            } catch (Throwable e) {
                return CompletableFuture.failedFuture(e);
            }
        }
    }

    /** stereo -> mono (OpenAL ne place dans l'espace que les sons mono) */
    static final class MonoStream implements AudioStream {
        private final AudioStream in;
        private final AudioFormat fmt;

        MonoStream(AudioStream in) {
            this.in = in;
            AudioFormat f = in.getFormat();
            this.fmt = new AudioFormat(f.getSampleRate(), 16, 1, true, false);
        }

        @Override public AudioFormat getFormat() { return fmt; }

        @Override
        public ByteBuffer read(int size) throws IOException {
            if (in.getFormat().getChannels() == 1) return in.read(size);
            ByteBuffer b = in.read(size * 2);
            if (b == null) return null;
            ByteBuffer out = org.lwjgl.BufferUtils.createByteBuffer(b.remaining() / 2 + 2);
            b.order(java.nio.ByteOrder.LITTLE_ENDIAN);
            out.order(java.nio.ByteOrder.LITTLE_ENDIAN);
            while (b.remaining() >= 4) {
                int l = b.getShort(), r = b.getShort();
                out.putShort((short) ((l + r) / 2));
            }
            out.flip();
            return out;
        }

        @Override public void close() throws IOException { in.close(); }
    }
}
