package rebirth.plus.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import rebirth.plus.RebirthPlus;

import java.util.*;

/**
 * Carte du joueur : seulement les chunks qu'il a deja vus (memorises sur le serveur), deplacable et zoomable.
 * Chaque chunk = 16x16 couleurs de carte (comme les cartes vanilla).
 */
public final class MapTex {
    public static final int SIZE = 256;
    public static final ResourceLocation ID = RebirthPlus.rl("phone_map");
    private static DynamicTexture tex;
    /** centre de la vue (monde) et echelle (blocs par pixel) */
    public static double viewX, viewZ;
    public static int scale = 2;
    /** la vue suit le joueur tant qu'on ne l'a pas deplacee */
    public static boolean follow = true;
    private static long last = 0;
    private static String loadedDim = "";
    /** chunks connus de la dimension courante */
    private static final Map<Long, byte[]> CHUNKS = new HashMap<>();
    private static final Set<Long> TO_SEND = new LinkedHashSet<>();
    private static int scanTick = 0, sendTick = 0, errors = 0;
    private static boolean requested = false;

    private MapTex() {}

    // ------------------------------------------------------------------ memoire des chunks vus
    /** appele a chaque tick client : releve les chunks autour du joueur et les envoie au serveur */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) { CHUNKS.clear(); TO_SEND.clear(); loadedDim = ""; requested = false; return; }
        String dim = mc.level.dimension().location().toString();
        if (!dim.equals(loadedDim)) {
            loadedDim = dim; CHUNKS.clear(); TO_SEND.clear(); requested = false;
        }
        if (!requested) {
            requested = true;
            CompoundTag t = new CompoundTag();
            t.putString("d", dim);
            ClientHooks.action("map_get", t);
        }
        if (++scanTick % 10 == 0) scan(mc, scanTick % 200 == 0);
        if (scanTick % 600 == 0) RebirthPlus.LOG.info("[REBIRTH+] carte : " + CHUNKS.size() + " chunks connus (" + dim + ")");
        if (++sendTick % 100 == 0 && !TO_SEND.isEmpty()) {
            CompoundTag t = new CompoundTag();
            t.putString("d", dim);
            ListTag l = new ListTag();
            Iterator<Long> it = TO_SEND.iterator();
            while (it.hasNext() && l.size() < 48) {
                long k = it.next();
                it.remove();
                byte[] px = CHUNKS.get(k);
                if (px == null) continue;
                CompoundTag c = new CompoundTag();
                c.putLong("k", k); c.putByteArray("p", px);
                l.add(c);
            }
            t.put("c", l);
            ClientHooks.action("map_up", t);
        }
    }

    /** releve les chunks charges autour du joueur (appele par le tick ET a l'ouverture de la carte) */
    static void scan(Minecraft mc, boolean refresh) {
        if (mc.player == null || mc.level == null) return;

            ChunkPos c = mc.player.chunkPosition();
            int r = 3;
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                int x = c.x + dx, z = c.z + dz;
                net.minecraft.world.level.chunk.LevelChunk lc = mc.level.getChunkSource().getChunk(x, z, false);
                if (lc == null || lc instanceof net.minecraft.world.level.chunk.EmptyLevelChunk) continue;
                long k = ChunkPos.asLong(x, z);
                // les chunks proches sont recalcules de temps en temps (constructions), les autres une seule fois
                if (CHUNKS.containsKey(k) && (Math.abs(dx) > 1 || Math.abs(dz) > 1 || !refresh)) continue;
                byte[] px;
                try { px = compute(mc.level, x, z); } catch (Exception ex) {
                    if (errors++ < 3) RebirthPlus.LOG.error("[REBIRTH+] carte : chunk " + x + " " + z + " illisible", ex);
                    continue;
                }
                byte[] old = CHUNKS.get(k);
                if (old == null || !Arrays.equals(old, px)) { CHUNKS.put(k, px); TO_SEND.add(k); }
            }
            }

    /** couleurs de carte d'un chunk (id de couleur * 4 + luminosite, comme les cartes vanilla) */
    private static byte[] compute(ClientLevel lvl, int cx, int cz) {
        byte[] out = new byte[256];
        boolean ceiling = lvl.dimensionType().hasCeiling();
        Minecraft mc = Minecraft.getInstance();
        int py = mc.player == null ? 64 : mc.player.getBlockY();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) {
            int prev = Integer.MIN_VALUE;
            for (int z = -1; z < 16; z++) {
                int wx = (cx << 4) + x, wz = (cz << 4) + z;
                int h;
                if (ceiling) {
                    h = py;
                    while (h > lvl.getMinBuildHeight() && lvl.getBlockState(pos.set(wx, h, wz)).isAir()) h--;
                } else h = lvl.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz) - 1;
                if (z < 0) { prev = h; continue; }
                BlockState st = lvl.getBlockState(pos.set(wx, h, wz));
                MapColor mcol = st.getMapColor(lvl, pos);
                int b = prev == Integer.MIN_VALUE ? 1 : h > prev ? 2 : h < prev ? 0 : 1;
                // l'eau : plus sombre quand elle est profonde
                if (mcol == MapColor.WATER) {
                    int depth = 0;
                    while (depth < 10 && lvl.getBlockState(pos.set(wx, h - depth - 1, wz)).getFluidState().isSource()) depth++;
                    b = depth > 6 ? 0 : depth > 2 ? 1 : 2;
                }
                out[z * 16 + x] = (byte) (mcol == MapColor.NONE ? 0 : mcol.id * 4 + b);
                prev = h;
            }
        }
        return out;
    }

    /** morceau de carte recu du serveur */
    public static void receive(CompoundTag t) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !t.getString("d").equals(mc.level.dimension().location().toString())) return;
        for (Tag x : t.getList("c", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            CHUNKS.putIfAbsent(c.getLong("k"), c.getByteArray("p"));
        }
        last = 0;
    }

    public static int known() { return CHUNKS.size(); }

    // ------------------------------------------------------------------ rendu
    public static void update(boolean force) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        long now = System.currentTimeMillis();
        if (follow) { viewX = mc.player.getX(); viewZ = mc.player.getZ(); }
        if (!force && now - last < 500) return;
        last = now;
        scan(mc, false); // au cas ou le tick client n'aurait encore rien releve
        if (tex == null) {
            tex = new DynamicTexture(SIZE, SIZE, true);
            mc.getTextureManager().register(ID, tex);
        }
        scale = Math.max(1, Settings.mapScale);
        NativeImage img = tex.getPixels();
        if (img == null) return;
        int ox = (int) Math.floor(viewX), oz = (int) Math.floor(viewZ);
        for (int pz = 0; pz < SIZE; pz++) {
            for (int px = 0; px < SIZE; px++) {
                int wx = ox + (px - SIZE / 2) * scale, wz = oz + (pz - SIZE / 2) * scale;
                byte[] ch = CHUNKS.get(ChunkPos.asLong(wx >> 4, wz >> 4));
                int color;
                if (ch == null) {
                    // brouillard : zone jamais vue
                    color = ((wx >> 3) + (wz >> 3) & 1) == 0 ? 0xFF15121C : 0xFF1A1622;
                } else {
                    int v = ch[(wz & 15) * 16 + (wx & 15)] & 0xFF;
                    color = v == 0 ? 0xFF1A1420 : MapColor.getColorFromPackedId(v);
                }
                img.setPixelRGBA(px, pz, color);
            }
        }
        tex.upload();
    }

    /** decalage de la vue (en pixels de carte) */
    public static void pan(double dpx, double dpz) {
        follow = false;
        viewX -= dpx * scale;
        viewZ -= dpz * scale;
        last = 0;
    }

    public static void recenter() { follow = true; last = 0; }

    /** Position ecran (0..1) d'une coordonnee du monde, ou null si hors carte. */
    public static float[] toMap(double wx, double wz) {
        float u = (float) ((wx - Math.floor(viewX)) / scale + SIZE / 2.0) / SIZE;
        float v = (float) ((wz - Math.floor(viewZ)) / scale + SIZE / 2.0) / SIZE;
        if (u < 0 || v < 0 || u > 1 || v > 1) return null;
        return new float[]{u, v};
    }

    public static int[] toWorld(float u, float v) {
        return new int[]{(int) Math.floor(viewX) + Math.round((u * SIZE - SIZE / 2f) * scale), (int) Math.floor(viewZ) + Math.round((v * SIZE - SIZE / 2f) * scale)};
    }
}
