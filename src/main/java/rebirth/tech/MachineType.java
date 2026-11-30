package rebirth.tech;

/** Toutes les machines de REBIRTH TECH. */
public enum MachineType {
    COMBUSTION("combustion_generator", "Générateur à combustion", Kind.GENERATOR, 50_000, 0, 400, 1, 0, false, 0xFFFF8A2B),
    SOLAR("solar_panel", "Panneau solaire", Kind.GENERATOR, 20_000, 0, 200, 0, 0, false, 0xFFFFD34D),
    SOLAR_ADV("solar_panel_advanced", "Panneau solaire avancé", Kind.GENERATOR, 100_000, 0, 1000, 0, 0, false, 0xFFFFB020),
    GEOTHERMAL("geothermal_generator", "Générateur géothermique", Kind.GENERATOR, 80_000, 0, 600, 0, 0, false, 0xFFFF5A1F),
    FUSION("fusion_controller", "Contrôleur du réacteur à fusion", Kind.GENERATOR, 5_000_000, 0, 20_000, 1, 0, false, 0xFFC14DFF),
    BATTERY("battery", "Batterie", Kind.BATTERY, 1_000_000, 4000, 4000, 0, 0, false, 0xFF34D399),
    CRUSHER("crusher", "Broyeur", Kind.PROCESSOR, 20_000, 1000, 0, 1, 2, false, 0xFF9CA3AF),
    WASHER("washer", "Laveur", Kind.PROCESSOR, 20_000, 1000, 0, 1, 2, true, 0xFF38BDF8),
    FOUNDRY("foundry", "Fonderie électrique", Kind.PROCESSOR, 20_000, 1000, 0, 1, 1, false, 0xFFFB923C),
    ASSEMBLER("assembler_controller", "Contrôleur de l'assembleur", Kind.PROCESSOR, 200_000, 4000, 0, 6, 1, false, 0xFF22D3EE),
    RESEARCH("research_station", "Station de recherche", Kind.RESEARCH, 30_000, 1000, 0, 1, 0, false, 0xFFA78BFA),
    QUARRY("quarry", "Foreuse automatique", Kind.QUARRY, 100_000, 4000, 0, 0, 9, false, 0xFFF59E0B),
    FARM("farm", "Ferme automatique", Kind.FARM, 30_000, 1000, 0, 1, 9, false, 0xFF4ADE80),
    // ---------------- v2
    MAGMA("magma_generator", "G\u00e9n\u00e9rateur \u00e0 magma", Kind.GENERATOR, 150_000, 0, 1500, 1, 0, false, 0xFFE2531F),
    TESLA("tesla_tower", "Tour Tesla", Kind.TESLA, 500_000, 10_000, 0, 0, 0, false, 0xFF7DD3FC),
    ANTIMATTER("antimatter_controller", "Contr\u00f4leur du r\u00e9acteur \u00e0 antimati\u00e8re", Kind.GENERATOR, 50_000_000, 0, 200_000, 1, 0, false, 0xFFFF2E88),
    TELEPORTER("teleporter", "T\u00e9l\u00e9porteur", Kind.PAD, 250_000, 10_000, 0, 0, 0, false, 0xFF60A5FA),
    CHARGER("charger", "Station de recharge", Kind.CHARGER, 200_000, 10_000, 0, 4, 0, false, 0xFF34D399),
    TERMINAL("storage_terminal", "Terminal de stockage", Kind.TERMINAL, 0, 0, 0, 0, 0, false, 0xFF22D3EE),
    RECYCLER("recycler", "Recycleur", Kind.PROCESSOR, 50_000, 2000, 0, 1, 9, false, 0xFF84CC16),
    MOB_FARM("mob_farm", "Ferme \u00e0 monstres", Kind.MOBFARM, 100_000, 4000, 0, 1, 9, false, 0xFFDC2626),
    // ---------------- v3 (bloc 6) : 12 machines
    WIND("wind_turbine", "\u00c9olienne", Kind.GENERATOR, 60_000, 0, 400, 0, 0, false, 0xFFE0F2FE),
    HYDRO("hydro_turbine", "Turbine hydraulique", Kind.GENERATOR, 60_000, 0, 600, 0, 0, false, 0xFF0EA5E9),
    GIANT_BATTERY("giant_battery", "Batterie g\u00e9ante", Kind.BATTERY, 50_000_000, 100_000, 100_000, 0, 0, false, 0xFF10B981),
    FLOAT_SOLAR("floating_solar", "Panneau solaire flottant", Kind.GENERATOR, 60_000, 0, 600, 0, 0, false, 0xFF14B8A6),
    PRESS("plate_press", "Presse \u00e0 plaques", Kind.PROCESSOR, 30_000, 1000, 0, 1, 1, false, 0xFF94A3B8),
    SAWMILL("sawmill", "Scierie \u00e9lectrique", Kind.PROCESSOR, 30_000, 1000, 0, 1, 2, false, 0xFFB45309),
    CENTRIFUGE("centrifuge", "Centrifugeuse", Kind.PROCESSOR, 40_000, 2000, 0, 1, 3, false, 0xFFF472B6),
    PRINTER("printer_3d", "Imprimante 3D de d\u00e9co", Kind.PROCESSOR, 40_000, 2000, 0, 2, 1, false, 0xFFFB7185),
    SORTER("sorter", "Trieur", Kind.SORTER, 10_000, 500, 0, 9, 0, false, 0xFF60A5FA),
    VACUUM("item_vacuum", "Aspirateur d'objets", Kind.VACUUM, 20_000, 1000, 0, 0, 9, false, 0xFF818CF8),
    ELEVATOR("elevator", "Ascenseur", Kind.ELEVATOR, 20_000, 1000, 0, 0, 0, false, 0xFF22D3EE),
    DRONE("drone_pad", "Drone de livraison", Kind.DRONE, 50_000, 2000, 0, 9, 0, false, 0xFFFACC15),
    // ---------------- v7 : industrie
    COMPACTOR("compactor", "Compacteur", Kind.PROCESSOR, 40_000, 2000, 0, 1, 1, false, 0xFF64748B),
    ARC_FURNACE("arc_furnace", "Four \u00e0 arc", Kind.PROCESSOR, 60_000, 3000, 0, 1, 1, false, 0xFF38BDF8),
    MIXER("mixer", "Malaxeur", Kind.PROCESSOR, 40_000, 2000, 0, 1, 2, false, 0xFFA3E635),
    // ---------------- v9 : la grande toile
    ROLLING_MILL("rolling_mill", "Laminoir", Kind.PROCESSOR, 40_000, 2000, 0, 1, 1, false, 0xFF94A3B8),
    WIRE_DRAWER("wire_drawer", "Tr\u00e9filerie", Kind.PROCESSOR, 40_000, 2000, 0, 1, 1, false, 0xFFF59E0B),
    CIRCUIT_FACTORY("circuit_factory", "Usine de circuits", Kind.PROCESSOR, 80_000, 4000, 0, 2, 1, false, 0xFF22C55E),
    REFINERY("refinery", "Raffinerie", Kind.PROCESSOR, 80_000, 4000, 0, 1, 2, false, 0xFF78716C),
    CHEM_PLANT("chemical_plant", "Usine chimique", Kind.PROCESSOR, 80_000, 4000, 0, 2, 1, true, 0xFFA855F7),
    ASSEMBLY_LINE("assembly_line", "Cha\u00eene de montage", Kind.PROCESSOR, 200_000, 8000, 0, 3, 1, false, 0xFFF97316),
    GREENHOUSE("greenhouse", "Serre automatique", Kind.GREENHOUSE, 60_000, 2000, 0, 2, 6, false, 0xFF4ADE80),
    LAUNCHER("firework_launcher", "Lance-feux d'artifice", Kind.LAUNCHER, 100_000, 4000, 0, 2, 0, false, 0xFFF43F5E),
    SOUND("sound_system", "Sono", Kind.SOUND, 20_000, 1000, 0, 0, 0, false, 0xFFE879F9),
    VENDING("vending_machine", "Distributeur", Kind.VENDING, 10_000, 500, 0, 0, 0, false, 0xFFEF4444);

