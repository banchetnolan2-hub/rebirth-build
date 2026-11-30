package rebirth.tech.be;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import rebirth.tech.MachineType;
import rebirth.tech.RebirthTech;
import rebirth.tech.Reg;
import rebirth.tech.Research;
import rebirth.tech.block.MachineBlock;
import rebirth.tech.compat.PlusBridge;
import rebirth.tech.data.TechData;
import rebirth.tech.item.SimpleItems;
import rebirth.tech.logic.Multiblock;
import rebirth.tech.logic.Pipes;
import rebirth.tech.logic.Recipes;
import rebirth.tech.menu.MachineMenu;

import java.util.*;

/** Une seule classe pour toutes les machines : le comportement depend de son type. */
public class MachineBE extends BlockEntity implements MenuProvider {
    // statuts affiches dans l'interface et l'hologramme
    public static final int IDLE = 0, WORKING = 1, NO_ENERGY = 2, FULL = 3, NO_INPUT = 4, STRUCTURE = 5, NO_FUEL = 6, NIGHT = 7, DONE = 8,
            NO_WATER = 9, NO_PLUS = 10, NO_LAVA = 11, NO_LINK = 12, NO_TARGET = 13, LOCKED = 14;
    public static final int TANK_MAX = 8000;
    public static final int UPGRADE_SLOTS = 3;

    public final MachineType type;
    public final ItemStackHandler inv;
    public final ItemStackHandler upgrades;
    public final Energy energy;
    public int tank, progress, maxProgress, status, rate;
    private int burn, burnMax, timer, qIndex, farmIndex;
    private int qY = Integer.MIN_VALUE;
    private boolean boost, formed;
    private UUID owner;
    private String ownerName = "";
    private double speed = 1, costMul = 1, genMul = 1, yield = 0;
    private Set<String> done = Set.of();
    // teleporteur
    private String linkDim = "";
    private long linkPos = Long.MIN_VALUE;
    private final Map<UUID, Integer> charging = new HashMap<>();
    private final Map<UUID, Long> cooldown = new HashMap<>();
    // tour Tesla
    private final List<BlockPos> teslaTargets = new ArrayList<>();
    // synchro client (hologrammes / animations)
    private int lastSync = Integer.MIN_VALUE;
    public String clientSoul = "";
    public ItemStack clientTemplate = ItemStack.EMPTY;
    public boolean clientLinked;

    private final LazyOptional<IItemHandler> itemCap;
    private final Map<Direction, LazyOptional<IEnergyStorage>> energyCaps = new EnumMap<>(Direction.class);
    private LazyOptional<IEnergyStorage> energyNull;

    public final ContainerData data = new ContainerData() {
        @Override public int get(int i) {
            return switch (i) {
                case 0 -> energy.stored() & 0xFFFF;
                case 1 -> energy.stored() >>> 16;
                case 2 -> energy.capacity() & 0xFFFF;
                case 3 -> energy.capacity() >>> 16;
                case 4 -> progress;
                case 5 -> maxProgress;
                case 6 -> tank;
                case 7 -> status;
                case 8 -> rate & 0xFFFF;
                case 9 -> type == MachineType.QUARRY ? (qY == Integer.MIN_VALUE ? worldPosition.getY() - 1 : qY) : formed || linkPos != Long.MIN_VALUE ? 1 : 0;
                case 10 -> rate >>> 16;
                default -> 0;
            };
        }
        @Override public void set(int i, int v) {}
        @Override public int getCount() { return 11; }
    };

