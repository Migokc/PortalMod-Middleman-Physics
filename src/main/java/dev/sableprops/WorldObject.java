package dev.sableprops;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityClassification;
import net.minecraft.entity.EntityType;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.IPacket;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.EntityLeaveWorldEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.network.NetworkHooks;

/** Saved, tracked backing for a decoration which does not own a block cell. */
public final class WorldObject extends Entity {
    private static final DataParameter<CompoundNBT> DATA = EntityDataManager.func_187226_a(WorldObject.class, DataSerializers.field_192734_n);
    public static EntityType<WorldObject> type;
    private TileEntity tile;

    static void register(IEventBus mod, IEventBus forge) {
        mod.addGenericListener(EntityType.class, (RegistryEvent.Register<EntityType<?>> event) -> {
            type = EntityType.Builder.<WorldObject>func_220322_a(WorldObject::new, EntityClassification.MISC)
                // This entity owns the decoration's NBT; it must participate in chunk saves.
                .func_220321_a(.01f, .01f).func_233606_a_(16).func_233608_b_(20).func_220320_c()
                .func_206830_a("sableprops:world_object");
            event.getRegistry().register(type.setRegistryName("sableprops", "world_object"));
        });
        forge.addListener((EntityLeaveWorldEvent event) -> {
            if (event.getEntity() instanceof WorldObject) ((WorldObject) event.getEntity()).detach();
        });
        forge.addListener((EntityJoinWorldEvent event) -> {
            if (event.getEntity() instanceof WorldObject) ((WorldObject) event.getEntity()).attach();
        });
    }

    private WorldObject(EntityType<? extends WorldObject> type, World world) {
        super(type, world);
        field_70145_X = true;
        func_189654_d(true);
        func_184224_h(true);
    }

    public TileEntity tile() { return tile; }

    @Override public void func_70107_b(double x, double y, double z) {
        super.func_70107_b(x, y, z);
        // This stationary backing skips ordinary entity movement; never interpolate it from a stale origin.
        field_70142_S = field_70169_q = x;
        field_70137_T = field_70167_r = y;
        field_70136_U = field_70166_s = z;
    }

    public static WorldObject owner(TileEntity tile) {
        return tile instanceof Sculpture.Tile ? ((Sculpture.Tile) tile).object
            : tile instanceof HydraulicPiston.Tile ? ((HydraulicPiston.Tile) tile).object : null;
    }

    static BlockState state(TileEntity tile) {
        return tile instanceof Sculpture.Tile ? Sculpture.state() : HydraulicPiston.state();
    }

    static boolean space(TileEntity tile, boolean real) {
        World world = tile.func_145831_w();
        if (world == null || world.field_72995_K || real == (owner(tile) == null)) return false;
        BlockPos pos = tile.func_174877_v();
        CompoundNBT saved = tile.func_189517_E_();
        if (real) {
            // Never replace a block or drain liquid to restore an anchor.
            if (!world.func_175623_d(pos) || world.func_175625_s(pos) != null) return false;
            if (!world.func_180501_a(pos, state(tile), 3)) return false;
            TileEntity restored = world.func_175625_s(pos);
            if (restored == null || restored.getClass() != tile.getClass()) {
                world.func_180501_a(pos, Blocks.field_150350_a.func_176223_P(), 3);
                return false;
            }
            owner(tile).func_70106_y();
            restored.func_230337_a_(state(tile), saved);
            restored.onLoad();
            restored.func_70296_d();
            world.func_184138_a(pos, state(tile), state(tile), 3);
            return true;
        }
        if (world.func_175625_s(pos) != tile) return false;
        // Add the persistent replacement before removing the original. Roll back if spawning is refused.
        WorldObject object = create(world, tile, saved);
        if (!world.func_217376_c(object)) { object.detach(); tile.onLoad(); return false; }
        if (!world.func_180501_a(pos, Blocks.field_150350_a.func_176223_P(), 3)) {
            object.func_70106_y(); tile.onLoad(); return false;
        }
        object.attach();
        return true;
    }

