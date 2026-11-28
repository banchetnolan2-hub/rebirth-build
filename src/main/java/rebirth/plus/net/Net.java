package rebirth.plus.net;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import rebirth.plus.RebirthPlus;
import rebirth.plus.server.Actions;

import java.util.Optional;
import java.util.function.Supplier;

/** Reseau REBIRTH+ : 4 paquets generiques. */
public final class Net {
    private static final String VERSION = "1";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(RebirthPlus.MODID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    private Net() {}

    public static void register() {
        int id = 0;
        CH.registerMessage(id++, Sync.class, Sync::encode, Sync::decode, Sync::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(id++, Notify.class, Notify::encode, Notify::decode, Notify::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(id++, Chunk.class, Chunk::encode, Chunk::decode, Chunk::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(id++, Action.class, Action::encode, Action::decode, Action::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    public static void to(ServerPlayer p, Object msg) {
        // joueur sans vraie connexion (faux joueur des tests, bots d'autres mods) : on ne lui envoie rien
        try { CH.send(PacketDistributor.PLAYER.with(() -> p), msg); } catch (RuntimeException ignored) {}
    }
    public static void all(Object msg) {
        if (rebirth.plus.server.Logic.server() == null) return;
        for (ServerPlayer p : rebirth.plus.server.Logic.server().getPlayerList().getPlayers()) to(p, msg);
    }
    public static void server(Object msg) { CH.sendToServer(msg); }

    // ------------------------------------------------------------------ serveur -> client : donnees
    public record Sync(String kind, CompoundTag data) {
        static void encode(Sync m, FriendlyByteBuf b) { b.writeUtf(m.kind); b.writeNbt(m.data); }
        static Sync decode(FriendlyByteBuf b) { return new Sync(b.readUtf(64), b.readNbt()); }
        static void handle(Sync m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> rebirth.plus.client.ClientState.onSync(m.kind, m.data)));
            ctx.get().setPacketHandled(true);
        }
    }

    // ------------------------------------------------------------------ serveur -> client : notification
    public record Notify(String style, String title, String sub, int color, String icon) {
        static void encode(Notify m, FriendlyByteBuf b) { b.writeUtf(m.style); b.writeUtf(m.title); b.writeUtf(m.sub); b.writeInt(m.color); b.writeUtf(m.icon); }
        static Notify decode(FriendlyByteBuf b) { return new Notify(b.readUtf(32), b.readUtf(256), b.readUtf(512), b.readInt(), b.readUtf(16)); }
        static void handle(Notify m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> rebirth.plus.client.Toasts.push(m.style, m.title, m.sub, m.color, m.icon)));
            ctx.get().setPacketHandled(true);
        }
    }

    // ------------------------------------------------------------------ serveur -> client : morceau de musique (radio)
    public record Chunk(String track, int index, int total, byte[] bytes) {
        static void encode(Chunk m, FriendlyByteBuf b) { b.writeUtf(m.track); b.writeVarInt(m.index); b.writeVarInt(m.total); b.writeByteArray(m.bytes); }
        static Chunk decode(FriendlyByteBuf b) { return new Chunk(b.readUtf(256), b.readVarInt(), b.readVarInt(), b.readByteArray(40000)); }
        static void handle(Chunk m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> rebirth.plus.client.Radio.onChunk(m.track, m.index, m.total, m.bytes)));
            ctx.get().setPacketHandled(true);
        }
    }

    // ------------------------------------------------------------------ client -> serveur : action du telephone
    public record Action(String action, CompoundTag args) {
        static void encode(Action m, FriendlyByteBuf b) { b.writeUtf(m.action); b.writeNbt(m.args); }
        static Action decode(FriendlyByteBuf b) { return new Action(b.readUtf(64), b.readNbt()); }
        static void handle(Action m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            ctx.get().enqueueWork(() -> { if (p != null) Actions.handle(p, m.action, m.args == null ? new CompoundTag() : m.args); });
            ctx.get().setPacketHandled(true);
        }
    }
}
