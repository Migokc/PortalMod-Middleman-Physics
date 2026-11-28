package dev.sableprops;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUseContext;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SUpdateTileEntityPacket;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityType;
import net.minecraft.util.ActionResult;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.eventbus.api.IEventBus;

public final class HydraulicPiston extends Block {
    private static final String PENDING = "SablePistonFoot";
    private static final Map<World, Map<BlockPos, Tile>> MOUNTS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final VoxelShape MOUNT_OUTLINE = Block.func_208617_a(5, 0, 5, 11, 3, 11);
    private static HydraulicPiston block;
    private static TileEntityType<Tile> type;

    private HydraulicPiston() {
        super(Properties.func_200945_a(Material.field_151573_f).func_200942_a().func_200946_b()
            .func_200948_a(1, 5).func_200947_a(SoundType.field_185852_e));
        setRegistryName("sableprops", "hydraulic_piston");
    }

    static void register(IEventBus mod) {
        mod.addGenericListener(Block.class, (RegistryEvent.Register<Block> event) -> {
            block = new HydraulicPiston();
            event.getRegistry().register(block);
        });
        mod.addGenericListener(Item.class, (RegistryEvent.Register<Item> event) ->
            event.getRegistry().register(new PistonItem(block).setRegistryName(block.getRegistryName())));
        mod.addGenericListener(TileEntityType.class, (RegistryEvent.Register<TileEntityType<?>> event) -> {
            type = TileEntityType.Builder.func_223042_a(Tile::new, block).func_206865_a(null);
            event.getRegistry().register(type.setRegistryName(block.getRegistryName()));
        });
        MinecraftForge.EVENT_BUS.addListener(HydraulicPiston::unload);
    }

    private static void unload(WorldEvent.Unload event) {
        MOUNTS.remove(event.getWorld());
    }

    static BlockState state() { return block.func_176223_P(); }
    public static Tile at(World world, BlockPos pos) {
        Tile tile = MOUNTS.getOrDefault(world, Collections.emptyMap()).get(pos);
        return tile != null && !tile.func_145837_r() ? tile : null;
    }

    public static TileEntityType<Tile> type() {
        return type;
    }

