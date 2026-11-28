package rebirth.plus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import rebirth.plus.RebirthPlus;

import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * Envoi des gros fichiers (photos HD, videos) au serveur, en morceaux de 28 Ko,
 * quelques morceaux par tick pour ne pas saturer la connexion.
 */
@Mod.EventBusSubscriber(modid = RebirthPlus.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class Blobs {
    private Blobs() {}

    private static final ArrayDeque<CompoundTag> QUEUE = new ArrayDeque<>();
    private static int sent, total;

    /** kind = photo / video2 ; thumb = miniature PNG */
    public static void send(String kind, byte[] data, byte[] thumb) {
        // paquets client -> serveur : 32 767 octets max -> morceaux de 24 Ko, la miniature voyage seule
        int part = 24_000, n = Math.max(1, (data.length + part - 1) / part);
        String key = Long.toString(System.nanoTime(), 36);
        CompoundTag th = new CompoundTag();
        th.putString("k", key); th.putByteArray("thumb", thumb); th.putString("kind", "thumb");
        QUEUE.add(th);
        for (int i = 0; i < n; i++) {
            CompoundTag t = new CompoundTag();
            t.putString("k", key); t.putInt("i", i); t.putInt("n", n); t.putString("kind", kind);
            t.putByteArray("b", Arrays.copyOfRange(data, i * part, Math.min(data.length, (i + 1) * part)));
            QUEUE.add(t);
        }
        total += n + 1;
    }

    public static boolean busy() { return !QUEUE.isEmpty(); }
    public static float progress() { return total == 0 ? 1 : sent / (float) total; }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        if (Minecraft.getInstance().getConnection() == null) { QUEUE.clear(); sent = total = 0; return; }
        for (int k = 0; k < 4 && !QUEUE.isEmpty(); k++) { ClientHooks.action("blob_up", QUEUE.poll()); sent++; }
        if (QUEUE.isEmpty()) sent = total = 0;
    }
}
