package rebirth.tech.net;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import rebirth.tech.RebirthTech;
import rebirth.tech.server.TechEvents;

import java.util.Optional;
import java.util.function.Supplier;

public final class TNet {
    private static final String V = "1";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(RebirthTech.rl("main"), () -> V, V::equals, V::equals);

    private TNet() {}

    public static void register() {
        CH.registerMessage(0, Sync.class, Sync::enc, Sync::dec, Sync::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(1, Req.class, Req::enc, Req::dec, Req::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(2, TermSync.class, TermSync::enc, TermSync::dec, TermSync::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(3, TermAction.class, TermAction::enc, TermAction::dec, TermAction::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(5, OsAction.class, OsAction::enc, OsAction::dec, OsAction::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(6, OsSync.class, OsSync::enc, OsSync::dec, OsSync::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(7, ConsoleState.class, ConsoleState::enc, ConsoleState::dec, ConsoleState::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(8, ConsoleOpen.class, ConsoleOpen::enc, ConsoleOpen::dec, ConsoleOpen::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(9, ConsoleAction.class, ConsoleAction::enc, ConsoleAction::dec, ConsoleAction::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(10, MachineCfg.class, MachineCfg::enc, MachineCfg::dec, MachineCfg::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    public static void to(ServerPlayer p, Object m) { CH.send(PacketDistributor.PLAYER.with(() -> p), m); }

    public static void server(Object m) { CH.sendToServer(m); }

    /** serveur -> client : etat de la recherche */
    public record Sync(CompoundTag tag) {
        static void enc(Sync m, FriendlyByteBuf b) { b.writeNbt(m.tag); }
        static Sync dec(FriendlyByteBuf b) { return new Sync(b.readNbt()); }
        static void handle(Sync m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> rebirth.tech.client.ClientResearch.onSync(m.tag)));
            c.get().setPacketHandled(true);
        }
    }

    /** client -> serveur : "" = demander la synchro, sinon id de la recherche a debloquer */
    public record Req(String id) {
        static void enc(Req m, FriendlyByteBuf b) { b.writeUtf(m.id); }
        static Req dec(FriendlyByteBuf b) { return new Req(b.readUtf(64)); }
        static void handle(Req m, Supplier<NetworkEvent.Context> c) {
            ServerPlayer p = c.get().getSender();
            c.get().enqueueWork(() -> { if (p != null) TechEvents.request(p, m.id); });
            c.get().setPacketHandled(true);
        }
    }

    /** serveur -> client : contenu du reseau de stockage */
    public record TermSync(CompoundTag tag) {
        static void enc(TermSync m, FriendlyByteBuf b) { b.writeNbt(m.tag); }
        static TermSync dec(FriendlyByteBuf b) { return new TermSync(b.readNbt()); }
        static void handle(TermSync m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> rebirth.tech.client.TerminalScreen.onSync(m.tag)));
            c.get().setPacketHandled(true);
        }
    }

    /** client -> serveur : action dans le terminal */
    public record TermAction(int mode, net.minecraft.world.item.ItemStack proto) {
        static void enc(TermAction m, FriendlyByteBuf b) { b.writeVarInt(m.mode); b.writeItem(m.proto); }
        static TermAction dec(FriendlyByteBuf b) { return new TermAction(b.readVarInt(), b.readItem()); }
        static void handle(TermAction m, Supplier<NetworkEvent.Context> c) {
            ServerPlayer p = c.get().getSender();
            c.get().enqueueWork(() -> { if (p != null && p.containerMenu instanceof rebirth.tech.menu.TerminalMenu t) t.action(p, m.mode, m.proto); });
            c.get().setPacketHandled(true);
        }
    }

    /** client -> serveur : action dans la tablette / le PC */
    public record OsAction(String action, CompoundTag args) {
        static void enc(OsAction m, FriendlyByteBuf b) { b.writeUtf(m.action); b.writeNbt(m.args); }
        static OsAction dec(FriendlyByteBuf b) { return new OsAction(b.readUtf(32), b.readNbt()); }
        static void handle(OsAction m, Supplier<NetworkEvent.Context> c) {
            ServerPlayer p = c.get().getSender();
            c.get().enqueueWork(() -> { if (p != null) rebirth.tech.server.OsServer.action(p, m.action, m.args == null ? new CompoundTag() : m.args); });
            c.get().setPacketHandled(true);
        }
    }

    /** serveur -> client : donnees des applis de la tablette / du PC */
    public record OsSync(CompoundTag tag) {
        static void enc(OsSync m, FriendlyByteBuf b) { b.writeNbt(m.tag); }
        static OsSync dec(FriendlyByteBuf b) { return new OsSync(b.readNbt()); }
        static void handle(OsSync m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> rebirth.tech.client.os.OsClient.onSync(m.tag)));
            c.get().setPacketHandled(true);
        }
    }

    /** serveur -> client : etat d'une console (salon ou partie) */
    public record ConsoleState(net.minecraft.core.BlockPos pos, CompoundTag tag) {
        static void enc(ConsoleState m, FriendlyByteBuf b) { b.writeBlockPos(m.pos); b.writeNbt(m.tag); }
        static ConsoleState dec(FriendlyByteBuf b) { return new ConsoleState(b.readBlockPos(), b.readNbt()); }
        static void handle(ConsoleState m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> rebirth.tech.client.games.ClientConsole.onState(m.pos, m.tag)));
            c.get().setPacketHandled(true);
        }
    }

    /** serveur -> client : ouvrir l'ecran de la console */
    public record ConsoleOpen(net.minecraft.core.BlockPos pos) {
        static void enc(ConsoleOpen m, FriendlyByteBuf b) { b.writeBlockPos(m.pos); }
        static ConsoleOpen dec(FriendlyByteBuf b) { return new ConsoleOpen(b.readBlockPos()); }
        static void handle(ConsoleOpen m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> rebirth.tech.client.games.ClientConsole.open(m.pos)));
            c.get().setPacketHandled(true);
        }
    }

    /** client -> serveur : action dans le salon ou la partie */
    public record ConsoleAction(net.minecraft.core.BlockPos pos, String action, CompoundTag args) {
        static void enc(ConsoleAction m, FriendlyByteBuf b) { b.writeBlockPos(m.pos); b.writeUtf(m.action); b.writeNbt(m.args); }
        static ConsoleAction dec(FriendlyByteBuf b) { return new ConsoleAction(b.readBlockPos(), b.readUtf(32), b.readNbt()); }
        static void handle(ConsoleAction m, Supplier<NetworkEvent.Context> c) {
            ServerPlayer p = c.get().getSender();
            c.get().enqueueWork(() -> { if (p != null) rebirth.tech.games.ConsoleManager.action(p, m.pos, m.action, m.args == null ? new CompoundTag() : m.args); });
            c.get().setPacketHandled(true);
        }
    }

    /** v9 : client -> serveur : bouton d'une machine (sono, lance-feux, distributeur) */
    public record MachineCfg(net.minecraft.core.BlockPos pos, String action, CompoundTag args) {
        static void enc(MachineCfg m, FriendlyByteBuf b) { b.writeBlockPos(m.pos); b.writeUtf(m.action); b.writeNbt(m.args); }
        static MachineCfg dec(FriendlyByteBuf b) { return new MachineCfg(b.readBlockPos(), b.readUtf(32), b.readNbt()); }
        static void handle(MachineCfg m, Supplier<NetworkEvent.Context> c) {
            ServerPlayer p = c.get().getSender();
            c.get().enqueueWork(() -> {
                if (p == null || p.distanceToSqr(m.pos.getX() + 0.5, m.pos.getY() + 0.5, m.pos.getZ() + 0.5) > (m.action.equals("ended") ? 4900 : 100)) return;
                if (p.level().getBlockEntity(m.pos) instanceof rebirth.tech.be.MachineBE be) be.config(p, m.action, m.args == null ? new CompoundTag() : m.args);
            });
            c.get().setPacketHandled(true);
        }
    }
}
