package rebirth.tech.be;

import net.minecraftforge.energy.IEnergyStorage;

/** Reserve d'energie interne + vues limitees exposees aux voisins. */
public class Energy implements IEnergyStorage {
    private int stored;
    private final int capacity;
    private final Runnable changed;

    public Energy(int capacity, Runnable changed) { this.capacity = capacity; this.changed = changed; }

    public int stored() { return stored; }
    public int capacity() { return capacity; }
    public int space() { return capacity - stored; }
    public void set(int v) { stored = Math.max(0, Math.min(capacity, v)); }
    public int add(int v) { int a = Math.min(space(), Math.max(0, v)); stored += a; if (a > 0) changed.run(); return a; }
    public boolean use(int v) { if (stored < v) return false; stored -= v; if (v > 0) changed.run(); return true; }

    @Override public int receiveEnergy(int max, boolean sim) { int a = Math.min(space(), max); if (!sim && a > 0) { stored += a; changed.run(); } return a; }
    @Override public int extractEnergy(int max, boolean sim) { int a = Math.min(stored, max); if (!sim && a > 0) { stored -= a; changed.run(); } return a; }
    @Override public int getEnergyStored() { return stored; }
    @Override public int getMaxEnergyStored() { return capacity; }
    @Override public boolean canExtract() { return true; }
    @Override public boolean canReceive() { return true; }

    /** Vue limitee : entree seule, sortie seule, ou rien. */
    public IEnergyStorage view(int maxIn, int maxOut) {
        Energy self = this;
        return new IEnergyStorage() {
            @Override public int receiveEnergy(int m, boolean s) { return maxIn > 0 ? self.receiveEnergy(Math.min(m, maxIn), s) : 0; }
            @Override public int extractEnergy(int m, boolean s) { return maxOut > 0 ? self.extractEnergy(Math.min(m, maxOut), s) : 0; }
            @Override public int getEnergyStored() { return self.stored; }
            @Override public int getMaxEnergyStored() { return self.capacity; }
            @Override public boolean canExtract() { return maxOut > 0; }
            @Override public boolean canReceive() { return maxIn > 0; }
        };
    }
}
