package rebirth.tech.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundSource;
import rebirth.tech.MachineType;
import rebirth.tech.be.MachineBE;
import rebirth.tech.net.TNet;

import java.lang.reflect.Method;
import java.net.URI;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * v9 : la sono joue la musique avec WaterMedia (le meme lecteur que WaterFrames), par reflexion.
 * Chaque joueur entend les sonos proches, plus ou moins fort selon la distance. Sans WaterMedia : rien ne se passe.
 */
public final class SoundClient {
    private SoundClient() {}

    private static final class E {
        BlockPos pos;
        String url = "";
        int index = -1;
        long start;
        boolean playing, self = true;
        int volume = 80, radius = 32;
        Object player;
        String curUrl;
        long curStart;
        boolean seeked, endSent;
    }

    private static final Map<Long, E> ALL = new HashMap<>();
    private static Boolean ok;
    private static Class<?> cls;
    private static Method mStart, mStop, mRelease, mVol, mEnded, mPlaying, mSeek, mReady;

    private static boolean ready() {
        if (ok != null) return ok && apiReady();
        try {
            cls = Class.forName("org.watermedia.api.player.videolan.MusicPlayer");
            mStart = cls.getMethod("start", URI.class);
            mStop = cls.getMethod("stop");
            mRelease = cls.getMethod("release");
            mVol = cls.getMethod("setVolume", int.class);
            mEnded = cls.getMethod("isEnded");
            mPlaying = cls.getMethod("isPlaying");
            mSeek = cls.getMethod("seekTo", long.class);
            mReady = Class.forName("org.watermedia.api.player.PlayerAPI").getMethod("isReady");
            ok = true;
        } catch (Throwable t) {
            ok = false;
        }
        return ok && apiReady();
    }

    private static boolean apiReady() {
        try { return (boolean) mReady.invoke(null); } catch (Throwable t) { return false; }
    }

    /** appele quand une sono recoit ses donnees du serveur */
    public static void update(MachineBE be) {
        E e = ALL.computeIfAbsent(be.getBlockPos().asLong(), k -> new E());
        e.pos = be.getBlockPos();
        e.playing = be.playing && !be.urls.isEmpty();
        e.index = be.songIndex;
        e.url = be.urls.isEmpty() ? "" : be.urls.get(Math.min(be.songIndex, be.urls.size() - 1));
        e.start = be.songStart;
        e.self = be.clientSelfAudio;
        e.volume = be.volume;
        e.radius = be.clientRadius;
    }

    private static void release(E e) {
        if (e.player == null) return;
        Object p = e.player;
        e.player = null;
        try { mStop.invoke(p); } catch (Throwable ignored) {}
        try { mRelease.invoke(p); } catch (Throwable ignored) {}
    }

    public static void releaseAll() {
        for (E e : ALL.values()) release(e);
        ALL.clear();
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) { if (!ALL.isEmpty()) releaseAll(); return; }
        if (ALL.isEmpty()) return;
        boolean can = ready();
        for (Iterator<E> it = ALL.values().iterator(); it.hasNext(); ) {
            E e = it.next();
            if (!(mc.level.getBlockEntity(e.pos) instanceof MachineBE be) || be.type != MachineType.SOUND) { release(e); it.remove(); continue; }
            double d = Math.sqrt(mc.player.distanceToSqr(e.pos.getX() + 0.5, e.pos.getY() + 0.5, e.pos.getZ() + 0.5));
            boolean want = can && e.playing && e.self && d < e.radius && !e.url.isEmpty();
            if (!want) { release(e); continue; }
            try {
                if (e.player == null || !e.url.equals(e.curUrl) || e.start != e.curStart) {
                    release(e);
                    e.player = cls.getConstructor().newInstance();
                    mStart.invoke(e.player, new URI(e.url));
                    e.curUrl = e.url;
                    e.curStart = e.start;
                    e.seeked = false;
                    e.endSent = false;
                }
                float master = mc.options.getSoundSourceVolume(SoundSource.MASTER) * mc.options.getSoundSourceVolume(SoundSource.RECORDS);
                double fall = Math.max(0, 1 - d / e.radius);
                mVol.invoke(e.player, (int) Math.round(e.volume * fall * master));
                if (!e.seeked && (boolean) mPlaying.invoke(e.player)) {
                    e.seeked = true;
                    long off = (mc.level.getGameTime() - e.start) * 50L;
                    if (off > 3000) mSeek.invoke(e.player, off);
                }
                if (!e.endSent && (boolean) mEnded.invoke(e.player)) {
                    e.endSent = true;
                    CompoundTag t = new CompoundTag();
                    t.putInt("i", e.index);
                    TNet.server(new TNet.MachineCfg(e.pos, "ended", t));
                }
            } catch (Throwable t) {
                release(e);
                e.playing = false;
            }
        }
    }
}