    @Override
    public boolean hasTileEntity(BlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(BlockState state, IBlockReader world) {
        return new Tile();
    }

    @Override
    public BlockRenderType func_149645_b(BlockState state) {
        return BlockRenderType.INVISIBLE;
    }

    @Override
    public ActionResultType func_225533_a_(BlockState state, World world, BlockPos pos, PlayerEntity player,
        Hand hand, BlockRayTraceResult hit) {
        ItemStack tool = player.func_184586_b(hand);
        if (!Sculpture.wrench(tool) || player.func_175149_v()) {
            return ActionResultType.PASS;
        }
        if (!world.field_72995_K && player.field_71075_bZ.field_75101_c && world.func_175660_a(player, pos)
            && world.func_175660_a(player, new BlockPos(hit.func_216347_e())) && player.func_175151_a(pos, hit.func_216354_b(), tool)) {
            TileEntity tile = world.func_175625_s(pos);
            if (tile instanceof Tile) {
                DecorationNetwork.open((ServerPlayerEntity) player, (Tile) tile);
                net.portalmod.common.items.WrenchItem.playUseSound(world, hit.func_216347_e());
            }
        }
        return ActionResultType.func_233537_a_(world.field_72995_K);
    }

    @Override
    public VoxelShape func_220053_a(BlockState state, IBlockReader world, BlockPos pos, ISelectionContext context) {
        TileEntity tile = world.func_175625_s(pos);
        PistonPose pose = tile instanceof Tile ? ((Tile) tile).footPose() : null;
        if (pose == null) {
            return MOUNT_OUTLINE;
        }
        AxisAlignedBB foot = pose.footBounds();
        return pickingRegion(pos).func_72326_a(foot) ? VoxelShapes.func_197881_a(foot.func_72317_d(-pos.func_177958_n(),
            -pos.func_177956_o(), -pos.func_177952_p())) : MOUNT_OUTLINE;
    }

    private static AxisAlignedBB pickingRegion(BlockPos pos) {
        return new AxisAlignedBB(pos).func_186662_g(2);
    }

    public static boolean present(World world) {
        return !MOUNTS.getOrDefault(world, Collections.emptyMap()).isEmpty();
    }

    public static void visit(World world, java.util.function.Consumer<Tile> visitor) {
        for (Tile tile : MOUNTS.getOrDefault(world, Collections.emptyMap()).values())
            if (!tile.func_145837_r()) visitor.accept(tile);
    }

    /** Every loaded piston, regardless of which world the reader reports. */
    public static void visitAll(java.util.function.Consumer<Tile> visitor) {
        for (Map<BlockPos, Tile> tiles : MOUNTS.values())
            for (Tile tile : tiles.values())
                if (!tile.func_145837_r()) visitor.accept(tile);
    }

    public static void previewAttached(Sculpture.Tile sculpture, SculptureTransform preview, BiConsumer<Tile, PistonPose> render) {
        World world = sculpture.func_145831_w();
        for (Tile piston : MOUNTS.getOrDefault(world, Collections.emptyMap()).values()) {
            BlockPos anchor = sculpture.func_174877_v();
            if (!piston.attachedTo(anchor)) {
                continue;
            }
            PistonPose pose = piston.pose(tile -> tile == sculpture ? tile.frame(preview) : tile.frame());
            if (pose != null) {
                render.accept(piston, pose);
            }
        }
    }

    public static BlockRayTraceResult traceFoot(World world, Vector3d from, Vector3d to, double limit) {
        AxisAlignedBB ray = new AxisAlignedBB(from, to).func_186662_g(.001);
        BlockRayTraceResult nearest = null;
        double distance = limit;
        for (Tile tile : MOUNTS.getOrDefault(world, Collections.emptyMap()).values()) {
            BlockPos site = tile.func_174877_v();
            if (tile.func_145837_r() || !tile.getRenderBoundingBox().func_72326_a(ray)) continue;
            PistonPose pose = tile.pose();
            if (pose == null) continue;
            for (PanelFrame frame : pose.frames()) {
                if (!frame.bounds().func_72326_a(ray)) continue;
                Vector3d localFrom = frame.localPoint(from), localTo = frame.localPoint(to);
                BlockRayTraceResult local = VoxelShapes.func_197881_a(frame.localBox).func_212433_a(localFrom, localTo, BlockPos.field_177992_a);
                if (local == null) continue;
                Vector3d point = frame.center.func_178787_e(PropGeometry.rotate(frame.rotation, local.func_216347_e()));
                double gap = from.func_72436_e(point);
                if (gap < distance) {
                    Vector3d normal = PropGeometry.rotate(frame.rotation, Vector3d.func_237491_b_(local.func_216354_b().func_176730_m()));
                    nearest = new Hit(tile, point, Direction.func_210769_a(normal.field_72450_a, normal.field_72448_b, normal.field_72449_c));
                    distance = gap;
                }
            }
        }
        return nearest;
    }

    public static final class Hit extends BlockRayTraceResult {
        public final Tile tile;
        Hit(Tile tile, Vector3d point, Direction side) {
            super(point, side, tile.func_174877_v(), false); this.tile = tile;
        }
    }

    static void breakMount(ServerPlayerEntity player, Tile tile, Vector3d point) {
        if (tile.object == null) { player.field_71134_c.func_180237_b(tile.func_174877_v()); return; }
        if (!player.field_71075_bZ.field_75098_d) {
            ItemStack stack = copy(tile, true);
            Block.func_180635_a(player.field_70170_p, new BlockPos(point), stack);
        }
        player.field_70170_p.func_184133_a(null, new BlockPos(point), SoundType.field_185852_e.func_185845_c(), SoundCategory.BLOCKS, 1, .8f);
        tile.object.func_70106_y();
    }

    public static ItemStack copy(Tile tile, boolean nbt) {
        ItemStack stack = new ItemStack(block);
        if (nbt) {
            CompoundNBT settings = tile.func_189517_E_();
            settings.func_74757_a("RealSpace", tile.realSpace());
            stack.func_196082_o().func_218657_a("BlockEntityTag", settings);
        }
        return stack;
    }

    public static BlockState stepSound(net.minecraft.entity.Entity entity) {
        if (!entity.func_233570_aj_()) return null;
        AxisAlignedBB body=entity.func_174813_aQ();
        for (Tile tile:MOUNTS.getOrDefault(entity.field_70170_p,Collections.emptyMap()).values()) {
            if (!tile.collisions || tile.collisionFrames==null) continue;
            for(PanelFrame part:tile.collisionFrames) {
                if(!part.bounds().func_72326_a(body.func_186662_g(.08))) continue;
                double top=part.sculptureRiderTop(body);
                if(Double.isFinite(top) && Math.abs(top-body.field_72338_b)<.08) return state();
            }
        }
        return null;
    }

    public static boolean handles(ItemStack stack) {
        return stack.func_77973_b() instanceof PistonItem;
    }

    static void useOnSculpture(ServerPlayerEntity player, ItemStack stack, Sculpture.Hit hit) {
        select(player, stack, PistonAnchor.from(hit, player.func_225608_bj_()));
    }

    public static PistonPose preview(PlayerEntity player, ItemStack stack, BlockRayTraceResult hit) {
        World world = player.field_70170_p;
        CompoundNBT copied=stack.func_179543_a("BlockEntityTag");
        int width=copied!=null && copied.func_74764_b("FootWidth")?copied.func_74762_e("FootWidth"):PistonPose.DEFAULT_WIDTH;
        int ends=copied==null?0:Math.max(0,Math.min(3,copied.func_74762_e("Ends")));
        double stretch=copied!=null && copied.func_74764_b("R1Stretch")?copied.func_74769_h("R1Stretch"):PistonPose.DEFAULT_STRETCH;
        boolean snap = player.func_225608_bj_();
        PistonAnchor candidate = hit == null ? null : PistonAnchor.from(world, hit, snap);
        PistonPose.Surface target = candidate == null ? null : candidate.resolve(world);
        PistonAnchor foot = pending(stack, world);
        if (foot == null) {
            return target == null ? null : new PistonPose(target, null,width,ends,stretch);
        }
        PistonPose.Surface start = foot.resolve(world);
        if (start == null) {
            return null;
        }
        return new PistonPose(start, target != null && differentPoints(start, target) ? target : null,width,ends,stretch);
    }

    private static void select(ServerPlayerEntity player, ItemStack stack, PistonAnchor clicked) {
        if (clicked == null) {
            return;
        }
        World world = player.field_70170_p;
        PistonPose.Surface target = clicked.resolve(world);
        if (target == null || !canEdit(player, stack, clicked, target)) {
            return;
        }
        double reach = player.func_110148_a(ForgeMod.REACH_DISTANCE.get()).func_111126_e() + .5;
        if (player.func_174824_e(1).func_72436_e(target.point) > reach * reach) {
            return;
        }
        PistonAnchor foot = pending(stack, world);
        if (foot == null) {
            CompoundNBT tag = clicked.write();
            tag.func_74778_a("Dimension", GelHelperNetwork.worldId(world).toString());
            stack.func_196082_o().func_218657_a(PENDING, tag);
            message(player, "select_head");
            return;
        }

        PistonPose.Surface start = foot.resolve(world);
        if (start == null || !canEdit(player, stack, foot, start)) {
            message(player, "missing_foot");
            return;
        }
        if (!differentPoints(start, target)) {
            message(player, "span");
            return;
        }
        Direction facing = Direction.func_210769_a(start.normal.field_72450_a, start.normal.field_72448_b, start.normal.field_72449_c);
        BlockPos site = PistonMountSite.find(start, foot.block, facing, candidate -> !World.func_217405_b(candidate.func_177956_o())
            && world.isAreaLoaded(candidate, 0)
            && (world.func_175623_d(candidate) || !world.func_204610_c(candidate).func_206888_e())
            && at(world, candidate) == null && Sculpture.at(world, candidate) == null && world.func_175660_a(player, candidate) && player.func_175151_a(candidate, facing, stack));
        if (site == null) {
            message(player, "blocked_foot");
            return;
        }
        CompoundNBT copied=stack.func_179543_a("BlockEntityTag");
        if (!world.func_204610_c(site).func_206888_e() || copied!=null && copied.func_74764_b("RealSpace") && !copied.func_74767_n("RealSpace")) {
            Tile template = new Tile();
            template.func_226984_a_(world, site);
            template.foot = foot; template.head = clicked;
            template.copySettings(copied);
            WorldObject object = WorldObject.create(world, template, template.func_189517_E_());
            if (!world.func_217376_c(object)) {
                object.func_70106_y(); message(player, "placement_failed"); return;
            }
            stack.func_196082_o().func_82580_o(PENDING);
            if (!player.field_71075_bZ.field_75098_d) stack.func_190918_g(1);
            world.func_184133_a(null, site, SoundType.field_185852_e.func_185841_e(), SoundCategory.BLOCKS, 1, .8f);
            message(player, "placed");
            return;
        }
        BlockSnapshot before = BlockSnapshot.create(world.func_234923_W_(), world, site);
        BlockState placed = block.func_176223_P();
        if (!world.func_180501_a(site, placed, 3)) {
            message(player, "blocked_foot");
            return;
        }
        TileEntity tile = world.func_175625_s(site);
        if (!(tile instanceof Tile) || ForgeEventFactory.onBlockPlace(player, before, facing)) {
            before.restore(true, false);
            message(player, "placement_failed");
            return;
        }
        ((Tile) tile).copySettings(copied);
        ((Tile) tile).mount(foot, clicked);
        SoundType sound = placed.getSoundType(world, site, player);
        world.func_184133_a(null, site, sound.func_185841_e(), SoundCategory.BLOCKS, 1, .8f);
        stack.func_196082_o().func_82580_o(PENDING);
        if (!player.field_71075_bZ.field_75098_d) {
            stack.func_190918_g(1);
        }
        message(player, "placed");
    }

    private static PistonAnchor pending(ItemStack stack, World world) {
        CompoundNBT saved = stack.func_179543_a(PENDING);
        return saved != null && GelHelperNetwork.worldId(world).toString().equals(saved.func_74779_i("Dimension"))
            ? PistonAnchor.read(saved) : null;
    }

    private static boolean differentPoints(PistonPose.Surface foot, PistonPose.Surface head) {
        return foot.point.func_72436_e(head.point) >= 1e-8;
    }

    private static boolean canEdit(ServerPlayerEntity player, ItemStack stack, PistonAnchor anchor, PistonPose.Surface surface) {
        return !player.func_175149_v() && player.field_71075_bZ.field_75101_c
            && player.field_70170_p.func_175660_a(player, anchor.block)
            && player.field_70170_p.func_175660_a(player, new BlockPos(surface.point))
            && player.func_175151_a(anchor.block, anchor.side, stack);
    }

    private static boolean cancelSelection(PlayerEntity player, ItemStack stack) {
        if (!player.func_225608_bj_() || stack.func_179543_a(PENDING) == null) {
            return false;
        }
        if (!player.field_70170_p.field_72995_K) {
            stack.func_196082_o().func_82580_o(PENDING);
            message(player, "cancelled");
        }
        return true;
    }

    private static void message(PlayerEntity player, String key) {
        player.func_146105_b(new TranslationTextComponent("message.sableprops.hydraulic_piston." + key), true);
    }

    private static final class PistonItem extends BlockItem {
        PistonItem(Block block) {
            super(block, new Item.Properties().func_200916_a(GelHelper.TAB));
        }

        @Override
        public ActionResultType onItemUseFirst(ItemStack stack, ItemUseContext context) {
            PlayerEntity player = context.func_195999_j();
            if (player == null || player.func_175149_v()) {
                return ActionResultType.PASS;
            }
            if (player instanceof ServerPlayerEntity) {
                PistonAnchor target = PistonAnchor.from(context.func_195991_k(), PistonAnchor.blockClick(context), player.func_225608_bj_());
                select((ServerPlayerEntity) player, stack, target);
            }
            return ActionResultType.func_233537_a_(context.func_195991_k().field_72995_K);
        }

        @Override
        public ActionResultType func_195939_a(ItemUseContext context) {
            return onItemUseFirst(context.func_195996_i(), context);
        }

        @Override
        public ActionResult<ItemStack> func_77659_a(World world, PlayerEntity player, Hand hand) {
            ItemStack stack = player.func_184586_b(hand);
            return cancelSelection(player, stack)
                ? new ActionResult<>(ActionResultType.func_233537_a_(world.field_72995_K), stack)
                : super.func_77659_a(world, player, hand);
        }
    }

    public static final class Tile extends TileEntity implements net.minecraft.tileentity.ITickableTileEntity {
        private PistonAnchor foot;
        private PistonAnchor head;
        private int footWidth = PistonPose.DEFAULT_WIDTH;
        private double r1Stretch=PistonPose.DEFAULT_STRETCH;

        WorldObject object;
        private boolean collisions;
        private boolean lights;
        private int ends;
        private java.util.List<PanelFrame> collisionFrames;
        Tile() {
            super(type);
        }

        public int width() { return footWidth; }
        public double r1Stretch() { return r1Stretch; }
        void r1Stretch(double value) { r1Stretch=PistonPose.clampStretch(value); func_73660_a(); sync(); }
        public int ends() { return ends; }
        public boolean collisions() { return collisions; }
        public boolean lights() { return lights; }
        void lights(boolean value) {
            lights = value;
            func_73660_a();
            sync();
            DecorationLights.sync(this);
        }
        public boolean realSpace() { return object == null; }
        private void copySettings(CompoundNBT tag) {
            if (tag==null) return;
            if(tag.func_74764_b("FootWidth")) footWidth=PistonPose.clampWidth(tag.func_74762_e("FootWidth"));
            r1Stretch=tag.func_74764_b("R1Stretch")?PistonPose.clampStretch(tag.func_74769_h("R1Stretch")):PistonPose.DEFAULT_STRETCH;
            collisions=tag.func_74767_n("Collisions");
            lights=tag.func_74767_n("Lights");
            ends=Math.max(0,Math.min(3,tag.func_74762_e("Ends")));
        }
        @Override public BlockState func_195044_w() { return object == null ? super.func_195044_w() : state(); }
        void configure(int width, boolean solid, int layout) {
            footWidth = PistonPose.clampWidth(width);
            collisions = solid;
            ends = Math.max(0, Math.min(3, layout));
            func_73660_a(); sync();
        }
        @Override public void func_73660_a() {
            if (!collisions && !lights) {
                if (collisionFrames != null) PanelMotion.remove(func_145831_w(), func_174877_v());
                collisionFrames = null;
                return;
            }
            PistonPose pose = pose();
            java.util.List<PanelFrame> next = pose == null ? java.util.Collections.emptyList() : pose.frames();
            if (!sameFrames(collisionFrames, next)) {
                if (collisions) PanelMotion.trackPiston(func_145831_w(), func_174877_v(), collisionFrames, next);
                if (lights) DecorationLights.sync(this, next);
                collisionFrames = next;
            }
        }
        private static boolean sameFrames(java.util.List<PanelFrame> a, java.util.List<PanelFrame> b) {
            if (a == null || a.size() != b.size()) return false;
            for (int i = 0; i < a.size(); i++) {
                PanelFrame x = a.get(i), y = b.get(i);
                if (!x.center.equals(y.center) || !x.rotation.equals(y.rotation) || !x.localBox.equals(y.localBox)) return false;
            }
            return true;
        }

        @Override
        public void onLoad() {
            MOUNTS.computeIfAbsent(func_145831_w(), world -> new HashMap<>()).put(func_174877_v().func_185334_h(), this);
            collisionFrames = null; func_73660_a();
        }

        @Override
        public void onChunkUnloaded() {
            untrack();
            super.onChunkUnloaded();
        }

        @Override
        public void func_145843_s() {
            untrack();
            super.func_145843_s();
        }

        private void untrack() {
            Map<BlockPos, Tile> mounts = MOUNTS.get(func_145831_w());
            if (mounts != null) {
                if (mounts.remove(func_174877_v(), this)) PanelMotion.remove(func_145831_w(), func_174877_v());
            }
            DecorationLights.unregister(this);
        }

        private PistonPose footPose() {
            World world = func_145831_w();
            PistonPose.Surface start = world == null || foot == null ? null : foot.resolve(world);
            return start == null ? null : new PistonPose(start, null, footWidth, ends,r1Stretch);
        }

        private void mount(PistonAnchor foot, PistonAnchor head) {
            this.foot = foot;
            this.head = head;
            sync();
        }

        private void sync() {
            if (object != null) { object.sync(); return; }
            func_70296_d();
            func_145831_w().func_184138_a(func_174877_v(), func_195044_w(), func_195044_w(), 3);
        }

        public PistonPose pose() {
            return pose(Sculpture.Tile::frame);
        }

        public PistonPose pose(float partial) {
            return pose(tile -> tile.frame(partial));
        }

        private boolean attachedTo(BlockPos pos) {
            return foot != null && foot.sculpture && foot.block.equals(pos) || head != null && head.sculpture && head.block.equals(pos);
        }

        private PistonPose pose(Function<Sculpture.Tile, PanelFrame> sample) {
            World world = func_145831_w();
            if (world == null || foot == null || head == null) {
                return null;
            }
            PistonPose.Surface start = foot.resolve(world, sample);
            return start == null ? null : new PistonPose(start, head.resolve(world, sample), footWidth, ends,r1Stretch);
        }

        @Override
        public AxisAlignedBB getRenderBoundingBox() {
            PistonPose pose = pose();
            AxisAlignedBB home = new AxisAlignedBB(func_174877_v());
            if (pose == null) {
                return home;
            }
            AxisAlignedBB swept = pose.headJoint == null ? pose.footBounds()
                : new AxisAlignedBB(pose.footJoint, pose.headJoint).func_186662_g(.5 * Math.max(1, pose.widthScale()));
            return home.func_111270_a(swept);
        }

        @Override
        public double func_145833_n() {
            AxisAlignedBB bounds = getRenderBoundingBox();
            double reach = 64 + Math.max(bounds.func_216364_b(), Math.max(bounds.func_216360_c(), bounds.func_216362_d()));
            return reach * reach;
        }

        @Override
        public CompoundNBT func_189515_b(CompoundNBT tag) {
            super.func_189515_b(tag);
            tag.func_74768_a("FootWidth", footWidth);
            tag.func_74780_a("R1Stretch",r1Stretch);
            tag.func_74757_a("Collisions", collisions);
            tag.func_74757_a("Lights", lights);
            tag.func_74768_a("Ends", ends);
            if (foot != null && head != null) {
                tag.func_218657_a("Foot", foot.write());
                tag.func_218657_a("Head", head.write());
            }
            return tag;
        }

        @Override
        public void func_230337_a_(BlockState state, CompoundNBT tag) {
            super.func_230337_a_(state, tag);
            collisions = tag.func_74767_n("Collisions");
            boolean wasLit = lights;
            lights = tag.func_74767_n("Lights");
            ends = Math.max(0, Math.min(3, tag.func_74762_e("Ends")));
            footWidth = tag.func_150297_b("FootWidth", 99) ? PistonPose.clampWidth(tag.func_74762_e("FootWidth")) : PistonPose.DEFAULT_WIDTH;
            r1Stretch=tag.func_74764_b("R1Stretch")?PistonPose.clampStretch(tag.func_74769_h("R1Stretch")):PistonPose.DEFAULT_STRETCH;
            foot = PistonAnchor.read(tag.func_74775_l("Foot"));
            head = PistonAnchor.read(tag.func_74775_l("Head"));
            if (wasLit != lights) DecorationLights.sync(this);
        }

        @Override
        public CompoundNBT func_189517_E_() {
            return func_189515_b(new CompoundNBT());
        }

        @Override
        public SUpdateTileEntityPacket func_189518_D_() {
            return new SUpdateTileEntityPacket(func_174877_v(), 0, func_189517_E_());
        }

        @Override
        public void onDataPacket(NetworkManager network, SUpdateTileEntityPacket packet) {
            func_230337_a_(func_195044_w(), packet.func_148857_g());
        }
    }
}
