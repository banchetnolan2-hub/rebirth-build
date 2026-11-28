package rebirth.trade.net;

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
import rebirth.trade.RebirthTrade;
import rebirth.trade.server.TradeServer;

import java.util.Optional;
import java.util.function.Supplier;

/** Reseau REBIRTH TRADE : 2 paquets generiques. */
public final class TNet {
    private static final String VERSION = "1";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(RebirthTrade.MODID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    private TNet() {}

    public static void register() {
        int id = 0;
        CH.registerMessage(id++, Sync.class, Sync::encode, Sync::decode, Sync::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(id++, Act.class, Act::encode, Act::decode, Act::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    public static void to(ServerPlayer p, Object msg) {
        try { CH.send(PacketDistributor.PLAYER.with(() -> p), msg); } catch (RuntimeException ignored) {}
    }

    public static void server(Object msg) { CH.sendToServer(msg); }

    /** serveur -> client */
    public record Sync(String kind, CompoundTag data) {
        static void encode(Sync m, FriendlyByteBuf b) { b.writeUtf(m.kind); b.writeNbt(m.data); }
        static Sync decode(FriendlyByteBuf b) { return new Sync(b.readUtf(64), b.readNbt()); }
        static void handle(Sync m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> rebirth.trade.client.TradeClient.onSync(m.kind, m.data)));
            ctx.get().setPacketHandled(true);
        }
    }

    /** client -> serveur */
    public record Act(String action, CompoundTag args) {
        static void encode(Act m, FriendlyByteBuf b) { b.writeUtf(m.action); b.writeNbt(m.args); }
        static Act decode(FriendlyByteBuf b) { return new Act(b.readUtf(64), b.readNbt()); }
        static void handle(Act m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            ctx.get().enqueueWork(() -> { if (p != null) TradeServer.action(p, m.action, m.args == null ? new CompoundTag() : m.args); });
            ctx.get().setPacketHandled(true);
        }
    }
}
