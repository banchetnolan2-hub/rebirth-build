package rebirth.plus.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import rebirth.plus.Catalog;
import rebirth.plus.RebirthPlus;
import rebirth.plus.data.PlayerData;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** /rbplus : commandes admin (op niveau 2), utilisables aussi dans les blocs de commande. */
public final class Commands {
    private Commands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(literal("rbbourse").requires(s -> s.hasPermission(2))
                .then(literal("info").executes(c -> {
                    StringBuilder b = new StringBuilder("[Bourse] ");
                    for (String cur : Wallet.CURRENCIES) b.append(Wallet.name(cur)).append(" : ").append(Bourse.fmt(Bourse.rate(cur))).append("  ");
                    b.append("frais ").append(Bourse.feePct()).append(" %  •  ");
                    b.append(Bourse.liveSec() == 0 ? "direct coupe" : "bouge toutes les " + Bourse.liveSec() + " s de " + Bourse.fmt(Bourse.livePct()) + " % max");
                    c.getSource().sendSuccess(() -> Component.literal(b.toString()), false);
                    return 1;
                }))
                .then(literal("tick").executes(c -> { Bourse.step(false); c.getSource().sendSuccess(() -> Component.literal("[Bourse] nouvelle cotation"), true); return 1; }))
                .then(literal("set").then(argument("cur", StringArgumentType.word()).then(argument("rate", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(Bourse.MIN, Bourse.MAX)).executes(c -> {
                    String cur = StringArgumentType.getString(c, "cur");
                    if (!java.util.Arrays.asList(Wallet.CURRENCIES).contains(cur)) { c.getSource().sendFailure(Component.literal("Monnaies : tech, explo, nature")); return 0; }
                    Bourse.setRate(cur, com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(c, "rate"));
                    Bourse.broadcast();
                    AdminLog.log(c.getSource().getTextName() + " fixe le cours " + cur + " a " + Bourse.fmt(Bourse.rate(cur)));
                    return 1;
                }))))
                .then(literal("vitesse").then(argument("secondes", IntegerArgumentType.integer(0, 3600)).executes(c -> {
                    int sec = IntegerArgumentType.getInteger(c, "secondes");
                    Bourse.setLive(sec, -1);
                    c.getSource().sendSuccess(() -> Component.literal(sec == 0 ? "[Bourse] cours en direct coupe (change seulement toutes les heures)" : "[Bourse] le cours bouge toutes les " + sec + " s"), true);
                    return 1;
                })))
                .then(literal("ampleur").then(argument("pourcent", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0, 10)).executes(c -> {
                    double pct = com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(c, "pourcent");
                    Bourse.setLive(-1, pct);
                    c.getSource().sendSuccess(() -> Component.literal("[Bourse] chaque mouvement : " + Bourse.fmt(Bourse.livePct()) + " % maximum"), true);
                    return 1;
                })))
                .then(literal("krach").then(argument("cur", StringArgumentType.word()).executes(c -> { Bourse.event(StringArgumentType.getString(c, "cur"), true); return 1; })))
                .then(literal("envolee").then(argument("cur", StringArgumentType.word()).executes(c -> { Bourse.event(StringArgumentType.getString(c, "cur"), false); return 1; }))));
        // v7 : un stack de pain par heure (l'admin peut couper depuis son telephone)
        d.register(literal("manger").executes(c -> c.getSource().getEntity() instanceof ServerPlayer sp ? Goals.manger(sp) : 0));
        d.register(literal("rbplus").requires(s -> s.hasPermission(2))
                .then(literal("phone").then(argument("targets", EntityArgument.players()).executes(c -> {
                    for (ServerPlayer p : EntityArgument.getPlayers(c, "targets")) {
                        ItemStack s = new ItemStack(RebirthPlus.PHONE.get());
                        if (!p.getInventory().add(s)) p.drop(s, false);
                    }
                    return 1;
                })))
                .then(literal("coins").then(argument("targets", EntityArgument.players()).then(argument("amount", IntegerArgumentType.integer()).executes(c -> {
                    int n = IntegerArgumentType.getInteger(c, "amount");
                    for (ServerPlayer p : EntityArgument.getPlayers(c, "targets")) {
                        Logic.addCoins(p, n, "Cadeau de l'admin");
                        Logic.notify(p, "toast", n >= 0 ? "Pièces reçues" : "Pièces retirées", Logic.coins(Math.abs(n)), 0xFFD34D, "◎");
                    }
                    c.getSource().sendSuccess(() -> Component.literal("[REBIRTH+] pièces modifiées"), true);
                    return 1;
                }))))
                .then(literal("xp").then(argument("targets", EntityArgument.players()).then(argument("amount", IntegerArgumentType.integer(1)).executes(c -> {
                    for (ServerPlayer p : EntityArgument.getPlayers(c, "targets")) Logic.addXp(p, IntegerArgumentType.getInteger(c, "amount"), "admin");
                    return 1;
                }))))
                .then(literal("title").then(argument("targets", EntityArgument.players()).then(argument("id", StringArgumentType.word()).executes(c -> {
                    String id = StringArgumentType.getString(c, "id");
                    Catalog.Title t = Catalog.TITLES.get(id);
                    if (t == null) { c.getSource().sendFailure(Component.literal("Titre inconnu. Titres : " + String.join(", ", Catalog.TITLES.keySet()))); return 0; }
                    for (ServerPlayer p : EntityArgument.getPlayers(c, "targets")) {
                        PlayerData pd = Logic.pd(p);
                        pd.titles.add(id);
                        Logic.dirty();
                        Logic.notify(p, "toast", "Nouveau titre débloqué", "« " + t.name() + " »", 0xC69BFF, "♔");
                        Logic.syncMe(p);
                    }
                    return 1;
                }))))
                .then(literal("notify").then(argument("targets", EntityArgument.players()).then(argument("title", StringArgumentType.string()).then(argument("text", StringArgumentType.greedyString()).executes(c -> {
                    for (ServerPlayer p : EntityArgument.getPlayers(c, "targets"))
                        Logic.notify(p, "big", StringArgumentType.getString(c, "title"), StringArgumentType.getString(c, "text"), 0xB98CFF, "✦");
                    return 1;
                })))))
                .then(literal("adminphone").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    ItemStack s = new ItemStack(RebirthPlus.ADMIN_PHONE.get());
                    if (!p.getInventory().add(s)) p.drop(s, false);
                    AdminLog.log(p.getGameProfile().getName() + " prend le téléphone admin");
                    return 1;
                }))
                .then(literal("radio").then(literal("reload").executes(c -> {
                    RadioServer.scan();
                    for (ServerPlayer p : Logic.server().getPlayerList().getPlayers()) RadioServer.sendList(p);
                    c.getSource().sendSuccess(() -> Component.literal("[REBIRTH+] radio : " + RadioServer.count() + " musique(s)"), true);
                    return 1;
                }))));
    }
}
