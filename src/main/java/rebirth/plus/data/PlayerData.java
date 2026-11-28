package rebirth.plus.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.*;

/** Toutes les donnees REBIRTH+ d'un joueur (sauvegardees dans le monde). */
public class PlayerData {
    public String name = "";
    public int xp = 0, level = 1;
    public long coins = 0, earned = 0;
    /** monnaies speciales : exploration et nature (les tech coins sont dans REBIRTH TECH) */
    public long explo = 0, nature = 0, exploEarned = 0, natureEarned = 0;
    /** donnees d'exploration et de nature (biomes, structures, balises, bestiaire, herbier, peche...) */
    public CompoundTag explore = new CompoundTag(), naturalist = new CompoundTag();
    public String title = "novice";
    public final Set<String> titles = new LinkedHashSet<>(List.of("novice"));
    public final Set<String> owned = new LinkedHashSet<>();
    public String aura = "", trail = "", wings = "", hat = "", pet = "", effect = "";
    public int kills = 0, mined = 0, playMinutes = 0, eventsDone = 0, messagesSent = 0;
    public int playSeconds = 0;
    public boolean share = false, gotPhone = false;
    public long lastDaily = -1;
    public int lastEvpts = -1, lastIsle = 0, lastDefi = -1;
    public final Set<String> knownTags = new HashSet<>();
    public final List<Msg> messages = new ArrayList<>();
    public final List<String> bank = new ArrayList<>();
    /** style de chaque appareil (phone, tablet, pc) */
    public final Map<String, CompoundTag> styles = new HashMap<>();
    /** metiers : tech/explo/nature -> total gagne ; "h" -> historique par jour (cle = jour, int[3]) ; "hours" -> heures jouees par metier */
    public CompoundTag jobs = new CompoundTag();
    /** v4.1 Garde-robe : objets portes par-dessus l'armure (head/chest/legs/feet -> ItemStack) */
    public CompoundTag wear = new CompoundTag();
    /** v7 : accueil, /manger, quetes, succes, passe de saison */
    public CompoundTag v7 = new CompoundTag();
    /** v5.1 : collection de cosmetiques debloques (ids d'objets) */
    public net.minecraft.nbt.ListTag cosm = new net.minecraft.nbt.ListTag();
    /** appli Notes : {x = texte, d = date} */
    public net.minecraft.nbt.ListTag notes = new net.minecraft.nbt.ListTag();

    public record Msg(String from, String to, String text, long time, boolean read) {
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("f", from); t.putString("t", to); t.putString("x", text); t.putLong("d", time); t.putBoolean("r", read);
            return t;
        }
        static Msg load(CompoundTag t) {
            return new Msg(t.getString("f"), t.getString("t"), t.getString("x"), t.getLong("d"), t.getBoolean("r"));
        }
    }

    public int unread() {
        int n = 0;
        for (Msg m : messages) if (!m.read() && !m.from().equalsIgnoreCase(name)) n++;
        return n;
    }

    public void addMessage(Msg m) {
        messages.add(m);
        while (messages.size() > 150) messages.remove(0);
    }

    public void addBank(String line) {
        bank.add(line);
        while (bank.size() > 30) bank.remove(0);
    }

    private static ListTag strings(Collection<String> c) {
        ListTag l = new ListTag();
        for (String s : c) l.add(StringTag.valueOf(s));
        return l;
    }

    private static void readStrings(CompoundTag t, String key, Collection<String> into) {
        for (Tag x : t.getList(key, Tag.TAG_STRING)) into.add(x.getAsString());
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("name", name); t.putInt("xp", xp); t.putInt("level", level);
        t.putLong("coins", coins); t.putLong("earned", earned); t.putString("title", title);
        t.putLong("explo", explo); t.putLong("nature", nature); t.putLong("exploEarned", exploEarned); t.putLong("natureEarned", natureEarned);
        t.put("explore", explore); t.put("naturalist", naturalist);
        t.put("titles", strings(titles)); t.put("owned", strings(owned)); t.put("tags", strings(knownTags));
        t.putString("aura", aura); t.putString("trail", trail); t.putString("wings", wings); t.putString("hat", hat); t.putString("pet", pet); t.putString("effect", effect);
        t.putInt("kills", kills); t.putInt("mined", mined); t.putInt("playMinutes", playMinutes); t.putInt("playSeconds", playSeconds);
        t.putInt("eventsDone", eventsDone); t.putInt("messagesSent", messagesSent);
        t.putBoolean("share", share); t.putBoolean("gotPhone", gotPhone); t.putLong("lastDaily", lastDaily);
        t.putInt("lastEvpts", lastEvpts); t.putInt("lastIsle", lastIsle); t.putInt("lastDefi", lastDefi);
        ListTag ms = new ListTag();
        for (Msg m : messages) ms.add(m.save());
        t.put("messages", ms);
        t.put("bank", strings(bank));
        CompoundTag st = new CompoundTag();
        styles.forEach(st::put);
        t.put("styles", st);
        t.put("jobs", jobs);
        t.put("wear", wear);
        t.put("v7", v7);
        t.put("cosm", cosm);
        t.put("notes", notes);
        return t;
    }

    public static PlayerData load(CompoundTag t) {
        PlayerData d = new PlayerData();
        d.name = t.getString("name"); d.xp = t.getInt("xp"); d.level = Math.max(1, t.getInt("level"));
        d.coins = t.getLong("coins"); d.earned = t.getLong("earned");
        d.explo = t.getLong("explo"); d.nature = t.getLong("nature"); d.exploEarned = t.getLong("exploEarned"); d.natureEarned = t.getLong("natureEarned");
        d.explore = t.getCompound("explore"); d.naturalist = t.getCompound("naturalist");
        d.title = t.contains("title") ? t.getString("title") : "novice";
        d.titles.clear(); readStrings(t, "titles", d.titles); d.titles.add("novice");
        readStrings(t, "owned", d.owned); readStrings(t, "tags", d.knownTags);
        d.aura = t.getString("aura"); d.trail = t.getString("trail"); d.wings = t.getString("wings"); d.hat = t.getString("hat"); d.pet = t.getString("pet"); d.effect = t.getString("effect");
        d.kills = t.getInt("kills"); d.mined = t.getInt("mined"); d.playMinutes = t.getInt("playMinutes"); d.playSeconds = t.getInt("playSeconds");
        d.eventsDone = t.getInt("eventsDone"); d.messagesSent = t.getInt("messagesSent");
        d.share = t.getBoolean("share"); d.gotPhone = t.getBoolean("gotPhone");
        d.lastDaily = t.contains("lastDaily") ? t.getLong("lastDaily") : -1;
        d.lastEvpts = t.contains("lastEvpts") ? t.getInt("lastEvpts") : -1;
        d.lastIsle = t.getInt("lastIsle");
        d.lastDefi = t.contains("lastDefi") ? t.getInt("lastDefi") : -1;
        for (Tag x : t.getList("messages", Tag.TAG_COMPOUND)) d.messages.add(Msg.load((CompoundTag) x));
        readStrings(t, "bank", d.bank);
        d.jobs = t.getCompound("jobs");
        d.wear = t.getCompound("wear");
        d.v7 = t.getCompound("v7");
        d.cosm = t.getList("cosm", 8);
        d.notes = t.getList("notes", 10);
        CompoundTag st = t.getCompound("styles");
        for (String k : st.getAllKeys()) d.styles.put(k, st.getCompound(k));
        return d;
    }
}