    public enum Kind { GENERATOR, BATTERY, PROCESSOR, RESEARCH, QUARRY, FARM, TESLA, PAD, CHARGER, TERMINAL, MOBFARM, SORTER, VACUUM, ELEVATOR, DRONE, GREENHOUSE, LAUNCHER, SOUND, VENDING }

    public final String id, name;
    public final Kind kind;
    public final int capacity, maxIn, maxOut, inputs, outputs, color;
    public final boolean tank;

    MachineType(String id, String name, Kind kind, int capacity, int maxIn, int maxOut, int inputs, int outputs, boolean tank, int color) {
        this.id = id; this.name = name; this.kind = kind; this.capacity = capacity; this.maxIn = maxIn; this.maxOut = maxOut;
        this.inputs = inputs; this.outputs = outputs; this.tank = tank; this.color = color;
    }

    public int slots() { return inputs + outputs; }

    public boolean multiblock() { return this == FUSION || this == ASSEMBLER || this == ANTIMATTER || this == GIANT_BATTERY; }

    /** rayon du cube du multibloc (le controleur est au centre d'une face) */
    public int radius() { return this == ANTIMATTER ? 3 : this == FUSION ? 2 : 1; }

    /** machines qui acceptent les modules d'amelioration */
    public boolean upgradable() {
        return switch (kind) { case GENERATOR, PROCESSOR, RESEARCH, QUARRY, FARM, MOBFARM, CHARGER, GREENHOUSE -> true; default -> false; };
    }

    public static MachineType byId(String id) {
        for (MachineType t : values()) if (t.id.equals(id)) return t;
        return null;
    }
}
