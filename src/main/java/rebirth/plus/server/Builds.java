package rebirth.plus.server;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Constructions de l'exploration, dessinees bloc par bloc : tours flottantes et lieux legendaires. */
public final class Builds {
    private Builds() {}

    private static final int FLAGS = 2 | 16;

    private static void set(ServerLevel l, BlockPos p, BlockState s) {
        if (l.isOutsideBuildHeight(p)) return;
        l.setBlock(p, s, FLAGS);
    }

    private static void set(ServerLevel l, int x, int y, int z, Block b) { set(l, new BlockPos(x, y, z), b.defaultBlockState()); }

    // ================================================================== tour flottante
    public record Tower(BlockPos center, BlockPos chest, int top) {}

    /**
     * Ile flottante (rayon 15) + tour de 5 etages (9x9) : parcours le long des murs, un generateur de monstres
     * gardiens par etage, le coffre au sommet. Renvoie la position du coffre.
     */
    public static Tower tower(ServerLevel l, BlockPos c, long seed) {
        RandomSource r = RandomSource.create(seed);
        int cx = c.getX(), cy = c.getY(), cz = c.getZ();
        // ile : disque qui s'affine vers le bas
        for (int dy = 0; dy >= -10; dy--) {
            double rad = 15 + dy * 1.25 + (dy == 0 ? 0 : r.nextDouble());
            for (int dx = -16; dx <= 16; dx++) for (int dz = -16; dz <= 16; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz) + r.nextDouble() * 0.8;
                if (d > rad) continue;
                Block b = dy == 0 ? Blocks.GRASS_BLOCK : dy > -3 ? Blocks.DIRT : (r.nextInt(12) == 0 ? Blocks.AMETHYST_BLOCK : Blocks.STONE);
                set(l, cx + dx, cy + dy, cz + dz, b);
            }
        }
        // cristaux lumineux sous l'ile
        for (int i = 0; i < 6; i++) set(l, cx + r.nextInt(9) - 4, cy - 11 - r.nextInt(2), cz + r.nextInt(9) - 4, Blocks.SHROOMLIGHT);
        // tour
        int floors = 5, fh = 7, half = 4;
        int base = cy + 1;
        for (int f = 0; f < floors; f++) {
            int y0 = base + f * fh;
            for (int dy = 0; dy < fh; dy++) for (int dx = -half; dx <= half; dx++) for (int dz = -half; dz <= half; dz++) {
                boolean wall = Math.abs(dx) == half || Math.abs(dz) == half;
                boolean floor = dy == 0;
                BlockPos p = new BlockPos(cx + dx, y0 + dy, cz + dz);
                if (floor) {
                    // trou dans le plancher (sauf rez-de-chaussee) pour monter
                    boolean hole = f > 0 && dx >= half - 2 && dx <= half - 1 && dz >= -1 && dz <= 0;
                    set(l, p, hole ? Blocks.AIR.defaultBlockState() : (f % 2 == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_TILES).defaultBlockState());
                } else if (wall) {
                    boolean window = dy == 3 && (dx == 0 || dz == 0);
                    boolean door = f == 0 && dz == -half && Math.abs(dx) <= 1 && dy <= 3;
                    BlockState s = door ? Blocks.AIR.defaultBlockState() : window ? Blocks.PURPLE_STAINED_GLASS_PANE.defaultBlockState()
                            : (dy == fh - 1 ? Blocks.CHISELED_DEEPSLATE : Blocks.DEEPSLATE_BRICKS).defaultBlockState();
                    set(l, p, s);
                } else set(l, p, Blocks.AIR.defaultBlockState());
            }
            // parcours : marches qui tournent le long des murs jusqu'au trou du plafond
            int[][] steps = {{-3, 1, -3}, {-1, 2, -3}, {1, 3, -3}, {3, 4, -2}, {3, 5, 0}, {2, 6, -1}};
            for (int[] s : steps) {
                Block b = s[1] % 2 == 0 ? Blocks.AMETHYST_BLOCK : Blocks.PURPUR_BLOCK;
                set(l, cx + s[0], y0 + s[1], cz + s[2], b);
            }
            // lumiere
            set(l, cx, y0 + fh - 1, cz, Blocks.SHROOMLIGHT);
            // monstres gardiens (sauf le dernier etage)
            if (f < floors - 1) {
                BlockPos sp = new BlockPos(cx - 2, y0 + 1, cz + 2);
                set(l, sp, Blocks.SPAWNER.defaultBlockState());
                if (l.getBlockEntity(sp) instanceof SpawnerBlockEntity be) {
                    EntityType<?> t = switch (f) { case 0 -> EntityType.ZOMBIE; case 1 -> EntityType.SKELETON; case 2 -> EntityType.SPIDER; default -> EntityType.BLAZE; };
                    be.setEntityId(t, r);
                }
            }
        }
        // toit + coffre au sommet
        int top = base + floors * fh;
        for (int dx = -half; dx <= half; dx++) for (int dz = -half; dz <= half; dz++) {
            set(l, cx + dx, top, cz + dz, Blocks.DEEPSLATE_TILES);
            if (Math.abs(dx) == half || Math.abs(dz) == half) set(l, cx + dx, top + 1, cz + dz, (dx + dz) % 2 == 0 ? Blocks.DEEPSLATE_BRICK_WALL : Blocks.AIR);
        }
        BlockPos chest = new BlockPos(cx, top + 1, cz);
        set(l, chest, Blocks.CHEST.defaultBlockState());
        set(l, cx, top + 4, cz, Blocks.SEA_LANTERN);
        for (int i = 1; i <= 3; i++) set(l, cx + 3, top + i, cz + 3, i == 3 ? Blocks.SOUL_LANTERN : Blocks.DEEPSLATE_BRICK_WALL);
        // escalier exterieur d'arrivee (on monte jusqu'a l'ile avec des blocs flottants)
        return new Tower(c, chest, top);
    }

    /** remplit le coffre du sommet (deco et loisir, jamais d'equipement) */
    public static void fillTowerChest(ServerLevel l, BlockPos chest, long seed) {
        if (!(l.getBlockEntity(chest) instanceof ChestBlockEntity be)) return;
        RandomSource r = RandomSource.create(seed);
        net.minecraft.world.item.Item[] pool = {net.minecraft.world.item.Items.AMETHYST_SHARD, net.minecraft.world.item.Items.SEA_LANTERN, net.minecraft.world.item.Items.GLOW_BERRIES,
                net.minecraft.world.item.Items.PURPLE_BANNER, net.minecraft.world.item.Items.CANDLE, net.minecraft.world.item.Items.MUSIC_DISC_OTHERSIDE,
                net.minecraft.world.item.Items.FIREWORK_ROCKET, net.minecraft.world.item.Items.CAKE, net.minecraft.world.item.Items.SPYGLASS};
        for (int i = 0; i < 8; i++) {
            var it = pool[r.nextInt(pool.length)];
            be.setItem(r.nextInt(27), new net.minecraft.world.item.ItemStack(it, it.getMaxStackSize() > 1 ? 1 + r.nextInt(Math.min(8, it.getMaxStackSize())) : 1));
        }
        be.setChanged();
    }

    // ================================================================== lieux legendaires
    /** 0 arbre geant ancien, 1 cascade cachee / lac de cristal, 2 epave de vaisseau, 3 statue colossale */
    public static void legend(ServerLevel l, int type, BlockPos g, long seed) {
        switch (type) {
            case 0 -> tree(l, g, seed);
            case 1 -> lake(l, g, seed);
            case 2 -> wreck(l, g, seed);
            default -> statue(l, g, seed);
        }
    }

    private static void ball(ServerLevel l, int x, int y, int z, double rad, Block b, RandomSource r, boolean onlyAir) {
        int R = (int) Math.ceil(rad);
        for (int dx = -R; dx <= R; dx++) for (int dy = -R; dy <= R; dy++) for (int dz = -R; dz <= R; dz++) {
            if (dx * dx + dy * dy + dz * dz > rad * rad - r.nextDouble() * 2) continue;
            BlockPos p = new BlockPos(x + dx, y + dy, z + dz);
            if (onlyAir && !l.getBlockState(p).isAir()) continue;
            set(l, p, b.defaultBlockState());
        }
    }

    private static void tree(ServerLevel l, BlockPos g, long seed) {
        RandomSource r = RandomSource.create(seed);
        int x = g.getX(), y = g.getY(), z = g.getZ(), h = 36;
        // racines
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            for (int k = 3; k < 9; k++) set(l, x + (int) Math.round(Math.cos(a) * k), y - (k > 6 ? 1 : 0), z + (int) Math.round(Math.sin(a) * k), Blocks.DARK_OAK_WOOD);
        }
        // tronc 5x5 qui s'affine
        for (int dy = -2; dy < h; dy++) {
            int rad = dy < 12 ? 3 : dy < 24 ? 2 : 1;
            for (int dx = -rad; dx <= rad; dx++) for (int dz = -rad; dz <= rad; dz++)
                if (dx * dx + dz * dz <= rad * rad + 1) set(l, x + dx, y + dy, z + dz, Blocks.DARK_OAK_LOG);
        }
        // branches + feuillage
        for (int i = 0; i < 7; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            int by = y + 16 + r.nextInt(16), len = 6 + r.nextInt(6);
            int ex = x, ez = z, ey = by;
            for (int k = 1; k <= len; k++) {
                ex = x + (int) Math.round(Math.cos(a) * k); ez = z + (int) Math.round(Math.sin(a) * k); ey = by + k / 3;
                set(l, ex, ey, ez, Blocks.DARK_OAK_WOOD);
            }
            ball(l, ex, ey + 1, ez, 4.5 + r.nextDouble() * 1.5, Blocks.FLOWERING_AZALEA_LEAVES, r, true);
            set(l, ex, ey - 1, ez, Blocks.SHROOMLIGHT);
        }
        ball(l, x, y + h, z, 7.5, Blocks.AZALEA_LEAVES, r, true);
        ball(l, x, y + h + 3, z, 4.5, Blocks.FLOWERING_AZALEA_LEAVES, r, true);
        // lianes lumineuses
        for (int i = 0; i < 20; i++) {
            int vx = x + r.nextInt(17) - 8, vz = z + r.nextInt(17) - 8, vy = y + h - 6;
            for (int k = 0; k < 5 + r.nextInt(6); k++) {
                BlockPos p = new BlockPos(vx, vy - k, vz);
                if (!l.getBlockState(p).isAir()) continue;
                set(l, p, Blocks.CAVE_VINES.defaultBlockState().setValue(BlockStateProperties.BERRIES, r.nextBoolean()));
            }
        }
        // sol de mousse autour
        for (int dx = -10; dx <= 10; dx++) for (int dz = -10; dz <= 10; dz++) if (dx * dx + dz * dz < 100 && r.nextInt(3) > 0) {
            BlockPos p = l.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, new BlockPos(x + dx, 0, z + dz)).below();
            if (p.getY() > y - 6 && p.getY() < y + 3 && l.getBlockState(p).isSolidRender(l, p)) set(l, p, Blocks.MOSS_BLOCK.defaultBlockState());
        }
    }

    private static void lake(ServerLevel l, BlockPos g, long seed) {
        RandomSource r = RandomSource.create(seed);
        int x = g.getX(), y = g.getY(), z = g.getZ();
        // cratere + lac
        for (int dx = -14; dx <= 14; dx++) for (int dz = -14; dz <= 14; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > 14) continue;
            for (int dy = 0; dy <= 12; dy++) set(l, x + dx, y + dy, z + dz, Blocks.AIR);
            int depth = (int) Math.round((14 - d) / 3.5);
            for (int dy = -depth; dy < 0; dy++) set(l, x + dx, y + dy, z + dz, d < 12 ? Blocks.WATER : Blocks.CALCITE);
            set(l, x + dx, y - depth - 1, z + dz, r.nextInt(5) == 0 ? Blocks.AMETHYST_BLOCK : Blocks.SMOOTH_BASALT);
            if (d >= 12 && d <= 14) set(l, x + dx, y, z + dz, Blocks.MOSS_BLOCK);
        }
        // falaise + cascade
        for (int dx = -6; dx <= 6; dx++) for (int dy = 0; dy < 16; dy++) for (int dz = 14; dz <= 18; dz++) {
            if (Math.abs(dx) + (dz - 14) > 8 + r.nextInt(2)) continue;
            set(l, x + dx, y + dy, z + dz, dy > 13 ? Blocks.MOSS_BLOCK : Blocks.CALCITE);
        }
        for (int dx = -1; dx <= 1; dx++) set(l, x + dx, y + 15, z + 13, Blocks.WATER);
        // cristaux
        for (int i = 0; i < 26; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = 10 + r.nextDouble() * 4;
            int cx = x + (int) Math.round(Math.cos(a) * d), cz = z + (int) Math.round(Math.sin(a) * d);
            int hh = 1 + r.nextInt(4);
            for (int k = 0; k < hh; k++) set(l, cx, y + k, cz, k == hh - 1 ? Blocks.AMETHYST_CLUSTER : Blocks.AMETHYST_BLOCK);
        }
        for (int i = 0; i < 8; i++) set(l, x + r.nextInt(17) - 8, y - 3, z + r.nextInt(17) - 8, Blocks.SEA_LANTERN);
    }

    private static void wreck(ServerLevel l, BlockPos g, long seed) {
        RandomSource r = RandomSource.create(seed);
        int x = g.getX(), y = g.getY() - 2, z = g.getZ();
        // coque : ellipse allongee, enfoncee et un peu penchee
        for (int dx = -22; dx <= 22; dx++) {
            double t = dx / 22.0;
            double rad = 7 * Math.sqrt(Math.max(0, 1 - t * t)) + 1;
            int tilt = (int) Math.round(dx * 0.18);
            for (int dy = -8; dy <= 8; dy++) for (int dz = -8; dz <= 8; dz++) {
                double d = Math.sqrt(dy * dy * 1.6 + dz * dz);
                if (d > rad) continue;
                boolean shell = d > rad - 1.2;
                boolean broken = dx > 8 && r.nextInt(3) == 0;
                BlockPos p = new BlockPos(x + dx, y + dy + tilt, z + dz);
                if (shell && !broken) set(l, p, (r.nextInt(6) == 0 ? Blocks.WEATHERED_COPPER : (dy > 2 ? Blocks.LIGHT_GRAY_CONCRETE : Blocks.IRON_BLOCK)).defaultBlockState());
                else if (!shell) set(l, p, Blocks.AIR.defaultBlockState());
            }
        }
        // fenetres du cockpit + lumieres
        for (int dz = -3; dz <= 3; dz++) set(l, x - 20, y + 2 - 4, z + dz, Blocks.LIGHT_BLUE_STAINED_GLASS);
        for (int i = -18; i <= 18; i += 6) set(l, x + i, y + 5 + (int) Math.round(i * 0.18), z, Blocks.SEA_LANTERN);
        // ailes
        for (int k = 0; k < 14; k++) for (int dx = -6; dx <= 4; dx++) {
            set(l, x + dx + k / 3, y - 1 + (int) Math.round(dx * 0.18), z + 7 + k, Blocks.LIGHT_GRAY_CONCRETE);
            if (k < 9) set(l, x + dx + k / 3, y - 1 + (int) Math.round(dx * 0.18), z - 7 - k, Blocks.LIGHT_GRAY_CONCRETE);
        }
        // debris + feu
        for (int i = 0; i < 18; i++) {
            BlockPos p = l.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, new BlockPos(x + 22 + r.nextInt(20), 0, z + r.nextInt(21) - 10));
            set(l, p, (r.nextBoolean() ? Blocks.IRON_BLOCK : Blocks.MAGMA_BLOCK).defaultBlockState());
        }
        set(l, x, y - 4, z, Blocks.CHEST);
    }

    private static void statue(ServerLevel l, BlockPos g, long seed) {
        int x = g.getX(), y = g.getY(), z = g.getZ();
        Block st = Blocks.STONE_BRICKS, sm = Blocks.SMOOTH_STONE, gold = Blocks.GOLD_BLOCK, q = Blocks.CHISELED_STONE_BRICKS;
        // socle
        for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++) for (int dy = -3; dy < 4; dy++) {
            if (dy >= 2 && (Math.abs(dx) > 7 || Math.abs(dz) > 7)) continue;
            set(l, x + dx, y + dy, z + dz, dy == 3 ? q : sm);
        }
        int b = y + 4;
        // jambes
        for (int dy = 0; dy < 12; dy++) for (int dx = -4; dx <= 4; dx++) for (int dz = -2; dz <= 2; dz++) if (Math.abs(dx) >= 1) set(l, x + dx, b + dy, z + dz, st);
        // corps
        for (int dy = 12; dy < 24; dy++) for (int dx = -5; dx <= 5; dx++) for (int dz = -3; dz <= 3; dz++) set(l, x + dx, b + dy, z + dz, dy == 13 ? gold : st);
        // bras : l'un le long du corps, l'autre leve avec une epee
        for (int dy = 13; dy < 24; dy++) for (int dz = -2; dz <= 1; dz++) for (int dx = 6; dx <= 8; dx++) set(l, x + dx, b + dy, z + dz, st);
        for (int dy = 20; dy < 32; dy++) for (int dz = -2; dz <= 1; dz++) for (int dx = -9; dx <= -6; dx++) set(l, x + dx, b + dy, z + dz, st);
        for (int dy = 32; dy < 52; dy++) set(l, x - 8, b + dy, z - 1, dy < 34 ? gold : Blocks.IRON_BLOCK);
        for (int dx = -11; dx <= -5; dx++) set(l, x + dx, b + 34, z - 1, gold);
        // tete
        for (int dy = 24; dy < 31; dy++) for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) set(l, x + dx, b + dy, z + dz, st);
        set(l, x - 1, b + 27, z - 4, Blocks.SEA_LANTERN);
        set(l, x + 1, b + 27, z - 4, Blocks.SEA_LANTERN);
        // couronne
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) if (Math.abs(dx) == 3 || Math.abs(dz) == 3) set(l, x + dx, b + 31, z + dz, (dx + dz) % 2 == 0 ? gold : Blocks.AIR);
    }
}