    static WorldObject create(World world, TileEntity template, CompoundNBT saved) {
        WorldObject object = new WorldObject(type, world);
        BlockPos pos = template.func_174877_v();
        object.func_70107_b(pos.func_177958_n(), pos.func_177956_o(), pos.func_177952_p());
        CompoundNBT data = new CompoundNBT();
        data.func_74757_a("Sculpture", template instanceof Sculpture.Tile);
        data.func_218657_a("Tile", saved);
        object.func_184212_Q().func_187227_b(DATA, data);
        object.load(data);
        return object;
    }

    void sync() {
        if (tile == null) return;
        CompoundNBT data = new CompoundNBT();
        data.func_74757_a("Sculpture", tile instanceof Sculpture.Tile);
        data.func_218657_a("Tile", tile.func_189517_E_());
        func_184212_Q().func_187227_b(DATA, data);
    }

    private void load(CompoundNBT data) {
        if (!data.func_150297_b("Tile", 10)) return;
        boolean sculpture = data.func_74767_n("Sculpture");
        CompoundNBT saved = data.func_74775_l("Tile");
        BlockPos pos = new BlockPos(saved.func_74762_e("x"), saved.func_74762_e("y"), saved.func_74762_e("z"));
        if (tile == null || sculpture != (tile instanceof Sculpture.Tile)) {
            detach();
            tile = sculpture ? new Sculpture.Tile() : new HydraulicPiston.Tile();
            if (sculpture) ((Sculpture.Tile) tile).object = this;
            else ((HydraulicPiston.Tile) tile).object = this;
        }
        tile.func_226984_a_(field_70170_p, pos);
        tile.func_230337_a_(state(tile), saved);
        attach();
    }

    private void attach() { if (tile != null) { tile.func_145829_t(); tile.onLoad(); } }
    private void detach() { if (tile != null) tile.onChunkUnloaded(); }
    @Override public void func_70106_y() { detach(); super.func_70106_y(); }
    @Override protected void func_70088_a() { func_184212_Q().func_187214_a(DATA, new CompoundNBT()); }
    @Override public void func_184206_a(DataParameter<?> key) {
        super.func_184206_a(key);
        if (DATA.equals(key) && field_70170_p.field_72995_K) load(func_184212_Q().func_187225_a(DATA));
    }
    @Override public void func_70071_h_() {
        field_70142_S = field_70169_q = func_226277_ct_();
        field_70137_T = field_70167_r = func_226278_cu_();
        field_70136_U = field_70166_s = func_226281_cx_();
        if (tile == null) load(func_184212_Q().func_187225_a(DATA));
        if (tile instanceof Sculpture.Tile) ((Sculpture.Tile) tile).func_73660_a();
        if (tile instanceof HydraulicPiston.Tile) ((HydraulicPiston.Tile) tile).func_73660_a();
    }
    @Override protected void func_213281_b(CompoundNBT tag) {
        sync(); tag.func_218657_a("Decoration", func_184212_Q().func_187225_a(DATA));
    }
    @Override protected void func_70037_a(CompoundNBT tag) {
        CompoundNBT data = tag.func_74775_l("Decoration");
        func_184212_Q().func_187227_b(DATA, data); load(data);
    }
    @Override public IPacket<?> func_213297_N() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override public boolean func_70067_L() { return false; }
    @Override public boolean func_70104_M() { return false; }
    @Override public boolean func_70097_a(net.minecraft.util.DamageSource damage, float amount) { return false; }
    @Override public boolean func_70112_a(double distance) { return tile != null && distance < tile.func_145833_n(); }
    @Override public net.minecraft.util.math.AxisAlignedBB func_184177_bl() {
        return tile == null ? super.func_184177_bl() : tile.getRenderBoundingBox();
    }
}
