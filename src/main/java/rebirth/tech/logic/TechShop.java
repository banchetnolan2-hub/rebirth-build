package rebirth.tech.logic;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import rebirth.tech.RebirthTech;
import rebirth.tech.Reg;
import rebirth.tech.compat.PlusBridge;
import rebirth.tech.data.TechData;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Boutique Tech : seulement des objets "techno", de la deco et des bonus REBIRTH+ (titres, cosmetiques).
 * Jamais de minerai, d'armure ni rien qui rende le joueur plus fort.
 */
public final class TechShop {
    private TechShop() {}

    /** item = objet donne (ou null) ; plus = "title:id" ou "cosmetic:id" pour REBIRTH+ */
    public record Offer(String id, String cat, String name, String desc, int price, Supplier<ItemStack> item, String plus) {
        public boolean isPlus() { return plus != null; }
        public String icon() { return item != null ? net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(item.get().getItem()).toString() : plus; }
    }

    public static final String[] CATS = {"Appareils", "Console", "Modules", "Énergie", "Déco", "REBIRTH+", "Jeux"};
    public static final Map<String, Offer> OFFERS = new LinkedHashMap<>();

    private static void o(String id, String cat, String name, String desc, int price, Supplier<ItemStack> item) {
        OFFERS.put(id, new Offer(id, cat, name, desc, price, item, null));
    }

    private static void p(String id, String name, String desc, int price, String plus) {
        OFFERS.put(id, new Offer(id, "REBIRTH+", name, desc, price, null, plus));
    }

    static {
        // v4 : tablette, PC, console et TV s'achetent en pieces dans l'appli Boutique du telephone (REBIRTH+)
        if (!RebirthTech.plus()) {
            o("tablet", "Appareils", "Tablette REBIRTH", "Tes applis pro partout avec toi", 30, () -> new ItemStack(Reg.TABLET.get()));
            o("computer", "Appareils", "PC REBIRTH", "Un poste de travail à poser chez toi", 60, () -> new ItemStack(Reg.COMPUTER.get()));
            o("console", "Console", "Console de jeux", "Pour jouer à plusieurs (avec une TV)", 80, () -> new ItemStack(Reg.CONSOLE.get()));
            o("tv", "Console", "Bloc TV", "Colle-les pour faire un écran géant", 20, () -> new ItemStack(Reg.TV.get()));
        }
        o("manette", "Console", "Manette", "Clic droit sur la console : une place de plus (4 max)", RebirthTech.plus() ? 150 : 20, () -> new ItemStack(Reg.GAMEPAD.get()));
        // cartouches et jeux du PC : en pieces (100 a 400) avec REBIRTH+
        for (var g : rebirth.tech.games.GameInfo.ALL.values()) {
            if (g.multi()) o("cart_" + g.id(), "Console", "Cartouche " + g.name(), g.desc(), coinPrice(g.price(), 200), () -> rebirth.tech.item.CartridgeItem.of(g.id()));
            else OFFERS.put("game_" + g.id(), new Offer("game_" + g.id(), "Jeux", g.name(), g.desc(), coinPrice(g.price(), 0), null, "game:" + g.id()));
        }
        o("speed_module", "Modules", "Module de vitesse", "Une machine va plus vite", 40, () -> new ItemStack(Reg.SPEED_MODULE.get()));
        o("efficiency_module", "Modules", "Module d'efficacité", "Une machine consomme moins", 40, () -> new ItemStack(Reg.EFFICIENCY_MODULE.get()));
        o("yield_module", "Modules", "Module de rendement", "Parfois un produit en plus", 80, () -> new ItemStack(Reg.YIELD_MODULE.get()));
        o("link_card", "Modules", "Carte de liaison", "Relie deux téléporteurs", 15, () -> new ItemStack(Reg.LINK_CARD.get()));
        o("soul_trap", "Modules", "Piège à âme", "Capture l'âme d'un monstre", 25, () -> new ItemStack(Reg.SOUL_TRAP.get()));
        o("fusion_cell", "Énergie", "Cellule de fusion", "Carburant du réacteur à fusion", 20, () -> new ItemStack(Reg.FUSION_CELL.get()));
        o("antimatter_cell", "Énergie", "Cellule d'antimatière", "Carburant du réacteur ultime", 150, () -> new ItemStack(Reg.ANTIMATTER_CELL.get()));
        o("neon_cyan", "Déco", "Néon cyan × 8", "Bloc lumineux décoratif", 6, () -> new ItemStack(Reg.NEON.get("cyan").get(), 8));
        o("neon_pink", "Déco", "Néon rose × 8", "Bloc lumineux décoratif", 6, () -> new ItemStack(Reg.NEON.get("pink").get(), 8));
        o("neon_lime", "Déco", "Néon vert × 8", "Bloc lumineux décoratif", 6, () -> new ItemStack(Reg.NEON.get("lime").get(), 8));
        o("neon_amber", "Déco", "Néon ambre × 8", "Bloc lumineux décoratif", 6, () -> new ItemStack(Reg.NEON.get("amber").get(), 8));
        p("title_ingenieur", "Titre « Ingénieur »", "Titre REBIRTH+ à afficher", 150, "title:ingenieur");
        p("title_magnat", "Titre « Magnat de l'énergie »", "Titre REBIRTH+ prestigieux", 500, "title:magnat");
        p("aura_circuit", "Aura électrique", "Cosmétique REBIRTH+ (aura)", 300, "cosmetic:aura_circuit");
        p("trail_neon", "Traînée néon", "Cosmétique REBIRTH+ (traînée)", 250, "cosmetic:trail_neon");
        p("cos_chantier", "Casque de chantier", "Chapeau 3D pour les ingénieurs", 120, "cosmetic:hat_chantier");
        p("cos_cube", "Compagnon cube néon", "Un petit cube lumineux qui te suit", 200, "cosmetic:pet_cube");
    }

