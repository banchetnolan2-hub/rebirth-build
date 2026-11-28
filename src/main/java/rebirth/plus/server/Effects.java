package rebirth.plus.server;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import rebirth.plus.Catalog;

/** Cosmetiques « effets » : une gerbe de particules quand on arrive, gagne un niveau, atterrit d'une chute ou bat un monstre. */
public final class Effects {
    private Effects() {}

    public static void burst(ServerPlayer p, double x, double y, double z, int amount) {
        if (!Catalog.COSMETICS_ON) return;
        String id = Logic.pd(p).effect;
        if (id == null || id.isEmpty()) return;
        Catalog.Cosmetic c = Catalog.COSMETICS.get(id);
        if (c == null || c.particle() == null) return;
        ParticleOptions part = c.particle();
        p.serverLevel().sendParticles(part, x, y, z, amount, 0.45, 0.6, 0.45, 0.08);
    }

    public static void at(ServerPlayer p, int amount) { burst(p, p.getX(), p.getY() + 1, p.getZ(), amount); }
}