    public MachineBE(MachineType type, BlockPos pos, BlockState state) {
        super(Reg.MACHINE_BE.get(type).get(), pos, state);
        this.type = type;
        this.energy = new Energy(type.capacity, this::setChanged);
        this.inv = new ItemStackHandler(Math.max(1, type.slots())) {
            @Override protected void onContentsChanged(int slot) { setChanged(); }
            @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) { return slot >= type.inputs || type == MachineType.SORTER || validSlot(slot, stack); }
            @Override public int getSlotLimit(int slot) { return type == MachineType.CHARGER || type == MachineType.MOB_FARM ? 1 : 64; }
        };
        this.upgrades = new ItemStackHandler(UPGRADE_SLOTS) {
            @Override protected void onContentsChanged(int slot) { setChanged(); timer = 99; }
            @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) { return type.upgradable() && stack.getItem() instanceof SimpleItems.Module; }
            @Override public int getSlotLimit(int slot) { return 8; }
        };
        IItemHandler automation = new IItemHandler() {
            @Override public int getSlots() { return inv.getSlots(); }
            @Override public @NotNull ItemStack getStackInSlot(int s) { return inv.getStackInSlot(s); }
            @Override public @NotNull ItemStack insertItem(int s, @NotNull ItemStack st, boolean sim) {
                return s < type.inputs && validSlot(s, st) ? inv.insertItem(s, st, sim) : st;
            }
            @Override public @NotNull ItemStack extractItem(int s, int amount, boolean sim) {
                if (type == MachineType.CHARGER && s < type.inputs) {
                    ItemStack in = inv.getStackInSlot(s);
                    IEnergyStorage es = in.getCapability(ForgeCapabilities.ENERGY).orElse(null);
                    return es != null && es.getEnergyStored() >= es.getMaxEnergyStored() ? inv.extractItem(s, amount, sim) : ItemStack.EMPTY;
                }
                return s >= type.inputs ? inv.extractItem(s, amount, sim) : ItemStack.EMPTY;
            }
            @Override public int getSlotLimit(int s) { return inv.getSlotLimit(s); }
            @Override public boolean isItemValid(int s, @NotNull ItemStack st) { return s < type.inputs && validSlot(s, st); }
        };
        this.itemCap = type.slots() > 0 ? LazyOptional.of(() -> automation) : LazyOptional.empty();
        buildEnergyCaps();
    }

    private void buildEnergyCaps() {
        energyNull = type.capacity <= 0 ? LazyOptional.empty() : LazyOptional.of(() -> energy.view(0, 0));
        for (Direction d : Direction.values()) {
            IEnergyStorage view;
            if (type.capacity <= 0) view = null;
            else if (type.kind == MachineType.Kind.GENERATOR) view = energy.view(0, type.maxOut);
            else if (type.kind == MachineType.Kind.BATTERY) view = d == front() ? energy.view(0, type.maxOut) : energy.view(type.maxIn, 0);
            else view = energy.view(type.maxIn, 0);
            energyCaps.put(d, view == null ? LazyOptional.empty() : LazyOptional.of(() -> view));
        }
    }

    public Direction front() {
        BlockState s = getBlockState();
        return s.hasProperty(MachineBlock.FACING) ? s.getValue(MachineBlock.FACING) : Direction.NORTH;
    }

    public void setOwner(Player p) {
        owner = p.getUUID();
        ownerName = p.getGameProfile().getName();
        timer = 99;
        setChanged();
    }

    public UUID owner() { return owner; }
    public String ownerName() { return ownerName; }
    public boolean formed() { return formed; }
    public boolean linked() { return linkPos != Long.MIN_VALUE; }
    public BlockPos linkPos() { return linked() ? BlockPos.of(linkPos) : null; }

    // ------------------------------------------------------------------ validite des entrees
    public boolean validInput(ItemStack s) {
        if (s.isEmpty()) return false;
        if (level == null) return true;
        return switch (type) {
            case COMBUSTION -> ForgeHooks.getBurnTime(s, RecipeType.SMELTING) > 0;
            case MAGMA -> magmaFuel(s) > 0;
            case FUSION -> s.is(Reg.FUSION_CELL.get());
            case ANTIMATTER -> s.is(Reg.ANTIMATTER_CELL.get());
            case CRUSHER -> !Recipes.crush(level, s).isEmpty();
            case WASHER -> !Recipes.wash(level, s).isEmpty();
            case FOUNDRY -> !Recipes.foundry(level, s).isEmpty();
            case ASSEMBLER -> Recipes.assemblyInput(s);
            case RECYCLER -> Recipes.recyclable(level, s);
            case RESEARCH -> s.is(Items.REDSTONE);
            case FARM -> s.is(Items.BONE_MEAL);
            case CHARGER -> s.getCapability(ForgeCapabilities.ENERGY).map(IEnergyStorage::canReceive).orElse(false);
            case MOB_FARM -> s.is(Reg.SOUL_CRYSTAL.get()) && SimpleItems.Soul.type(s) != null;
            case PRESS -> !Recipes.press(s).isEmpty();
            case SAWMILL -> !Recipes.saw(s).isEmpty();
            case CENTRIFUGE -> !Recipes.spin(s).isEmpty();
            case COMPACTOR -> Recipes.compactNeed(s) > 0;
            case ARC_FURNACE -> !Recipes.arc(s).isEmpty();
            case MIXER -> !Recipes.mix(s).isEmpty();
            case PRINTER -> s.is(Items.CLAY_BALL) || Recipes.printable(s);
            case DRONE -> true;
            case ROLLING_MILL, WIRE_DRAWER, REFINERY -> rebirth.tech.logic.Recipes9.singleInput(type, s);
            case CIRCUIT_FACTORY, CHEM_PLANT, ASSEMBLY_LINE -> rebirth.tech.logic.Recipes9.comboInput(type, s);
            case GREENHOUSE -> s.is(Items.BONE_MEAL) || rebirth.tech.logic.Recipes9.plant(s, null) != null;
            case LAUNCHER -> s.is(Items.GUNPOWDER) || s.is(Items.PAPER) || s.getItem() instanceof net.minecraft.world.item.DyeItem;
            default -> false;
        };
    }

    /** v9 : certaines machines ont des cases dediees (serre : graine / engrais ; lance-feux : poudre / colorant) */
    public boolean validSlot(int slot, ItemStack s) {
        if (s.isEmpty()) return false;
        return switch (type) {
            case GREENHOUSE -> slot == 1 ? s.is(Items.BONE_MEAL) : !s.is(Items.BONE_MEAL) && rebirth.tech.logic.Recipes9.plant(s, null) != null;
            case LAUNCHER -> slot == 1 ? s.getItem() instanceof net.minecraft.world.item.DyeItem : s.is(Items.GUNPOWDER) || s.is(Items.PAPER);
            default -> validInput(s);
        };
    }

    private static int magmaFuel(ItemStack s) {
        if (s.is(Items.NETHERRACK)) return 200;
        if (s.is(Items.MAGMA_BLOCK)) return 1600;
        if (s.is(Items.MAGMA_CREAM)) return 800;
        if (s.is(Items.BLAZE_POWDER)) return 1200;
        if (s.is(Items.BLAZE_ROD)) return 2400;
        if (s.is(Items.LAVA_BUCKET)) return 6000;
        return 0;
    }

    // ------------------------------------------------------------------ tick serveur
    public static void serverTick(Level level, BlockPos pos, BlockState state, MachineBE be) { be.tick((ServerLevel) level); }

    private boolean litWant;
    private int litStable;

    private void tick(ServerLevel lvl) {
        timer++;
        if (timer % 100 == 0) refreshMods();
        if (type.multiblock() && (timer % 40 == 1)) formed = Multiblock.check(lvl, worldPosition, front(), type).isEmpty();
        rate = 0;
        switch (type.kind) {
            case GENERATOR -> generate(lvl);
            case BATTERY -> {
                if (type.multiblock() && !formed) {
                    // batterie geante pas encore construite : elle ne garde que 1 M RF
                    if (energy.stored() > 1_000_000) energy.set(1_000_000);
                    status = STRUCTURE;
                } else status = energy.stored() > 0 ? WORKING : IDLE;
                push(lvl, new Direction[]{front()}, type.maxOut);
            }
            case PROCESSOR -> process(lvl);
            case RESEARCH -> research();
            case QUARRY -> quarry(lvl);
            case FARM -> farm(lvl);
            case TESLA -> tesla(lvl);
            case PAD -> pad(lvl);
            case CHARGER -> charge();
            case MOBFARM -> mobFarm(lvl);
            case TERMINAL -> status = IDLE;
            case SORTER -> sorter(lvl);
            case VACUUM -> vacuum(lvl);
            case ELEVATOR -> status = energy.stored() >= 100 ? IDLE : NO_ENERGY;
            case DRONE -> drone(lvl);
            case GREENHOUSE -> greenhouse(lvl);
            case LAUNCHER -> launcher(lvl);
            case SOUND -> sound(lvl);
            case VENDING -> status = energy.stored() >= 100 ? IDLE : NO_ENERGY;
        }
        if (type.outputs > 0 && timer % 10 == 0) autoOutput(lvl);
        boolean active = status == WORKING;
        BlockState st = getBlockState();
        // v6 (perf) : on ne change l'eclairage du bloc que si l'etat reste stable 1 s (sinon re-rendu du chunk et calcul de lumiere en boucle)
        if (active == litWant) litStable++; else { litWant = active; litStable = 0; }
        if (st.hasProperty(MachineBlock.LIT) && st.getValue(MachineBlock.LIT) != active && litStable >= 20) lvl.setBlock(worldPosition, st.setValue(MachineBlock.LIT, active), 3);
        if (active) effects(lvl);
        if (timer % 10 == 0) syncClient(lvl);
        if (timer % 20 == 0 && producedAcc > 0) {
            if (owner != null) rebirth.tech.logic.TechEconomy.produced(owner, producedAcc);
            producedAcc = 0;
        }
    }

    private void refreshMods() {
        done = owner == null ? Set.of() : TechData.get().of(owner).done;
        int sp = count(SimpleItems.ModuleKind.SPEED), ef = count(SimpleItems.ModuleKind.EFFICIENCY), yi = count(SimpleItems.ModuleKind.YIELD);
        speed = Research.speed(done) * (1 + 0.25 * sp);
        costMul = Research.cost(done) * (1 + 0.4 * sp) * Math.max(0.3, 1 - 0.12 * ef);
        genMul = Research.gen(done) * (1 + 0.12 * yi);
        yield = 0.10 * yi;
    }

    private int count(SimpleItems.ModuleKind k) {
        int n = 0;
        for (int i = 0; i < UPGRADE_SLOTS; i++) {
            ItemStack s = upgrades.getStackInSlot(i);
            if (s.getItem() instanceof SimpleItems.Module m && m.kind == k) n += s.getCount();
        }
        return n;
    }

    private void points(double v) { if (owner != null) TechData.get().addPoints(owner, v); }

    private int cost(int base) { return Math.max(1, (int) Math.round(base * costMul)); }

    private int ticks(int base) { return Math.max(2, (int) Math.round(base / speed)); }

    private boolean lucky() { return yield > 0 && level != null && level.random.nextDouble() < yield; }

    // ------------------------------------------------------------------ particules et sons
    private static final DustParticleOptions CYAN = new DustParticleOptions(new Vector3f(0.1f, 0.85f, 0.95f), 0.8f);
    private static final DustParticleOptions PINK = new DustParticleOptions(new Vector3f(1f, 0.2f, 0.55f), 1.2f);

    private void effects(ServerLevel lvl) {
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY(), z = worldPosition.getZ() + 0.5;
        Direction f = front();
        double fx = x + f.getStepX() * 0.55, fz = z + f.getStepZ() * 0.55;
        if (timer % 6 == 0) {
            switch (type) {
                case COMBUSTION -> lvl.sendParticles(ParticleTypes.LARGE_SMOKE, x, y + 1.1, z, 1, 0.1, 0.05, 0.1, 0.01);
                case MAGMA -> { lvl.sendParticles(ParticleTypes.LAVA, x, y + 1.05, z, 1, 0.2, 0, 0.2, 0); lvl.sendParticles(ParticleTypes.SMOKE, x, y + 1.1, z, 2, 0.15, 0.05, 0.15, 0.01); }
                case CRUSHER, RECYCLER -> lvl.sendParticles(ParticleTypes.CRIT, x, y + 1.05, z, 3, 0.25, 0.05, 0.25, 0.05);
                case WASHER -> lvl.sendParticles(ParticleTypes.SPLASH, x, y + 1.05, z, 6, 0.25, 0.05, 0.25, 0.1);
                case FOUNDRY -> lvl.sendParticles(ParticleTypes.FLAME, fx, y + 0.35, fz, 2, 0.15, 0.05, 0.15, 0.005);
                case RESEARCH -> lvl.sendParticles(ParticleTypes.ENCHANT, x, y + 1.4, z, 4, 0.3, 0.2, 0.3, 0.3);
                case MOB_FARM -> lvl.sendParticles(ParticleTypes.SOUL, x, y + 1.0, z, 1, 0.2, 0.1, 0.2, 0.01);
                case CHARGER -> lvl.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y + 1.05, z, 2, 0.25, 0.05, 0.25, 0.05);
                case QUARRY -> lvl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y + 1.1, z, 1, 0.05, 0, 0.05, 0.01);
                case ANTIMATTER -> {
                    BlockPos c = worldPosition.relative(f.getOpposite(), 3);
                    lvl.sendParticles(ParticleTypes.REVERSE_PORTAL, c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5, 12, 1.2, 1.2, 1.2, 0.05);
                    lvl.sendParticles(PINK, c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5, 6, 0.8, 0.8, 0.8, 0);
                }
                default -> {}
            }
        }
        // v2.1 : plus aucun son de fonctionnement (demande des joueurs) ; seules les particules restent
    }

    // ------------------------------------------------------------------ energie
    private void push(ServerLevel lvl, Direction[] dirs, int max) {
        for (Direction d : dirs) {
            if (energy.stored() <= 0) return;
            BlockEntity n = lvl.getBlockEntity(worldPosition.relative(d));
            if (n == null) continue;
            n.getCapability(ForgeCapabilities.ENERGY, d.getOpposite()).ifPresent(c -> {
                if (!c.canReceive()) return;
                int sent = c.receiveEnergy(Math.min(energy.stored(), max), false);
                if (sent > 0) energy.extractEnergy(sent, false);
            });
        }
    }

    private void produce(int amount) {
        rate = energy.add(amount);
        if (rate > 0) producedAcc += rate;
        status = WORKING;
    }

    /** energie produite depuis le dernier versement (tech coins / contrats) */
    private long producedAcc;

    private void job(String kind) { if (owner != null) rebirth.tech.logic.TechEconomy.job(owner, kind, 1); }

    private void generate(ServerLevel lvl) {
        switch (type) {
            case COMBUSTION, MAGMA -> {
                if (burn <= 0 && energy.space() > 0) {
                    ItemStack f = inv.getStackInSlot(0);
                    int bt = type == MachineType.MAGMA ? magmaFuel(f) : ForgeHooks.getBurnTime(f, RecipeType.SMELTING) / 2;
                    if (bt > 0) {
                        ItemStack rem = f.getCraftingRemainingItem();
                        inv.extractItem(0, 1, false);
                        if (!rem.isEmpty() && inv.getStackInSlot(0).isEmpty()) inv.setStackInSlot(0, rem);
                        burn = burnMax = Math.max(1, bt);
                    }
                }
                if (burn > 0) { burn--; produce((int) Math.round((type == MachineType.MAGMA ? 120 : 40) * genMul)); } else status = energy.space() <= 0 ? IDLE : NO_FUEL;
                progress = burn; maxProgress = burnMax;
            }
            case SOLAR, SOLAR_ADV -> {
                if (lvl.canSeeSky(worldPosition.above()) && lvl.isDay()) {
                    double base = type == MachineType.SOLAR ? 15 : 90;
                    if (lvl.isRaining()) base *= 0.3;
                    produce((int) Math.round(base * genMul));
                } else status = NIGHT;
            }
            case WIND -> {
                // plus elle est haute, plus elle tourne ; la pluie et l'orage l'aident
                if (!lvl.canSeeSky(worldPosition.above(2))) { status = NO_TARGET; break; }
                double h = Math.max(0, Math.min(1, (worldPosition.getY() - 60) / 100.0));
                double base = 10 + 50 * h;
                if (lvl.isThundering()) base *= 2; else if (lvl.isRaining()) base *= 1.5;
                produce((int) Math.round(base * genMul));
            }
            case HYDRO -> {
                int flow = 0;
                for (Direction d : Direction.values()) {
                    FluidState f = lvl.getFluidState(worldPosition.relative(d));
                    if (f.is(FluidTags.WATER) && !f.isSource()) flow++;
                }
                if (flow > 0) produce((int) Math.round(25 * flow * genMul)); else status = NO_WATER;
            }
            case FLOAT_SOLAR -> {
                if (!lvl.getFluidState(worldPosition.below()).is(FluidTags.WATER)) { status = NO_WATER; break; }
                if (!lvl.canSeeSky(worldPosition.above())) { status = NIGHT; break; }
                // l'eau refroidit le panneau : il produit plus, et un peu la nuit (chaleur stockee)
                double base = lvl.isDay() ? 60 : 15;
                if (lvl.isRaining()) base *= 0.5;
                produce((int) Math.round(base * genMul));
            }
            case GEOTHERMAL -> {
                int lava = 0;
                for (Direction d : Direction.values()) {
                    FluidState f = lvl.getFluidState(worldPosition.relative(d));
                    if (f.is(FluidTags.LAVA) && f.isSource()) lava++;
                }
                if (lava > 0) produce((int) Math.round(30 * lava * genMul)); else status = NO_LAVA;
            }
            case FUSION, ANTIMATTER -> {
                if (!formed) { status = STRUCTURE; break; }
                boolean anti = type == MachineType.ANTIMATTER;
                if (burn <= 0 && energy.space() > 0 && inv.getStackInSlot(0).is(anti ? Reg.ANTIMATTER_CELL.get() : Reg.FUSION_CELL.get())) {
                    inv.extractItem(0, 1, false);
                    burn = burnMax = anti ? 12000 : 6000;
                }
                if (burn > 0) {
                    burn--;
                    produce((int) Math.round((anti ? 20000 : 2500) * genMul));
                    if (!anti && timer % 8 == 0) {
                        BlockPos c = worldPosition.relative(front().getOpposite(), 2);
                        lvl.sendParticles(ParticleTypes.END_ROD, c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5, 6, 0.6, 0.6, 0.6, 0.02);
                        lvl.sendParticles(ParticleTypes.DRAGON_BREATH, c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5, 3, 0.4, 0.4, 0.4, 0.01);
                    }
                } else status = energy.space() <= 0 ? IDLE : NO_FUEL;
                progress = burn; maxProgress = burnMax;
            }
            default -> {}
        }
        push(lvl, Direction.values(), type.maxOut);
    }

    // ------------------------------------------------------------------ machines de traitement
    private void process(ServerLevel lvl) {
        if (type.tank && tank < TANK_MAX) {
            for (Direction d : Direction.values()) {
                FluidState f = lvl.getFluidState(worldPosition.relative(d));
                if (f.is(FluidTags.WATER) && f.isSource()) { tank = Math.min(TANK_MAX, tank + 100); break; }
            }
        }
        if (type == MachineType.ASSEMBLER) { assemble(); return; }
        if (type == MachineType.RECYCLER) { recycleTick(lvl); return; }
        if (type == MachineType.ROLLING_MILL || type == MachineType.WIRE_DRAWER || type == MachineType.REFINERY) { single(lvl); return; }
        if (type == MachineType.CIRCUIT_FACTORY || type == MachineType.CHEM_PLANT || type == MachineType.ASSEMBLY_LINE) { combo(lvl); return; }
        if (type == MachineType.SAWMILL || type == MachineType.CENTRIFUGE || type == MachineType.PRINTER || type == MachineType.PRESS
                || type == MachineType.COMPACTOR || type == MachineType.ARC_FURNACE || type == MachineType.MIXER) { workshop(lvl); return; }
        ItemStack in = inv.getStackInSlot(0);
        ItemStack result = switch (type) {
            case CRUSHER -> Recipes.crush(lvl, in);
            case WASHER -> Recipes.wash(lvl, in);
            default -> Recipes.foundry(lvl, in);
        };
        if (result.isEmpty()) { progress = 0; status = in.isEmpty() ? IDLE : NO_INPUT; return; }
        if (type == MachineType.WASHER && tank < 250) { status = NO_WATER; return; }
        if (!fits(List.of(result))) { status = FULL; return; }
        int base = switch (type) { case CRUSHER -> 100; case WASHER -> 120; default -> 60; };
        int rf = cost(switch (type) { case CRUSHER -> 20; case WASHER -> 25; default -> 30; });
        maxProgress = ticks(base);
        if (!energy.use(rf)) { status = NO_ENERGY; return; }
        rate = rf;
        status = WORKING;
        if (++progress >= maxProgress) {
            progress = 0;
            inv.extractItem(0, 1, false);
            output(result);
            if (lucky() && fits(List.of(result))) output(result.copy());
            if (type == MachineType.WASHER) tank -= 250;
            points(type == MachineType.CRUSHER ? 0.2 : type == MachineType.WASHER ? 0.25 : 0.15);
            job(type == MachineType.CRUSHER ? "crush" : type == MachineType.WASHER ? "wash" : "smelt");
        }
    }

    // ------------------------------------------------------------------ v3 : presse, scierie, centrifugeuse, imprimante
    private void workshop(ServerLevel lvl) {
        ItemStack in = inv.getStackInSlot(0);
        List<ItemStack> out;
        int need = 1;
        switch (type) {
            case PRESS -> out = List.of(Recipes.press(in));
            case SAWMILL -> out = Recipes.saw(in);
            case CENTRIFUGE -> out = Recipes.spin(in);
            case COMPACTOR -> { need = Math.max(1, Recipes.compactNeed(in)); out = in.getCount() >= need ? List.of(Recipes.compact(in)) : List.of(); }
            case ARC_FURNACE -> out = List.of(Recipes.arc(in));
            case MIXER -> out = Recipes.mix(in);
            default -> {
                // imprimante : 2 boules d'argile + un modele (qui n'est pas consomme)
                ItemStack model = inv.getStackInSlot(1);
                out = in.is(Items.CLAY_BALL) && in.getCount() >= 2 && Recipes.printable(model) ? List.of(model.copyWithCount(1)) : List.of();
                need = 2;
            }
        }
        if (out.isEmpty() || out.get(0).isEmpty()) { progress = 0; status = in.isEmpty() ? IDLE : NO_INPUT; return; }
        if (!fits(out)) { status = FULL; return; }
        int base = switch (type) { case PRESS -> 80; case SAWMILL -> 60; case CENTRIFUGE -> 140; case COMPACTOR -> 100; case ARC_FURNACE -> 40; case MIXER -> 60; default -> 200; };
        int rf = cost(switch (type) { case PRESS -> 30; case SAWMILL -> 20; case CENTRIFUGE -> 40; case COMPACTOR -> 40; case ARC_FURNACE -> 80; case MIXER -> 30; default -> 60; });
        maxProgress = ticks(base);
        if (!energy.use(rf)) { status = NO_ENERGY; return; }
        rate = rf;
        status = WORKING;
        if (++progress >= maxProgress) {
            progress = 0;
            inv.extractItem(0, need, false);
            for (ItemStack o : out) if (!o.isEmpty()) output(o.copy());
            points(0.15);
            job(type == MachineType.COMPACTOR ? "compact" : type == MachineType.ARC_FURNACE ? "arc" : type == MachineType.MIXER ? "mix" : type == MachineType.PRESS ? "press" : type == MachineType.SAWMILL ? "saw" : type == MachineType.CENTRIFUGE ? "spin" : "print");
        }
    }

    // ------------------------------------------------------------------ v3 : trieur (derriere -> devant si filtre, sinon dessous)
    private void sorter(ServerLevel lvl) {
        if (timer % 4 != 0) return;
        Direction back = front().getOpposite();
        BlockEntity src = lvl.getBlockEntity(worldPosition.relative(back));
        IItemHandler from = src == null ? null : src.getCapability(ForgeCapabilities.ITEM_HANDLER, front()).orElse(null);
        if (from == null) { status = IDLE; return; }
        for (int i = 0; i < from.getSlots(); i++) {
            ItemStack s = from.extractItem(i, 8, true);
            if (s.isEmpty()) continue;
            boolean match = false, any = false;
            for (int k = 0; k < type.inputs; k++) {
                ItemStack f = inv.getStackInSlot(k);
                if (f.isEmpty()) continue;
                any = true;
                if (f.is(s.getItem())) { match = true; break; }
            }
            if (!any) { status = IDLE; return; }
            Direction to = match ? front() : Direction.DOWN;
            BlockEntity dst = lvl.getBlockEntity(worldPosition.relative(to));
            IItemHandler dh = dst == null ? null : dst.getCapability(ForgeCapabilities.ITEM_HANDLER, to.getOpposite()).orElse(null);
            if (dh == null) continue;
            ItemStack left = ItemHandlerHelper.insertItemStacked(dh, s, true);
            int moved = s.getCount() - left.getCount();
            if (moved <= 0) continue;
            if (!energy.use(cost(5))) { status = NO_ENERGY; return; }
            ItemHandlerHelper.insertItemStacked(dh, from.extractItem(i, moved, false), false);
            status = WORKING; rate = 5;
            job("sort");
            return;
        }
        status = IDLE;
    }

    // ------------------------------------------------------------------ v3 : aspirateur d'objets (rayon 6)
    private void vacuum(ServerLevel lvl) {
        if (timer % 10 != 0) return;
        List<net.minecraft.world.entity.item.ItemEntity> items = lvl.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(worldPosition).inflate(6), e -> e.isAlive() && !e.hasPickUpDelay());
        status = items.isEmpty() ? IDLE : WORKING;
        for (var e : items) {
            ItemStack s = e.getItem();
            if (!fits(List.of(s))) { status = FULL; return; }
            if (!energy.use(cost(2))) { status = NO_ENERGY; return; }
            output(s.copy());
            lvl.sendParticles(ParticleTypes.REVERSE_PORTAL, e.getX(), e.getY() + 0.2, e.getZ(), 4, 0.1, 0.1, 0.1, 0.02);
            e.discard();
        }
    }

    // ------------------------------------------------------------------ v3 : drone de livraison entre deux pads relies
    private void drone(ServerLevel lvl) {
        if (!linked()) { status = NO_LINK; return; }
        status = IDLE;
        if (timer % 100 != 0) return;
        boolean any = false;
        for (int i = 0; i < type.inputs; i++) if (!inv.getStackInSlot(i).isEmpty()) any = true;
        if (!any) return;
        ServerLevel dl = lvl.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(linkDim)));
        BlockPos dp = BlockPos.of(linkPos);
        if (dl == null || !dl.isLoaded(dp) || !(dl.getBlockEntity(dp) instanceof MachineBE pad) || pad.type != MachineType.DRONE) { status = NO_TARGET; return; }
        if (!energy.use(cost(500))) { status = NO_ENERGY; return; }
        // destination : un conteneur colle au pad d'arrivee, sinon le pad lui-meme
        IItemHandler dest = null;
        for (Direction d : Direction.values()) {
            BlockEntity n = dl.getBlockEntity(dp.relative(d));
            if (n == null || n instanceof MachineBE) continue;
            dest = n.getCapability(ForgeCapabilities.ITEM_HANDLER, d.getOpposite()).orElse(null);
            if (dest != null) break;
        }
        if (dest == null) dest = pad.inv;
        int moved = 0;
        for (int i = 0; i < type.inputs && moved < 16; i++) {
            ItemStack s = inv.extractItem(i, 16 - moved, true);
            if (s.isEmpty()) continue;
            ItemStack left = ItemHandlerHelper.insertItemStacked(dest, s, false);
            int m = s.getCount() - left.getCount();
            if (m > 0) { inv.extractItem(i, m, false); moved += m; }
        }
        if (moved > 0) {
            status = WORKING;
            job("deliver");
            lvl.playSound(null, worldPosition, SoundEvents.BEE_LOOP, SoundSource.BLOCKS, 0.5f, 1.6f);
            if (dl == lvl) {
                // petite trainee lumineuse sur le trajet
                double dx = dp.getX() - worldPosition.getX(), dy = dp.getY() - worldPosition.getY(), dz = dp.getZ() - worldPosition.getZ();
                int n = (int) Math.min(40, Math.sqrt(dx * dx + dy * dy + dz * dz));
                for (int k = 0; k <= n; k++) {
                    double f = k / (double) Math.max(1, n);
                    lvl.sendParticles(ParticleTypes.END_ROD, worldPosition.getX() + 0.5 + dx * f, worldPosition.getY() + 1.5 + dy * f + Math.sin(f * Math.PI) * 4, worldPosition.getZ() + 0.5 + dz * f, 1, 0, 0, 0, 0);
                }
            }
        }
    }

    /** ascenseur : vrai s'il a assez d'energie pour un trajet (et la retire) */
    public boolean elevatorUse() { return energy.use(100); }

    private void assemble() {
        if (!formed) { status = STRUCTURE; progress = 0; return; }
        Recipes.Assembly a = Recipes.findAssembly(inv, 0, type.inputs, done);
        if (a == null) {
            progress = 0;
            status = Recipes.findAssembly(inv, 0, type.inputs, null) != null ? LOCKED : IDLE;
            return;
        }
        if (!fits(List.of(a.out()))) { status = FULL; return; }
        maxProgress = ticks(a.ticks());
        int rf = cost(a.rf());
        if (!energy.use(rf)) { status = NO_ENERGY; return; }
        rate = rf;
        status = WORKING;
        if (++progress >= maxProgress) {
            progress = 0;
            Recipes.consume(a, inv, 0, type.inputs);
            output(a.out().copy());
            points(3);
            job("assemble");
        }
    }

    private void recycleTick(ServerLevel lvl) {
        ItemStack in = inv.getStackInSlot(0);
        var recipe = Recipes.recycle(lvl, in);
        if (recipe == null) { progress = 0; status = in.isEmpty() ? IDLE : NO_INPUT; return; }
        List<ItemStack> outs = new ArrayList<>();
        for (Ingredient ing : recipe.getIngredients()) if (!ing.isEmpty() && ing.getItems().length > 0) outs.add(ing.getItems()[0].copyWithCount(1));
        if (!fits(outs)) { status = FULL; return; }
        maxProgress = ticks(80);
        int rf = cost(40);
        if (!energy.use(rf)) { status = NO_ENERGY; return; }
        rate = rf;
        status = WORKING;
        if (++progress >= maxProgress) {
            progress = 0;
            inv.extractItem(0, recipe.getResultItem(lvl.registryAccess()).getCount(), false);
            double keep = Math.min(1, 0.75 + yield);
            for (ItemStack o : outs) if (lvl.random.nextDouble() < keep) output(o);
            points(0.1);
            job("recycle");
        }
    }

    private void research() {
        maxProgress = ticks(200);
        int rf = cost(60);
        if (!energy.use(rf)) { status = NO_ENERGY; return; }
        if (progress == 0 && !boost && inv.getStackInSlot(0).is(Items.REDSTONE)) { inv.extractItem(0, 1, false); boost = true; }
        rate = rf;
        status = WORKING;
        progress += boost ? 2 : 1;
        if (progress >= maxProgress) { progress = 0; boost = false; points(1 + (lucky() ? 1 : 0)); job("research"); }
    }

    // ------------------------------------------------------------------ foreuse
    private static final int Q = 17;

    private void quarry(ServerLevel lvl) {
        if (qY == Integer.MIN_VALUE) qY = worldPosition.getY() - 1;
        if (qY < lvl.getMinBuildHeight()) { status = DONE; return; }
        maxProgress = Q * Q; progress = qIndex;
        int interval = Math.max(1, (int) Math.round(4 / speed));
        if (timer % interval != 0) return;
        int rf = cost(400);
        if (energy.stored() < rf) { status = NO_ENERGY; return; }
        ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
        for (int tries = 0; tries < 160; tries++) {
            if (qY < lvl.getMinBuildHeight()) { status = DONE; setChanged(); return; }
            BlockPos p = new BlockPos(worldPosition.getX() + qIndex % Q - Q / 2, qY, worldPosition.getZ() + qIndex / Q - Q / 2);
            BlockState s = lvl.getBlockState(p);
            if (!s.isAir() && s.getFluidState().isEmpty() && s.getDestroySpeed(lvl, p) >= 0 && lvl.getBlockEntity(p) == null) {
                List<ItemStack> drops = Block.getDrops(s, lvl, p, null, null, pick);
                if (!fits(drops)) { status = FULL; return; }
                drops.forEach(this::output);
                if (lucky()) drops.forEach(d -> { if (fits(List.of(d))) output(d.copy()); });
                lvl.levelEvent(2001, p, Block.getId(s));
                lvl.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                energy.use(rf);
                rate = rf;
                points(0.02);
                job("quarry");
                status = WORKING;
                advance();
                return;
            }
            advance();
        }
        status = WORKING;
    }

    private void advance() {
        qIndex++;
        if (qIndex >= Q * Q) { qIndex = 0; qY--; }
        setChanged();
    }

    // ------------------------------------------------------------------ ferme
    private void farm(ServerLevel lvl) {
        maxProgress = 81; progress = farmIndex;
        if (timer % 40 == 0 && inv.getStackInSlot(0).is(Items.BONE_MEAL) && energy.use(cost(50))) {
            for (int t = 0; t < 6; t++) {
                BlockPos p = worldPosition.offset(lvl.random.nextInt(9) - 4, 0, lvl.random.nextInt(9) - 4);
                BlockState s = lvl.getBlockState(p);
                if (s.getBlock() instanceof CropBlock c && !c.isMaxAge(s)) {
                    ItemStack bm = inv.getStackInSlot(0).copy();
                    if (BoneMealItem.growCrop(bm, lvl, p)) { inv.setStackInSlot(0, bm); lvl.levelEvent(1505, p, 0); break; }
                }
            }
        }
        int interval = Math.max(2, (int) Math.round(10 / speed));
        if (timer % interval != 0) return;
        int rf = cost(150);
        if (energy.stored() < rf) { status = NO_ENERGY; return; }
        status = WORKING;
        for (int tries = 0; tries < 9; tries++) {
            farmIndex = (farmIndex + 1) % 81;
            if (farmIndex == 40) continue;
            BlockPos p = worldPosition.offset(farmIndex % 9 - 4, 0, farmIndex / 9 - 4);
            int h = harvest(lvl, p);
            if (h == 1) { energy.use(rf); rate = rf; points(0.05); job("farm"); return; }
            if (h == -1) { status = FULL; return; }
        }
    }

    /** 1 = recolte, 0 = rien, -1 = plus de place */
    private int harvest(ServerLevel lvl, BlockPos p) {
        BlockState s = lvl.getBlockState(p);
        Block b = s.getBlock();
        if (b instanceof CropBlock c && c.isMaxAge(s)) {
            List<ItemStack> drops = new ArrayList<>(Block.getDrops(s, lvl, p, null));
            ItemStack seed = c.getCloneItemStack(lvl, p, s);
            removeOne(drops, seed);
            if (lucky()) drops.addAll(drops.stream().map(ItemStack::copy).toList());
            if (!fits(drops)) return -1;
            drops.forEach(this::output);
            lvl.levelEvent(2001, p, Block.getId(s));
            lvl.setBlock(p, c.getStateForAge(0), 3);
            return 1;
        }
        if (b instanceof NetherWartBlock && s.getValue(NetherWartBlock.AGE) >= 3) {
            List<ItemStack> drops = new ArrayList<>(Block.getDrops(s, lvl, p, null));
            removeOne(drops, new ItemStack(Items.NETHER_WART));
            if (!fits(drops)) return -1;
            drops.forEach(this::output);
            lvl.setBlock(p, s.setValue(NetherWartBlock.AGE, 0), 3);
            return 1;
        }
        if (b instanceof SweetBerryBushBlock && s.getValue(SweetBerryBushBlock.AGE) >= 3) {
            List<ItemStack> drops = List.of(new ItemStack(Items.SWEET_BERRIES, 2 + lvl.random.nextInt(2)));
            if (!fits(drops)) return -1;
            drops.forEach(this::output);
            lvl.setBlock(p, s.setValue(SweetBerryBushBlock.AGE, 1), 3);
            return 1;
        }
        if (s.is(Blocks.MELON) || s.is(Blocks.PUMPKIN)) return breakBlock(lvl, p, s);
        if ((b instanceof SugarCaneBlock || b instanceof CactusBlock || b instanceof BambooStalkBlock) && lvl.getBlockState(p.above()).is(b)) {
            int r = 0;
            for (int up = 4; up >= 1; up--) {
                BlockPos q = p.above(up);
                BlockState qs = lvl.getBlockState(q);
                if (qs.is(b)) { int k = breakBlock(lvl, q, qs); if (k == -1) return -1; r = 1; }
            }
            return r;
        }
        return 0;
    }

    private int breakBlock(ServerLevel lvl, BlockPos p, BlockState s) {
        List<ItemStack> drops = Block.getDrops(s, lvl, p, null);
        if (!fits(drops)) return -1;
        drops.forEach(this::output);
        lvl.levelEvent(2001, p, Block.getId(s));
        lvl.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        return 1;
    }

    private static void removeOne(List<ItemStack> drops, ItemStack seed) {
        if (seed.isEmpty()) return;
        for (int i = 0; i < drops.size(); i++) {
            ItemStack d = drops.get(i);
            if (ItemStack.isSameItem(d, seed)) {
                ItemStack c = d.copy(); c.shrink(1);
                if (c.isEmpty()) drops.remove(i); else drops.set(i, c);
                return;
            }
        }
    }

    // ------------------------------------------------------------------ ferme a monstres
    private Entity soulEntity;

    private void mobFarm(ServerLevel lvl) {
        ItemStack soul = inv.getStackInSlot(0);
        EntityType<?> et = SimpleItems.Soul.type(soul);
        if (et == null) { progress = 0; status = IDLE; return; }
        maxProgress = ticks(300);
        int rf = cost(80);
        if (!energy.use(rf)) { status = NO_ENERGY; return; }
        rate = rf;
        status = WORKING;
        if (++progress < maxProgress) return;
        progress = 0;
        if (soulEntity == null || soulEntity.getType() != et) soulEntity = et.create(lvl);
        if (!(soulEntity instanceof LivingEntity le)) return;
        le.setPos(worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5);
        LootTable table = lvl.getServer().getLootData().getLootTable(le.getLootTable());
        LootParams params = new LootParams.Builder(lvl)
                .withParameter(LootContextParams.THIS_ENTITY, le)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(worldPosition))
                .withParameter(LootContextParams.DAMAGE_SOURCE, lvl.damageSources().generic())
                .create(LootContextParamSets.ENTITY);
        List<ItemStack> loot = new ArrayList<>(table.getRandomItems(params));
        if (lucky()) loot.addAll(table.getRandomItems(params));
        if (!fits(loot)) { status = FULL; return; }
        loot.forEach(this::output);
        points(0.15);
        job("mob");
    }

    // ------------------------------------------------------------------ station de recharge
    private void charge() {
        int budget = Math.min(energy.stored(), 8000);
        boolean any = false;
        for (int i = 0; i < type.inputs && budget > 0; i++) {
            ItemStack s = inv.getStackInSlot(i);
            IEnergyStorage es = s.getCapability(ForgeCapabilities.ENERGY).orElse(null);
            if (es == null || !es.canReceive()) continue;
            int got = es.receiveEnergy(Math.min(budget, 4000), false);
            if (got > 0) { energy.use(got); budget -= got; rate += got; any = true; }
        }
        status = any ? WORKING : energy.stored() <= 0 ? NO_ENERGY : IDLE;
        if (any) setChanged();
    }

    // ------------------------------------------------------------------ tour Tesla
    private void tesla(ServerLevel lvl) {
        if (timer % 200 == 1 || teslaTargets.isEmpty() && timer % 40 == 1) findTeslaTargets(lvl);
        if (timer % 20 != 0) { if (status != WORKING) status = teslaTargets.isEmpty() ? NO_TARGET : status; return; }
        if (energy.stored() <= 0) { status = NO_ENERGY; return; }
        List<MachineBE> needy = new ArrayList<>();
        for (BlockPos p : teslaTargets)
            if (lvl.isLoaded(p) && lvl.getBlockEntity(p) instanceof MachineBE m && m.energy.space() > 0) needy.add(m);
        if (needy.isEmpty()) { status = teslaTargets.isEmpty() ? NO_TARGET : IDLE; return; }
        int budget = Math.min(energy.stored(), 4000 * 20);
        int each = budget / needy.size();
        int sent = 0;
        double sx = worldPosition.getX() + 0.5, sy = worldPosition.getY() + 1.7, sz = worldPosition.getZ() + 0.5;
        for (MachineBE m : needy) {
            int g = m.energy.add(each);
            sent += g;
            if (g > 0 && lvl.random.nextInt(3) == 0) arc(lvl, sx, sy, sz, m.worldPosition);
        }
        energy.use(sent);
        rate = sent / 20;
        status = sent > 0 ? WORKING : IDLE;
    }

    private void findTeslaTargets(ServerLevel lvl) {
        teslaTargets.clear();
        String dim = lvl.dimension().location().toString();
        Collection<TechData.P> owners = owner == null ? TechData.get().players.values() : List.of(TechData.get().of(owner));
        for (TechData.P p : owners)
            for (TechData.M m : p.machines) {
                if (!m.dim().equals(dim)) continue;
                BlockPos bp = m.blockPos();
                if (bp.equals(worldPosition) || bp.distSqr(worldPosition) > 32 * 32) continue;
                MachineType t = MachineType.byId(m.type());
                if (t == null || t.kind == MachineType.Kind.GENERATOR || t.kind == MachineType.Kind.TESLA || t.capacity <= 0) continue;
                teslaTargets.add(bp);
            }
    }

    private static void arc(ServerLevel lvl, double sx, double sy, double sz, BlockPos to) {
        double tx = to.getX() + 0.5, ty = to.getY() + 0.8, tz = to.getZ() + 0.5;
        int n = (int) Math.max(6, Math.sqrt((tx - sx) * (tx - sx) + (ty - sy) * (ty - sy) + (tz - sz) * (tz - sz)) * 2);
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            double j = (i == 0 || i == n) ? 0 : 0.25;
            lvl.sendParticles(ParticleTypes.ELECTRIC_SPARK, sx + (tx - sx) * t + (lvl.random.nextDouble() - 0.5) * j,
                    sy + (ty - sy) * t + (lvl.random.nextDouble() - 0.5) * j, sz + (tz - sz) * t + (lvl.random.nextDouble() - 0.5) * j, 1, 0, 0, 0, 0);
        }
        lvl.sendParticles(CYAN, tx, ty, tz, 4, 0.2, 0.2, 0.2, 0);
    }

    // ------------------------------------------------------------------ teleporteur
    public void link(String dim, BlockPos pos) {
        linkDim = dim;
        linkPos = pos.asLong();
        setChanged();
        if (level instanceof ServerLevel sl) syncClient(sl);
    }

    private void pad(ServerLevel lvl) {
        status = linked() ? IDLE : NO_LINK;
        if (!linked()) return;
        AABB box = new AABB(worldPosition.above()).inflate(0.1, 0.5, 0.1).move(0, -0.6, 0);
        List<ServerPlayer> on = lvl.getEntitiesOfClass(ServerPlayer.class, box, p -> !p.isSpectator());
        Set<UUID> present = new HashSet<>();
        for (ServerPlayer p : on) {
            present.add(p.getUUID());
            if (lvl.getGameTime() < cooldown.getOrDefault(p.getUUID(), 0L)) continue;
            int c = charging.merge(p.getUUID(), 1, Integer::sum);
            status = WORKING;
            progress = c; maxProgress = 40;
            if (c % 4 == 0) lvl.sendParticles(ParticleTypes.PORTAL, p.getX(), p.getY() + 1, p.getZ(), 20, 0.4, 0.8, 0.4, 0.4);
            if (c == 2) lvl.playSound(null, worldPosition, Reg.SND_TELEPORT.get(), SoundSource.BLOCKS, 0.6f, 0.7f);
            if (c >= 40) { charging.remove(p.getUUID()); teleport(lvl, p); }
        }
        charging.keySet().retainAll(present);
    }

    private void teleport(ServerLevel lvl, ServerPlayer p) {
        ServerLevel dest = lvl.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(linkDim)));
        if (dest == null) return;
        BlockPos tp = BlockPos.of(linkPos);
        boolean cross = dest != lvl;
        int cost = cross ? 50_000 : (int) Math.min(200_000, 2000 + Math.sqrt(tp.distSqr(worldPosition)) * 10);
        cost = cost(cost);
        if (energy.stored() < cost) {
            p.displayClientMessage(Component.literal("⚡ Énergie insuffisante : " + cost + " RF requis"), true);
            cooldown.put(p.getUUID(), lvl.getGameTime() + 40);
            return;
        }
        if (!(dest.getBlockEntity(tp) instanceof MachineBE other) || other.type != MachineType.TELEPORTER) {
            p.displayClientMessage(Component.literal("✖ Le téléporteur de destination n'existe plus"), true);
            linkPos = Long.MIN_VALUE;
            return;
        }
        energy.use(cost);
        lvl.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 60, 0.3, 1, 0.3, 0.2);
        p.teleportTo(dest, tp.getX() + 0.5, tp.getY() + 0.3, tp.getZ() + 0.5, p.getYRot(), p.getXRot());
        other.cooldown.put(p.getUUID(), dest.getGameTime() + 60);
        cooldown.put(p.getUUID(), lvl.getGameTime() + 60);
        dest.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 60, 0.3, 1, 0.3, 0.2);
        dest.playSound(null, tp, Reg.SND_TELEPORT.get(), SoundSource.BLOCKS, 0.8f, 1.4f);
    }

    // ================================================================== v9 : machines de la grande toile
    /** apparence choisie avec un kit de peinture ("" = d'origine) */
    public String skin = "";
    // lance-feux d'artifice
    public int fwMode;
    private int fwQueue, fwConfetti, fwCool;
    private boolean fwPowered;
    // sono
    public final List<String> urls = new ArrayList<>();
    public boolean playing, shuffle, screens = true;
    public int songIndex, volume = 80;
    public long songStart;
    /** client : la sono doit-elle jouer elle-meme le son (false si des ecrans WaterFrames s'en chargent) */
    public boolean clientSelfAudio = true;
    private int screenCount;
    /** hook client : appele quand une sono recoit ses donnees (rempli par le client) */
    public static java.util.function.Consumer<MachineBE> CLIENT_SOUND = b -> {};

    private void single(ServerLevel lvl) {
        ItemStack in = inv.getStackInSlot(0);
        var r = rebirth.tech.logic.Recipes9.single(type, in, done);
        if (r == null) {
            progress = 0;
            status = in.isEmpty() ? IDLE : rebirth.tech.logic.Recipes9.single(type, in, null) != null ? LOCKED : NO_INPUT;
            return;
        }
        if (in.getCount() < r.need()) { progress = 0; status = NO_INPUT; return; }
        if (!fits(r.out())) { status = FULL; return; }
        maxProgress = ticks(switch (type) { case ROLLING_MILL -> 70; case WIRE_DRAWER -> 60; default -> 120; });
        int rf = cost(switch (type) { case ROLLING_MILL -> 35; case WIRE_DRAWER -> 30; default -> 60; });
        if (!energy.use(rf)) { status = NO_ENERGY; return; }
        rate = rf;
        status = WORKING;
        if (++progress >= maxProgress) {
            progress = 0;
            inv.extractItem(0, r.need(), false);
            for (ItemStack o : r.out()) output(o.copy());
            points(0.15);
            job(type == MachineType.ROLLING_MILL ? "roll" : type == MachineType.WIRE_DRAWER ? "draw" : "refine");
        }
    }

    /** chaine de montage : 3 tapis roulants alignes derriere elle */
    public boolean lineFormed(Level l) {
        Direction back = front().getOpposite();
        for (int i = 1; i <= 3; i++) if (!l.getBlockState(worldPosition.relative(back, i)).is(Reg.CONVEYOR.get())) return false;
        return true;
    }

    private void combo(ServerLevel lvl) {
        if (type == MachineType.ASSEMBLY_LINE) {
            if (timer % 20 == 1) formed = lineFormed(lvl);
            if (!formed) { status = STRUCTURE; progress = 0; return; }
        }
        var c = rebirth.tech.logic.Recipes9.combo(type, inv, type.inputs, done);
        if (c == null) {
            progress = 0;
            status = rebirth.tech.logic.Recipes9.combo(type, inv, type.inputs, null) != null ? LOCKED : IDLE;
            return;
        }
        if (c.water() > 0 && tank < c.water()) { status = NO_WATER; return; }
        if (!fits(List.of(c.out()))) { status = FULL; return; }
        maxProgress = ticks(c.ticks());
        int rf = cost(c.rf());
        if (!energy.use(rf)) { status = NO_ENERGY; return; }
        rate = rf;
        status = WORKING;
        if (++progress >= maxProgress) {
            progress = 0;
            rebirth.tech.logic.Recipes9.consume(c, inv, type.inputs);
            tank -= c.water();
            output(c.out().copy());
            points(type == MachineType.ASSEMBLY_LINE ? 1.5 : 0.5);
            job(type == MachineType.CIRCUIT_FACTORY ? "circuits" : type == MachineType.CHEM_PLANT ? "chem" : "line");
        }
    }

    // ------------------------------------------------------------------ serre
    private boolean lampAbove(ServerLevel lvl) {
        for (int i = 1; i <= 3; i++) {
            BlockPos p = worldPosition.above(i);
            if (lvl.getBlockState(p).getLightEmission(lvl, p) >= 10) return true;
        }
        return false;
    }

    private void greenhouse(ServerLevel lvl) {
        ItemStack seed = inv.getStackInSlot(0);
        BlockState plant = rebirth.tech.logic.Recipes9.plant(seed, done);
        if (plant == null) {
            progress = 0;
            status = seed.isEmpty() ? IDLE : rebirth.tech.logic.Recipes9.plant(seed, null) != null ? LOCKED : NO_INPUT;
            return;
        }
        boolean lamp = done.contains("grow_lamps") && lampAbove(lvl);
        maxProgress = ticks(lamp ? 200 : 400);
        int rf = cost(40);
        if (!energy.use(rf)) { status = NO_ENERGY; return; }
        rate = rf;
        status = WORKING;
        if (++progress < maxProgress) return;
        List<ItemStack> out = new ArrayList<>(rebirth.tech.logic.Recipes9.harvest(lvl, worldPosition, seed, plant));
        boolean meal = inv.getStackInSlot(1).is(Items.BONE_MEAL);
        if (meal || lucky()) { List<ItemStack> more = new ArrayList<>(); for (ItemStack o : out) more.add(o.copy()); out.addAll(more); }
        if (!fits(out)) { status = FULL; progress = maxProgress; return; }
        progress = 0;
        if (meal) inv.extractItem(1, 1, false);
        out.forEach(this::output);
        points(0.1);
        job("greenhouse");
    }

    // ------------------------------------------------------------------ lance-feux d'artifice / confettis
    /** modes : 0 confettis, 1 fusee, 2 salve, 3 grand final */
    public static final String[] FW_NODES = {"confetti", "fw_rockets", "fw_salvo", "fw_finale"};
    public static final String[] FW_NAMES = {"Confettis", "Fusée", "Salve x5", "Grand final"};
    public static final String[] FW_SHORT = {"Confettis", "Fusée", "Salve", "Final"};
    private static final int[] FW_COUNT = {0, 1, 5, 16};

    private String fire(ServerPlayer who) {
        if (fwCool > 0) return "Le lanceur recharge (" + (fwCool / 20 + 1) + " s)";
        if (fwQueue > 0 || fwConfetti > 0) return "Un spectacle est déjà en cours";
        if (!done.contains(FW_NODES[fwMode])) return "Recherche requise : " + FW_NAMES[fwMode];
        int rf = cost(fwMode == 3 ? 20_000 : fwMode == 2 ? 8_000 : 2_000);
        if (energy.stored() < rf) return "Pas assez d'énergie (" + rf + " RF)";
        ItemStack ammo = inv.getStackInSlot(0);
        if (fwMode == 0) {
            if (!ammo.is(Items.PAPER)) return "Mets du papier pour les confettis";
            inv.extractItem(0, 1, false);
            fwConfetti = 8;
        } else {
            int n = FW_COUNT[fwMode];
            if (!ammo.is(Items.GUNPOWDER) || ammo.getCount() < n) return "Il faut " + n + " poudre(s) à canon";
            inv.extractItem(0, n, false);
            fwQueue = n;
        }
        energy.use(rf);
        fwCool = 80;
        job("show");
        setChanged();
        return null;
    }

    private void launcher(ServerLevel lvl) {
        if (fwCool > 0) fwCool--;
        boolean pw = lvl.hasNeighborSignal(worldPosition);
        if (pw && !fwPowered) fire(null);
        fwPowered = pw;
        status = fwQueue > 0 || fwConfetti > 0 ? WORKING : energy.stored() > 0 ? IDLE : NO_ENERGY;
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 1.1, z = worldPosition.getZ() + 0.5;
        if (fwConfetti > 0 && timer % 3 == 0) {
            fwConfetti--;
            for (int k = 0; k < 5; k++) {
                int c = dyeColor(lvl);
                var dust = new DustParticleOptions(new Vector3f(((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f), 1.4f);
                lvl.sendParticles(dust, x, y + 0.6, z, 14, 0.5, 1.4, 0.5, 0.15);
            }
            lvl.sendParticles(ParticleTypes.FIREWORK, x, y + 1.2, z, 10, 0.4, 0.8, 0.4, 0.12);
            if (fwConfetti == 7) lvl.playSound(null, worldPosition, SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.BLOCKS, 1f, 1.3f);
        }
        if (fwQueue > 0 && timer % (fwMode == 3 ? 5 : 8) == 0) {
            // limite anti-crash : jamais plus de 24 fusees en vol autour du lanceur
            int around = lvl.getEntitiesOfClass(net.minecraft.world.entity.projectile.FireworkRocketEntity.class, new AABB(worldPosition).inflate(96)).size();
            if (around >= 24) return;
            fwQueue--;
            ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
            CompoundTag fw = new CompoundTag();
            fw.putByte("Flight", (byte) (1 + lvl.random.nextInt(2)));
            net.minecraft.nbt.ListTag ex = new net.minecraft.nbt.ListTag();
            CompoundTag e = new CompoundTag();
            e.putByte("Type", (byte) lvl.random.nextInt(5));
            e.putIntArray("Colors", new int[]{dyeColor(lvl), dyeColor(lvl)});
            e.putIntArray("FadeColors", new int[]{dyeColor(lvl)});
            e.putBoolean("Trail", lvl.random.nextBoolean());
            e.putBoolean("Flicker", lvl.random.nextBoolean());
            ex.add(e);
            fw.put("Explosions", ex);
            rocket.getOrCreateTag().put("Fireworks", fw);
            double ox = fwMode >= 2 ? (lvl.random.nextDouble() - 0.5) * 0.6 : 0, oz = fwMode >= 2 ? (lvl.random.nextDouble() - 0.5) * 0.6 : 0;
            var ent = new net.minecraft.world.entity.projectile.FireworkRocketEntity(lvl, x + ox, y, z + oz, rocket);
            lvl.addFreshEntity(ent);
        }
    }

    private int dyeColor(ServerLevel lvl) {
        ItemStack d = inv.getStackInSlot(1);
        if (d.getItem() instanceof net.minecraft.world.item.DyeItem di && lvl.random.nextInt(3) != 0) return di.getDyeColor().getFireworkColor();
        int[] pal = {0xFF2E88, 0x22D3EE, 0xFACC15, 0x84F06A, 0xA78BFA, 0xFB923C, 0xFFFFFF};
        return pal[lvl.random.nextInt(pal.length)];
    }

    // ------------------------------------------------------------------ sono
    public int maxUrls() { return done.contains("playlist") ? 10 : 1; }

    public int radius() { return done.contains("big_sound") ? 64 : 32; }

    private void sound(ServerLevel lvl) {
        if (!playing) { status = energy.stored() > 0 ? IDLE : NO_ENERGY; return; }
        if (urls.isEmpty()) { playing = false; setChanged(); return; }
        if (!energy.use(cost(5))) { status = NO_ENERGY; playing = false; setChanged(); syncNow(lvl); return; }
        rate = cost(5);
        status = WORKING;
    }

    private void startSong(ServerLevel lvl, int idx) {
        if (urls.isEmpty()) return;
        songIndex = Math.floorMod(idx, urls.size());
        songStart = lvl.getGameTime();
        playing = true;
        screenCount = done.contains("screens_sync") && screens ? pushScreens(lvl, urls.get(songIndex), true) : 0;
        setChanged();
        syncNow(lvl);
    }

    private void stopSong(ServerLevel lvl) {
        playing = false;
        if (screenCount > 0) pushScreens(lvl, null, false);
        screenCount = 0;
        setChanged();
        syncNow(lvl);
    }

    private int nextIndex(ServerLevel lvl) {
        if (urls.size() <= 1) return 0;
        if (shuffle) { int n; do n = lvl.random.nextInt(urls.size()); while (n == songIndex); return n; }
        return songIndex + 1;
    }

    /** envoie le lien aux ecrans WaterFrames a moins de 16 blocs ; renvoie combien ont ete mis a jour */
    private int pushScreens(ServerLevel lvl, String url, boolean on) {
        int n = 0;
        int r = 16;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        java.util.Set<Long> seen = new java.util.HashSet<>();
        for (int cx = (worldPosition.getX() - r) >> 4; cx <= (worldPosition.getX() + r) >> 4; cx++)
            for (int cz = (worldPosition.getZ() - r) >> 4; cz <= (worldPosition.getZ() + r) >> 4; cz++) {
                if (!lvl.hasChunk(cx, cz)) continue;
                for (BlockEntity be : lvl.getChunk(cx, cz).getBlockEntities().values()) {
                    if (be.getBlockPos().distSqr(worldPosition) > r * r || !seen.add(be.getBlockPos().asLong())) continue;
                    if (rebirth.tech.compat.WaterCompat.setScreen(be, url, on)) n++;
                }
            }
        return n;
    }

    private void syncNow(ServerLevel lvl) { lastSync = Integer.MIN_VALUE; syncClient(lvl); }

    // ------------------------------------------------------------------ actions envoyees par l'interface
    public void config(ServerPlayer p, String action, CompoundTag a) {
        if (!(level instanceof ServerLevel lvl)) return;
        refreshMods();
        String err = null;
        switch (type) {
            case LAUNCHER -> {
                if (action.equals("mode")) { fwMode = Math.floorMod(a.getInt("v"), 4); setChanged(); syncNow(lvl); }
                else if (action.equals("fire")) err = fire(p);
            }
            case SOUND -> {
                switch (action) {
                    case "add" -> {
                        String u = a.getString("url").trim();
                        if (!(u.startsWith("http://") || u.startsWith("https://")) || u.length() > 300) err = "Colle un lien qui commence par https://";
                        else if (urls.size() >= maxUrls()) err = maxUrls() == 1 ? "1 seul lien : débloque « Playlists » pour en mettre 10" : "10 liens maximum";
                        else { urls.add(u); setChanged(); syncNow(lvl); }
                    }
                    case "remove" -> {
                        int i = a.getInt("i");
                        if (i >= 0 && i < urls.size()) {
                            urls.remove(i);
                            if (urls.isEmpty()) stopSong(lvl); else if (songIndex >= urls.size()) songIndex = 0;
                            setChanged(); syncNow(lvl);
                        }
                    }
                    case "play" -> { if (urls.isEmpty()) err = "Ajoute d'abord un lien"; else if (energy.stored() <= 0) err = "La sono n'a pas d'énergie"; else startSong(lvl, a.contains("i") ? a.getInt("i") : songIndex); }
                    case "stop" -> stopSong(lvl);
                    case "next" -> startSong(lvl, nextIndex(lvl));
                    case "prev" -> startSong(lvl, songIndex - 1);
                    case "shuffle" -> { if (!done.contains("playlist")) err = "Recherche requise : Playlists"; else { shuffle = !shuffle; setChanged(); syncNow(lvl); } }
                    case "screens" -> { if (!done.contains("screens_sync")) err = "Recherche requise : Synchro des écrans"; else { screens = !screens; setChanged(); if (playing) startSong(lvl, songIndex); else syncNow(lvl); } }
                    case "volume" -> { volume = Math.max(0, Math.min(100, a.getInt("v"))); setChanged(); syncNow(lvl); }
                    // un client a fini la chanson : on passe a la suivante (une seule fois par chanson)
                    case "ended" -> {
                        if (playing && a.getInt("i") == songIndex && lvl.getGameTime() - songStart > 100) {
                            if (urls.size() > 1) startSong(lvl, nextIndex(lvl)); else startSong(lvl, 0);
                        }
                    }
                    default -> {}
                }
            }
            case VENDING -> {
                if (action.equals("buy")) err = vend(p, a.getInt("i"));
            }
            default -> {}
        }
        if (err != null) p.displayClientMessage(Component.literal("✖ " + err).withStyle(net.minecraft.ChatFormatting.RED), true);
    }

    private String vend(ServerPlayer p, int idx) {
        var list = rebirth.tech.logic.Recipes9.products();
        if (idx < 0 || idx >= list.size()) return "Produit introuvable";
        var pr = list.get(idx);
        if (pr.node() != null && !done.contains(pr.node())) return "Ce produit n'est pas encore débloqué sur ce distributeur";
        if (!energy.use(100)) return "Le distributeur n'a plus d'énergie";
        if (!RebirthTech.plus()) return "REBIRTH+ est nécessaire (pièces)";
        if (!PlusBridge.spendCoins(p, pr.price(), "Distributeur : " + pr.name())) { energy.add(100); return "Il te faut " + pr.price() + " pièces"; }
        ItemStack got = new ItemStack(rebirth.tech.logic.Recipes9.item(pr.item()));
        if (!p.getInventory().add(got)) p.drop(got, false);
        level.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.8f, 0.8f);
        job("vend");
        return null;
    }

    /** change l'apparence (kit de peinture) */
    public void setSkin(String s) {
        skin = s == null ? "" : s;
        setChanged();
        if (level instanceof ServerLevel sl) syncNow(sl);
    }

    public Set<String> ownerDone() { return done; }

    // ------------------------------------------------------------------ sorties
    private boolean fits(List<ItemStack> stacks) {
        if (type.outputs <= 0) return false;
        ItemStackHandler sim = new ItemStackHandler(type.outputs);
        for (int i = 0; i < type.outputs; i++) sim.setStackInSlot(i, inv.getStackInSlot(type.inputs + i).copy());
        for (ItemStack s : stacks) {
            ItemStack left = s.copy();
            for (int i = 0; i < type.outputs && !left.isEmpty(); i++) left = sim.insertItem(i, left, false);
            if (!left.isEmpty()) return false;
        }
        return true;
    }

    private void output(ItemStack s) {
        ItemStack left = s.copy();
        for (int i = type.inputs; i < type.slots() && !left.isEmpty(); i++) left = inv.insertItem(i, left, false);
    }

    private void autoOutput(ServerLevel lvl) {
        for (int i = type.inputs; i < type.slots(); i++) {
            ItemStack s = inv.getStackInSlot(i);
            if (s.isEmpty()) continue;
            for (Direction d : Direction.values()) {
                if (s.isEmpty()) break;
                BlockPos n = worldPosition.relative(d);
                ItemStack left;
                if (Pipes.isPipe(lvl, n)) left = Pipes.route(lvl, n, s.copy(), worldPosition);
                else {
                    BlockEntity nb = lvl.getBlockEntity(n);
                    if (nb == null || nb instanceof MachineBE m && m.type == type) continue;
                    IItemHandler h = nb.getCapability(ForgeCapabilities.ITEM_HANDLER, d.getOpposite()).orElse(null);
                    if (h == null) continue;
                    left = ItemHandlerHelper.insertItemStacked(h, s.copy(), false);
                }
                if (left.getCount() != s.getCount()) { inv.setStackInSlot(i, left); s = left; }
            }
        }
    }

    // ------------------------------------------------------------------ synchro client (hologramme + animations)
    private int syncHash() {
        int pct = energy.capacity() <= 0 ? 0 : (int) (50L * energy.stored() / energy.capacity());
        int prog = maxProgress <= 0 ? 0 : 20 * progress / maxProgress;
        return Objects.hash(pct, prog, status, formed, linkPos, inv.getStackInSlot(0).getItem(), rate / 50, type == MachineType.PRINTER ? inv.getStackInSlot(1).getItem() : null,
                skin, fwMode, playing, songIndex, songStart, urls.size(), shuffle, screens, volume, screenCount);
    }

    private void syncClient(ServerLevel lvl) {
        int h = syncHash();
        if (h == lastSync) return;
        lastSync = h;
        lvl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = new CompoundTag();
        t.putInt("e", energy.stored());
        t.putInt("p", progress); t.putInt("mp", maxProgress); t.putInt("st", status); t.putInt("r", rate); t.putInt("tk", tank);
        t.putBoolean("f", formed);
        t.putBoolean("ln", linked());
        if (linked()) t.putLong("lp", linkPos);
        if (type == MachineType.PRINTER && !inv.getStackInSlot(1).isEmpty()) t.put("tpl", inv.getStackInSlot(1).copyWithCount(1).save(new CompoundTag()));
        if ((type == MachineType.GREENHOUSE || type == MachineType.ASSEMBLY_LINE) && !inv.getStackInSlot(0).isEmpty()) t.put("tpl", inv.getStackInSlot(0).copyWithCount(1).save(new CompoundTag()));
        if (!skin.isEmpty()) t.putString("sk", skin);
        writeV9(t);
        if (type == MachineType.MOB_FARM) {
            EntityType<?> et = SimpleItems.Soul.type(inv.getStackInSlot(0));
            if (et != null) t.putString("soul", BuiltInRegistries.ENTITY_TYPE.getKey(et).toString());
        }
        return t;
    }

    @Override
    public void handleUpdateTag(CompoundTag t) {
        energy.set(t.getInt("e"));
        progress = t.getInt("p"); maxProgress = t.getInt("mp"); status = t.getInt("st"); rate = t.getInt("r"); tank = t.getInt("tk");
        formed = t.getBoolean("f");
        clientLinked = t.getBoolean("ln");
        linkPos = t.contains("lp") ? t.getLong("lp") : Long.MIN_VALUE;
        clientTemplate = t.contains("tpl") ? ItemStack.of(t.getCompound("tpl")) : ItemStack.EMPTY;
        clientSoul = t.getString("soul");
        String before = skin;
        skin = t.getString("sk");
        readV9(t);
        if (level != null && level.isClientSide) {
            if (!before.equals(skin)) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 8);
            if (type == MachineType.SOUND) CLIENT_SOUND.accept(this);
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt) {
        if (pkt.getTag() != null) handleUpdateTag(pkt.getTag());
    }

    @Override
    public AABB getRenderBoundingBox() {
        int r = type.multiblock() ? type.radius() * 2 + 2 : 2;
        return new AABB(worldPosition).inflate(r);
    }

    // ------------------------------------------------------------------ capacites, sauvegarde, menu
    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) return itemCap.cast();
        if (cap == ForgeCapabilities.ENERGY) return (side == null ? energyNull : energyCaps.get(side)).cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemCap.invalidate();
        energyNull.invalidate();
        energyCaps.values().forEach(LazyOptional::invalidate);
    }

    @Override
    public void setBlockState(BlockState s) {
        Direction before = front();
        super.setBlockState(s);
        if (type.kind == MachineType.Kind.BATTERY && before != front()) {
            energyCaps.values().forEach(LazyOptional::invalidate);
            buildEnergyCaps();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.put("inv", inv.serializeNBT());
        t.put("upgrades", upgrades.serializeNBT());
        t.putInt("energy", energy.stored());
        t.putInt("tank", tank); t.putInt("progress", progress); t.putInt("burn", burn); t.putInt("burnMax", burnMax);
        t.putInt("qIndex", qIndex); t.putInt("qY", qY); t.putInt("farm", farmIndex); t.putBoolean("boost", boost);
        if (linked()) { t.putString("linkDim", linkDim); t.putLong("linkPos", linkPos); }
        if (owner != null) { t.putUUID("owner", owner); t.putString("ownerName", ownerName); }
        if (!skin.isEmpty()) t.putString("skin", skin);
        writeV9(t);
    }

    private void writeV9(CompoundTag t) {
        int mask = 0;
        if (type == MachineType.LAUNCHER) { for (int i = 0; i < 4; i++) if (done.contains(FW_NODES[i])) mask |= 1 << i; t.putInt("fwm", fwMode); }
        if (type == MachineType.VENDING) { var l = rebirth.tech.logic.Recipes9.products(); for (int i = 0; i < l.size(); i++) if (l.get(i).node() == null || done.contains(l.get(i).node())) mask |= 1 << i; }
        if (type == MachineType.SOUND) { if (done.contains("playlist")) mask |= 1; if (done.contains("screens_sync")) mask |= 2; }
        t.putInt("unl", mask);
        if (type == MachineType.SOUND) {
            net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
            for (String u : urls) l.add(net.minecraft.nbt.StringTag.valueOf(u));
            t.put("urls", l);
            t.putBoolean("pl", playing); t.putBoolean("shf", shuffle); t.putBoolean("scr", screens);
            t.putInt("six", songIndex); t.putInt("vol", volume); t.putLong("sst", songStart); t.putInt("scn", screenCount);
            t.putInt("rad", radius());
        }
    }

    /** client : ce que le proprietaire a debloque (modes, produits, options) */
    public int clientUnlocked;

    private void readV9(CompoundTag t) {
        clientUnlocked = t.getInt("unl");
        if (type == MachineType.LAUNCHER) fwMode = t.getInt("fwm");
        if (type == MachineType.SOUND) {
            urls.clear();
            net.minecraft.nbt.ListTag l = t.getList("urls", net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < l.size(); i++) urls.add(l.getString(i));
            playing = t.getBoolean("pl"); shuffle = t.getBoolean("shf"); screens = !t.contains("scr") || t.getBoolean("scr");
            songIndex = t.getInt("six"); volume = t.contains("vol") ? t.getInt("vol") : 80; songStart = t.getLong("sst"); screenCount = t.getInt("scn");
            clientSelfAudio = screenCount <= 0;
            clientRadius = t.contains("rad") ? t.getInt("rad") : 32;
        }
    }

    public int clientRadius = 32;

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        if (t.contains("inv")) inv.deserializeNBT(t.getCompound("inv"));
        if (t.contains("upgrades")) upgrades.deserializeNBT(t.getCompound("upgrades"));
        energy.set(t.getInt("energy"));
        tank = t.getInt("tank"); progress = t.getInt("progress"); burn = t.getInt("burn"); burnMax = t.getInt("burnMax");
        qIndex = t.getInt("qIndex"); qY = t.contains("qY") ? t.getInt("qY") : Integer.MIN_VALUE; farmIndex = t.getInt("farm");
        boost = t.getBoolean("boost");
        if (t.contains("linkPos")) { linkDim = t.getString("linkDim"); linkPos = t.getLong("linkPos"); }
        if (t.hasUUID("owner")) { owner = t.getUUID("owner"); ownerName = t.getString("ownerName"); }
        skin = t.getString("skin");
        readV9(t);
    }

    @Override
    public Component getDisplayName() { return Component.translatable("block.rebirthtech." + type.id); }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory pinv, Player player) {
        if (type == MachineType.TERMINAL) return new rebirth.tech.menu.TerminalMenu(id, pinv, worldPosition);
        return new MachineMenu(id, pinv, this, data);
    }

    public void dropContents(Level level) {
        for (int i = 0; i < inv.getSlots(); i++) Block.popResource(level, worldPosition, inv.getStackInSlot(i));
        for (int i = 0; i < UPGRADE_SLOTS; i++) Block.popResource(level, worldPosition, upgrades.getStackInSlot(i));
    }

    /** Statut lisible pour l'appli Usine : 2 = en marche, 1 = en attente, 0 = arretee. */
    public int light() { return status == WORKING ? 2 : status == IDLE || status == NIGHT || status == DONE ? 1 : 0; }
}
