package rebirth.tech.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/** Objet qui stocke de l'energie (outils, armure). L'energie est dans le tag "Energy" de l'objet. */
public interface Powered {
    int capacity();

    static int get(ItemStack s) { return s.hasTag() ? s.getTag().getInt("Energy") : 0; }

    static int cap(ItemStack s) { return s.getItem() instanceof Powered p ? p.capacity() : 0; }

    static void set(ItemStack s, int v) { s.getOrCreateTag().putInt("Energy", Math.max(0, Math.min(cap(s), v))); }

    /** consomme de l'energie ; renvoie false s'il n'y en a pas assez */
    static boolean use(ItemStack s, int v) {
        int e = get(s);
        if (e < v) return false;
        set(s, e - v);
        return true;
    }

    static int barWidth(ItemStack s) { int c = cap(s); return c <= 0 ? 0 : Math.round(13f * get(s) / c); }

    static int barColor(ItemStack s) { return 0x22D3EE; }

    static void tooltip(ItemStack s, List<Component> tip) {
        tip.add(Component.literal("⚡ " + fmt(get(s)) + " / " + fmt(cap(s)) + " RF").withStyle(ChatFormatting.AQUA));
    }

    static String fmt(int v) { return String.format(Locale.FRANCE, "%,d", v).replace(' ', ' ').replace(' ', ' '); }

    /** capacite Forge Energy pour que les chargeurs (et les autres mods) puissent recharger l'objet */
    final class Provider implements ICapabilityProvider {
        private final LazyOptional<IEnergyStorage> opt;

        public Provider(ItemStack stack, int capacity) {
            IEnergyStorage st = new IEnergyStorage() {
                @Override public int receiveEnergy(int max, boolean sim) {
                    int e = get(stack), a = Math.min(capacity - e, max);
                    if (!sim && a > 0) set(stack, e + a);
                    return Math.max(0, a);
                }
                @Override public int extractEnergy(int max, boolean sim) {
                    int e = get(stack), a = Math.min(e, max);
                    if (!sim && a > 0) set(stack, e - a);
                    return a;
                }
                @Override public int getEnergyStored() { return get(stack); }
                @Override public int getMaxEnergyStored() { return capacity; }
                @Override public boolean canExtract() { return true; }
                @Override public boolean canReceive() { return true; }
            };
            opt = LazyOptional.of(() -> st);
        }

        @Override
        public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> c, @Nullable Direction side) {
            return c == ForgeCapabilities.ENERGY ? opt.cast() : LazyOptional.empty();
        }
    }

    static ICapabilityProvider provider(ItemStack s, @Nullable CompoundTag nbt) { return new Provider(s, cap(s)); }
}