    /** prix en pieces (REBIRTH+) d'un jeu : 100 a 400 selon son ancien prix en tech coins ; fixe > 0 = prix fixe */
    static int coinPrice(int tech, int fixed) {
        if (!RebirthTech.plus()) return tech;
        if (fixed > 0) return fixed;
        return Math.max(100, Math.min(400, Math.round(tech * 3.4f / 50f) * 50));
    }

    /** vrai si l'offre se paie en pieces REBIRTH+ (jeux et cartouches) */
    public static boolean inCoins(Offer o) {
        return RebirthTech.plus() && (o.cat().equals("Jeux") || o.id().startsWith("cart_") || o.id().equals("manette"));
    }

    /** etat d'une offre pour un joueur : 0 achetable, 1 deja possede, 2 indisponible (REBIRTH+ absent) */
    public static int state(ServerPlayer sp, Offer o) {
        if (!o.isPlus()) return 0;
        if (o.plus().startsWith("game:")) return TechData.get().of(sp.getUUID()).bought.contains(o.id()) ? 1 : 0;
        if (!RebirthTech.plus()) return 2;
        return PlusBridge.owns(sp, o.plus()) ? 1 : 0;
    }

    public static String buy(ServerPlayer sp, String id) {
        Offer o = OFFERS.get(id);
        if (o == null) return "Article introuvable";
        if (rebirth.tech.compat.PlusBridge.setting("shop_tech", 1) == 0) return "La Boutique Tech est fermée pour l'instant (admin)";
        int st = state(sp, o);
        if (st == 1) return "Tu l'as déjà";
        if (st == 2) return "Nécessite REBIRTH+";
        TechData data = TechData.get();
        TechData.P p = data.of(sp.getUUID());
        if (inCoins(o)) {
            if (!PlusBridge.spendCoins(sp, o.price(), "Achat : " + o.name())) return "Pas assez de pièces (" + PlusBridge.coins(sp) + " / " + o.price() + ")";
        } else {
            if (p.coins < o.price()) return "Pas assez de tech coins (" + p.coins + " / " + o.price() + ")";
            p.coins -= o.price();
        }
        p.bought.add(o.id());
        p.osDirty = true;
        data.setDirty();
        if (o.plus() != null && o.plus().startsWith("game:")) { /* jeu du PC : il suffit de l'avoir dans "bought" */ }
        else if (o.isPlus()) PlusBridge.grant(sp, o.plus());
        else {
            ItemStack s = o.item().get();
            if (!sp.getInventory().add(s)) sp.drop(s, false);
        }
        sp.displayClientMessage(Component.literal("✔ Acheté : " + o.name() + "  (-" + o.price() + (inCoins(o) ? " ◎)" : " ✦)")).withStyle(ChatFormatting.GREEN), true);
        return null;
    }
}
