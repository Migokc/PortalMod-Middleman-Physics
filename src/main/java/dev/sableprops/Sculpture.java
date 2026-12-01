package dev.sableprops;

import java.util.Collections;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.entity.ai.attributes.ModifiableAttributeInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.item.BlockItem;
import net.minecraft.item.BlockItemUseContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUseContext;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SUpdateTileEntityPacket;
import net.minecraft.network.play.server.SPlaySoundEffectPacket;
import net.minecraft.state.Property;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.ITickableTileEntity;
import net.minecraft.tileentity.TileEntityType;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.ForgeRegistries;
import net.portalmod.common.items.WrenchItem;
import net.portalmod.common.sorted.antline.indicator.IndicatorActivated;
import net.portalmod.common.sorted.gel.AbstractGelBlock;

public final class Sculpture extends Block {
    private static final Map<World, Map<BlockPos, Tile>> SCULPTURES = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Direction[] SIDES = Direction.values();
    private static Sculpture block;
    private static TileEntityType<Tile> tileType;

    private Sculpture() {
        super(Properties.func_200945_a(Material.field_151576_e).func_200942_a().func_200946_b()
            .func_200948_a(0, 6).func_200947_a(SoundType.field_185851_d));
        setRegistryName("sableprops", "sculpture");
    }

    static void register(IEventBus mod, IEventBus forge) {
        mod.addGenericListener(Block.class, (RegistryEvent.Register<Block> event) -> {
            block = new Sculpture();
            event.getRegistry().register(block);
        });
        mod.addGenericListener(Item.class, (RegistryEvent.Register<Item> event) ->
            event.getRegistry().register(new BlockItem(block, new Item.Properties().func_200916_a(GelHelper.TAB)) {
                @Override public net.minecraft.util.ActionResultType func_195939_a(net.minecraft.item.ItemUseContext context) {
                    if(context.func_195999_j()!=null&&context.func_195999_j().func_225608_bj_()) return SculptureCube.place(context);
                    return super.func_195939_a(context);
                }
                @Override public net.minecraft.util.ActionResultType func_195942_a(BlockItemUseContext context) {
                    BlockPos pos = context.func_195995_a();
                    if (at(context.func_195991_k(), pos) != null || HydraulicPiston.at(context.func_195991_k(), pos) != null) {
                        PlayerEntity player = context.func_195999_j();
                        if (player != null && !context.func_195991_k().field_72995_K)
                            player.func_146105_b(new TranslationTextComponent("message.sableprops.decoration.link_address"), true);
                        return net.minecraft.util.ActionResultType.FAIL;
                    }
                    CompoundNBT copied = context.func_195996_i().func_179543_a("BlockEntityTag");
                    if (copied != null && copied.func_74764_b("RealSpace") && !copied.func_74767_n("RealSpace"))
                        return placeCarried(context);
                    return super.func_195942_a(context);
                }
            }
                .setRegistryName(block.getRegistryName())));
        mod.addGenericListener(TileEntityType.class, (RegistryEvent.Register<TileEntityType<?>> event) -> {
            tileType = TileEntityType.Builder.func_223042_a(Tile::new, block).func_206865_a(null);
            event.getRegistry().register(tileType.setRegistryName(block.getRegistryName()));
        });
        forge.addListener(Sculpture::unload);
        forge.addListener(net.minecraftforge.eventbus.api.EventPriority.HIGHEST, SculptureSpawning::placeProp);
        SculptureNetwork.register();
    }

    static BlockState state() { return block.func_176223_P(); }
    public static BlockState placeholder() {return block.func_176223_P();}

    public static Tile at(World world, BlockPos pos) {
        Tile tile = SCULPTURES.getOrDefault(world, Collections.emptyMap()).get(pos);
        return tile != null && !tile.func_145837_r() ? tile : null;
    }

    public static TileEntityType<Tile> type() {
        return tileType;
    }

    private static void unload(WorldEvent.Unload event) {
        SCULPTURES.remove(event.getWorld());
    }

    public static void visit(World world, java.util.function.Consumer<Tile> visitor) {
        for (Tile tile : SCULPTURES.getOrDefault(world, Collections.emptyMap()).values())
            if (!tile.func_145837_r()) visitor.accept(tile);
    }

    /** Every loaded sculpture, regardless of which world the reader reports. */
    public static void visitAll(java.util.function.Consumer<Tile> visitor) {
        for (Map<BlockPos, Tile> tiles : SCULPTURES.values())
            for (Tile tile : tiles.values())
                if (!tile.func_145837_r()) visitor.accept(tile);
    }

    public static boolean present(World world) {
        Map<BlockPos, Tile> tiles = SCULPTURES.get(world);
        return tiles != null && !tiles.isEmpty();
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
    public VoxelShape func_220053_a(BlockState state, IBlockReader world, BlockPos pos, ISelectionContext context) {
        return VoxelShapes.func_197880_a();
    }

    @Override
    public ItemStack getPickBlock(BlockState state, RayTraceResult target, IBlockReader world, BlockPos pos, PlayerEntity player) {
        if (target instanceof Hit && player.func_225608_bj_()) {
            Hit hit = (Hit) target;
            BlockState material = hit.tile.material(hit.square);
            if (material != null) {
                ItemStack copy = new ItemStack(material.func_177230_c());
                if (!copy.func_190926_b()) {
                    if (material != material.func_177230_c().func_176223_P()) {
                        copy.func_77983_a("BlockStateTag", NBTUtil.func_190009_a(material).func_74775_l("Properties"));
                    }
                    return copy;
                }
            }
        }
        return super.getPickBlock(state, target, world, pos, player);
    }

    public static ItemStack copy(Hit hit, PlayerEntity player, boolean withData) {
        ItemStack stack = block.getPickBlock(state(), hit, player.field_70170_p, hit.func_216350_a(), player);
        if (withData && !player.func_225608_bj_()) stack.func_77983_a("BlockEntityTag", copyTag(hit.tile));
        return stack;
    }

    /** Full tile data plus derived settings, mirroring what HydraulicPiston.copy stores. */
    private static CompoundNBT copyTag(Tile tile) {
        CompoundNBT tag = tile.func_189517_E_();
        tag.func_74757_a("RealSpace", tile.realSpace());
        return tag;
    }

    /** Place a carried (block-space-off) sculpture from an item's saved tag. */
    private static net.minecraft.util.ActionResultType placeCarried(BlockItemUseContext context) {
        World world = context.func_195991_k();
        if (world.field_72995_K) return net.minecraft.util.ActionResultType.SUCCESS;
        BlockPos pos = context.func_195995_a();
        ItemStack stack = context.func_195996_i();
        CompoundNBT data = stack.func_179543_a("BlockEntityTag").func_74737_b();
        data.func_74768_a("x", pos.func_177958_n());
        data.func_74768_a("y", pos.func_177956_o());
        data.func_74768_a("z", pos.func_177952_p());
        Tile template = new Tile();
        template.func_226984_a_(world, pos);
        WorldObject object = WorldObject.create(world, template, data);
        if (!world.func_217376_c(object)) {
            object.func_70106_y();
            return net.minecraft.util.ActionResultType.FAIL;
        }
        PlayerEntity player = context.func_195999_j();
        if (player == null || !player.field_71075_bZ.field_75098_d) stack.func_190918_g(1);
        world.func_184133_a(null, pos, SoundType.field_185851_d.func_185841_e(),
            net.minecraft.util.SoundCategory.BLOCKS, 1, .8f);
        return net.minecraft.util.ActionResultType.SUCCESS;
    }

    @Override
    public boolean removedByPlayer(BlockState state, World world, BlockPos pos, PlayerEntity player, boolean harvest, FluidState fluid) {
        boolean creative = !world.field_72995_K && player.field_71075_bZ.field_75098_d;
        TileEntity tile = creative ? world.func_175625_s(pos) : null;
        boolean removed = super.removedByPlayer(state, world, pos, player, harvest, fluid);
        if (removed && creative) {
            BlockPos drop = tile instanceof Tile ? new BlockPos(((Tile) tile).frame().bounds().func_189972_c()) : pos;
            Block.func_220054_a(state, world, drop, tile, player, ItemStack.field_190927_a);
        }
        return removed;
    }

    public static boolean wrench(ItemStack stack) {
        return stack.func_77973_b() instanceof WrenchItem;
    }

    static boolean canEdit(ServerPlayerEntity player, BlockPos anchor, BlockPos target, ItemStack stack) {
        World world = player.field_70170_p;
        return !player.func_175149_v() && player.field_71075_bZ.field_75101_c
            && world.isAreaLoaded(anchor, 0) && world.func_175660_a(player, anchor)
            && world.func_175660_a(player, target) && player.func_175151_a(target, player.func_174811_aO(), stack);
    }

    static boolean hasWrench(PlayerEntity player) {
        return wrench(player.func_184614_ca()) || wrench(player.func_184592_cb());
    }

    private static boolean paintGun(ItemStack stack) {
        net.minecraft.util.ResourceLocation id = stack.func_77973_b() == null ? null : stack.func_77973_b().getRegistryName();
        return id != null && "portalmodadditions:paint_gun".equals(id.toString());
    }

    private static boolean cleanser(ItemStack stack) {
        return stack.func_77973_b() instanceof BlockItem
            && GunGel.cleanser(((BlockItem) stack.func_77973_b()).func_179223_d());
    }

    static void use(ServerPlayerEntity player, Hand hand, Hit hit, SculptureNetwork.Edit edit, Direction source) {
        ItemStack stack = player.func_184586_b(hand);
        BlockPos point = new BlockPos(hit.func_216347_e());
        if (!canEdit(player, hit.tile.func_174877_v(), point, stack)) {
            return;
        }
        if (hit.tile.ghost() && !wrench(stack) && !(stack.func_77973_b() instanceof BlockItem && !player.func_225608_bj_())) return;
        if (wrench(stack)) {
            useWrench(player, stack, hit, edit, source);
        } else if (edit != SculptureNetwork.Edit.USE) {
            return;
        } else if (hit.tile.ghost()) {
            Block donor = ((BlockItem) stack.func_77973_b()).func_179223_d();
            if (donor != block) {
                BlockState material = materialState(donor, stack);
                hit.tile.setMaterial(hit.square, material, hit.side);
                SoundType sound = material.getSoundType(player.field_70170_p, point, player);
                player.field_70170_p.func_184133_a(null, point, sound.func_185841_e(), SoundCategory.BLOCKS,
                    (sound.func_185843_a() + 1) / 2, sound.func_185847_b() * .8f);
            }
        } else if (AddonSupport.apertureProps() && SculpturePortalHelpers.handles(stack)) {
            SculpturePortalHelpers.place(player, hand, hit);
        } else if (HydraulicPiston.handles(stack)) {
            HydraulicPiston.useOnSculpture(player, stack, hit);
        } else if (player.func_225608_bj_() && SculptureCube.held(stack)) {
            SculptureCube.place(player.field_70170_p,player,hand,stack,hit.func_216347_e(),hit.worldNormal(),hit.tile.func_174877_v());
        } else if (player.func_225608_bj_() && stack.func_77973_b() instanceof BlockItem) {
            placeWorldBlock(player, hand, hit);
        } else if (SculptureSignals.mark(player, hand, stack, hit.tile)) {
            return;
        } else if (SculptureSpawning.handles(stack)) {
            SculptureSpawning.use(player, hand, hit);
        } else if (cleanser(stack)) {
            if (GunGel.rinse(hit.tile, hit.square, 1)) {
                hit.tile.changed();
                player.field_70170_p.func_184133_a(null, point,
                    net.portalmod.core.init.SoundInit.GEL_COLLECT.get(), net.minecraft.util.SoundCategory.BLOCKS, 1, 1);
                if (!player.field_71075_bZ.field_75098_d) stack.func_190918_g(1);
            }
        } else if (PanelGel.handles(stack)) {
            PanelGel.useAt(player, hand, hit.gelHit(0));
        } else if (stack.func_77973_b() instanceof BlockItem) {
            Block sourceBlock = ((BlockItem) stack.func_77973_b()).func_179223_d();
            if (sourceBlock != block) {
                BlockState material = materialState(sourceBlock, stack);
                hit.tile.setMaterial(hit.square, material, hit.side);
                SoundType sound = material.getSoundType(player.field_70170_p, point, player);
                player.field_70170_p.func_184133_a(null, point, sound.func_185841_e(), SoundCategory.BLOCKS,
                    (sound.func_185843_a() + 1) / 2, sound.func_185847_b() * .8f);
            }
        }
    }

    private static void placeWorldBlock(ServerPlayerEntity player, Hand hand, Hit hit) {
        World world = player.field_70170_p;
        ItemStack stack = player.func_184586_b(hand);
        Vector3d point = hit.func_216347_e();
        Vector3d outward = hit.worldNormal();
        BlockPos origin = new BlockPos(point);
        List<BlockPos> candidates = new ArrayList<>();
        BlockPos.func_239581_a_(new AxisAlignedBB(origin).func_186662_g(3)).forEach(pos -> candidates.add(pos.func_185334_h()));
        candidates.sort(java.util.Comparator.comparingDouble(pos -> Vector3d.func_237489_a_(pos).func_72436_e(point)));
        for (BlockPos target : candidates) {
            Vector3d center = Vector3d.func_237489_a_(target);
            if (center.func_178788_d(point).func_72430_b(outward) < -.001
                || !canEdit(player, hit.tile.func_174877_v(), target, stack)) {
                continue;
            }
            double reach = player.func_110148_a(ForgeMod.REACH_DISTANCE.get()).func_111126_e();
            if (player.func_174824_e(1).func_72436_e(center) > reach * reach) {
                continue;
            }
            AxisAlignedBB cell = new AxisAlignedBB(target).func_186664_h(.0001);
            if (PanelMotion.sweeps(world).values().stream().anyMatch(sweep ->
                sweep.parts().stream().anyMatch(part -> part.after.overlaps(cell)))) {
                continue;
            }
            BlockRayTraceResult click = new BlockRayTraceResult(center, hit.func_216354_b(), target, false);
            BlockItemUseContext context = new BlockItemUseContext(player, hand, stack, click);
            if (!context.func_195995_a().equals(target) || !context.func_196011_b()) {
                continue;
            }
            int count = stack.func_190916_E();
            BlockState previous = world.func_180495_p(target);
            net.minecraft.util.ActionResultType result = stack.func_196084_a(new ItemUseContext(player, hand, click));
            if (player.field_71075_bZ.field_75098_d) {
                stack.func_190920_e(count);
            }
            if (result.func_226246_a_()) {
                BlockState placed = world.func_180495_p(target);
                if (placed != previous && !placed.func_196958_f()) {
                    // Vanilla broadcasts to everyone except the placing player,
                    // whose normal placement sound comes from client prediction.
                    SoundType sound = placed.getSoundType(world, target, player);
                    player.field_71135_a.func_147359_a(new SPlaySoundEffectPacket(sound.func_185841_e(), SoundCategory.BLOCKS,
                        center.field_72450_a, center.field_72448_b, center.field_72449_c,
                        (sound.func_185843_a() + 1) / 2, sound.func_185847_b() * .8f));
                }
                return;
            }
        }
    }

    private static void useWrench(ServerPlayerEntity player, ItemStack stack, Hit hit, SculptureNetwork.Edit edit, Direction source) {
        Tile tile = hit.tile;
        SculptureSquare square = hit.square;
        switch (edit) {
            case USE:
                SculptureNetwork.open(player, tile);
                break;
            case TEXTURE_MENU:
                break;
            case CHANGE_FACE:
                if (source == null || tile.material(square) == null || tile.source(square) == source) {
                    return;
                }
                tile.setMaterial(square, tile.material(square), source);
                player.func_146105_b(new TranslationTextComponent("message.sableprops.sculpture.texture_face",
                    new TranslationTextComponent("message.sableprops.sculpture.face_" + source.func_176610_l())), true);
                break;
            case ROTATE:
                if (!tile.rotateTexture(square)) {
                    return;
                }
                break;
            case CONNECT:
                if (!tile.cyclePattern(square, player, stack)) {
                    return;
                }
                break;
            default:
                return;
        }
        WrenchItem.playUseSound(player.field_70170_p, hit.func_216347_e());
    }

    static void attack(ServerPlayerEntity player, Hit hit) {
        if (hit.tile.ghost()) return;
        if (!canEdit(player, hit.tile.func_174877_v(), new BlockPos(hit.func_216347_e()), player.func_184614_ca())) {
            return;
        }
        if (paintGun(player.func_184614_ca()) || paintGun(player.func_184592_cb())) {
            // PortalMod: Additions' paint gun fires on left-click; let the shot land instead of stripping gel.
            return;
        }
        if (hit.tile.gel(hit.square) != null) {
            if (hit.tile.coat(hit.square, null)) {
                player.field_70170_p.func_184133_a(null, new BlockPos(hit.func_216347_e()),
                    net.portalmod.core.init.SoundInit.GEL_BREAK.get(), net.minecraft.util.SoundCategory.BLOCKS, 1, 1);
            }
        } else if (hit.tile.object != null) {
            ItemStack drop = new ItemStack(block);
            drop.func_77983_a("BlockEntityTag", copyTag(hit.tile));
            Block.func_180635_a(player.field_70170_p, new BlockPos(hit.func_216347_e()), drop);
            hit.tile.object.func_70106_y();
        } else {
            player.field_71134_c.func_180237_b(hit.tile.func_174877_v());
        }
    }

    public static BlockState materialState(Block donor, ItemStack stack) {
        BlockState state = donor.func_176223_P();
        CompoundNBT tag = stack.func_179543_a("BlockStateTag");
        if (tag != null) {
            for (String key : tag.func_150296_c()) {
                Property<?> property = donor.func_176194_O().func_185920_a(key);
                if (property != null) {
                    state = withProperty(state, property, tag.func_74779_i(key));
                }
            }
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState withProperty(BlockState state, Property<T> property, String value) {
        return property.func_185929_b(value).map(parsed -> state.func_206870_a(property, parsed)).orElse(state);
    }

    static Hit aimed(PlayerEntity player) {
        ModifiableAttributeInstance attribute = player.func_110148_a(ForgeMod.REACH_DISTANCE.get());
        double reach = attribute == null ? 5 : attribute.func_111126_e();
        Vector3d from = player.func_174824_e(1);
        Vector3d to = from.func_178787_e(player.func_70676_i(1).func_186678_a(reach));
        BlockRayTraceResult wall = player.field_70170_p.func_217299_a(new RayTraceContext(from, to,
            RayTraceContext.BlockMode.OUTLINE, RayTraceContext.FluidMode.NONE, player));
        double limit = wall.func_216346_c() == RayTraceResult.Type.MISS ? 1.000001 : from.func_72438_d(wall.func_216347_e()) / reach;
        return traceEditable(player, from, to, limit);
    }

    /**
     * Substitute a sculpture hit into a block raycast result when the
     * sculpture is nearer, so raycast systems (lasers, pellets, projectiles)
     * treat sculptures as solid geometry.
     */
    public static BlockRayTraceResult mergeRaycastHit(World world, RayTraceContext context,
        BlockRayTraceResult hit) {
        return mergeRaycastHit(world, context, hit, candidate -> true, false);
    }

    /** Let each ray system apply its own material rules to the actual painted square. */
    public static BlockRayTraceResult mergeRaycastHit(World world, RayTraceContext context,
        BlockRayTraceResult hit, java.util.function.Predicate<Hit> accepts) {
        return mergeRaycastHit(world, context, hit, accepts, true);
    }

    private static BlockRayTraceResult mergeRaycastHit(World world, RayTraceContext context,
        BlockRayTraceResult hit, java.util.function.Predicate<Hit> accepts, boolean bothFaces) {
        if (!present(world)) {
            return hit;
        }
        Vector3d start = context.func_222253_b();
        Vector3d end = context.func_222250_a();
        double length = start.func_72438_d(end);
        if (length < 1e-7) {
            return hit;
        }
        double limit = hit.func_216346_c() == RayTraceResult.Type.BLOCK
            ? start.func_72438_d(hit.func_216347_e()) / length : 1.000001;
        Hit sculpture = trace(world, start, end, limit, accepts, bothFaces);
        if (sculpture != null) {
            GlacierLaser.debugRare("sculpture merge hit at " + sculpture.func_216347_e()
                + " normal=" + sculpture.worldNormal() + " over "
                + hit.func_216346_c());
            return sculpture;
        }
        AxisAlignedBB ray = new AxisAlignedBB(start, end).func_186662_g(.001);
        for (Tile tile : SCULPTURES.getOrDefault(world, Collections.emptyMap()).values()) {
            if (!tile.func_145837_r() && tile.getRenderBoundingBox().func_72326_a(ray)) {
                GlacierLaser.debugRare("sculpture trace miss from=" + start + " to=" + end
                    + " limit=" + limit);
                break;
            }
        }
        return hit;
    }

    public static Hit trace(World world, Vector3d from, Vector3d to, double limit) {
        return trace(world, from, to, limit, hit -> true, false);
    }

    static Hit trace(World world, Vector3d from, Vector3d to, double limit, java.util.function.Predicate<Hit> accepts) {
        return trace(world, from, to, limit, accepts, true);
    }

    public static Hit traceEditable(PlayerEntity player, Vector3d from, Vector3d to, double limit) {
        boolean editing = hasWrench(player) || !player.func_225608_bj_() &&
            (player.func_184614_ca().func_77973_b() instanceof BlockItem || player.func_184592_cb().func_77973_b() instanceof BlockItem);
        return trace(player.field_70170_p, from, to, limit, hit -> true, false, editing);
    }

    private static Hit trace(World world, Vector3d from, Vector3d to, double limit,
        java.util.function.Predicate<Hit> accepts, boolean bothFaces) {
        return trace(world, from, to, limit, accepts, bothFaces, false);
    }

    private static Hit trace(World world, Vector3d from, Vector3d to, double limit,
        java.util.function.Predicate<Hit> accepts, boolean bothFaces, boolean editing) {
        double length = from.func_72438_d(to);
        if (length < 1e-7) {
            return null;
        }
        AxisAlignedBB ray = new AxisAlignedBB(from, to).func_186662_g(.001);
        Hit nearest = null;
        double maxDistance = length * limit;
        for (Tile tile : SCULPTURES.getOrDefault(world, Collections.emptyMap()).values()) {
            if (tile.func_145837_r() || tile.ghost() && !editing || !tile.getRenderBoundingBox().func_72326_a(ray)) {
                continue;
            }
            PanelFrame frame = tile.frame();
            Vector3d start = frame.localPoint(from), end = frame.localPoint(to);
            if (!bothFaces && frame.localBox.func_72318_a(start)) {
                continue;
            }
            Vector3d travel = end.func_178788_d(start);
            if (bothFaces) {
                // A transparent entry must not hide a different opaque exit tile,
                // including when this tick's ray begins inside the Sculpture.
                for (Direction face : Direction.values()) {
                    Vector3d point = rayFace(frame.localBox, start, travel, face);
                    if (point == null || start.func_72438_d(point) >= maxDistance) continue;
                    Hit candidate = new Hit(tile, face, toWorld(frame, point));
                    if (accepts.test(candidate)) {
                        nearest = candidate;
                        maxDistance = start.func_72438_d(point);
                    }
                }
            } else {
                Vector3d core = frame.localBox.func_216365_b(start, end).orElse(null);
                if (core != null && start.func_72438_d(core) < maxDistance) {
                    Direction face = LinkedPanelPortals.surfaceSide(frame.localBox, core, travel);
                    Hit candidate = new Hit(tile, face, toWorld(frame, core));
                    if (accepts.test(candidate)) {
                        nearest = candidate;
                        maxDistance = start.func_72438_d(core);
                    }
                }
            }
            for (Map.Entry<Integer, SquareData> entry : tile.squares.entrySet()) {
                SculptureSquare square = SculptureSquare.fromKey(entry.getKey());
                if (entry.getValue().gel != null && square.exists(frame.localBox)) {
                    Vector3d patch = square.bounds(frame.localBox, PanelGel.THICKNESS).func_216365_b(start, end).orElse(null);
                    if (patch != null && start.func_72438_d(patch) < maxDistance) {
                        Hit candidate = new Hit(tile, square, toWorld(frame, patch));
                        if (accepts.test(candidate)) {
                            nearest = candidate;
                            maxDistance = start.func_72438_d(patch);
                        }
                    }
                }
            }
        }
        return nearest;
    }

    private static Vector3d rayFace(AxisAlignedBB box, Vector3d start, Vector3d travel, Direction face) {
        Direction.Axis axis = face.func_176740_k();
        double motion = travel.func_216370_a(axis);
        if (Math.abs(motion) < 1e-12) return null;
        double plane = face.func_176743_c() == Direction.AxisDirection.POSITIVE
            ? box.func_197742_b(axis) : box.func_197745_a(axis);
        double fraction = (plane - start.func_216370_a(axis)) / motion;
        if (fraction < 1e-7 || fraction > 1) return null;
        Vector3d point = start.func_178787_e(travel.func_186678_a(fraction));
        for (Direction.Axis other : Direction.Axis.values()) {
            if (other != axis && (point.func_216370_a(other) < box.func_197745_a(other) - 1e-7
                || point.func_216370_a(other) > box.func_197742_b(other) + 1e-7)) return null;
        }
        return point;
    }

    /** The gel block painted on the square a raycast hit, or null. */
    public static Block gelAt(BlockRayTraceResult result) {
        if (!(result instanceof Hit)) {
            return null;
        }
        Hit hit = (Hit) result;
        SquareData data = hit.tile.squares.get(hit.square.key());
        return data == null ? null : data.gel;
    }

    public interface GelPatchVisitor {
        void visit(Vector3d surface, Vector3d outward, Block gel);
    }

    /** Visit the outward face of every gel patch overlapping {@code reach}. */
    public static void forEachGelPatch(World world, AxisAlignedBB reach, GelPatchVisitor visitor) {
        for (Tile tile : SCULPTURES.getOrDefault(world, Collections.emptyMap()).values()) {
            if (tile.func_145837_r() || tile.ghost() || !tile.getRenderBoundingBox().func_72326_a(reach)) {
                continue;
            }
            PanelFrame frame = tile.frame();
            tile.forEachGel((square, gel) -> {
                AxisAlignedBB box = square.bounds(frame.localBox, PanelGel.THICKNESS);
                Vector3d outward = Vector3d.func_237491_b_(square.side.func_176730_m());
                Vector3d point = box.func_189972_c()
                    .func_178787_e(outward.func_186678_a(PanelGel.THICKNESS * .5));
                visitor.visit(toWorld(frame, point), PropGeometry.rotate(frame.rotation, outward), gel);
            });
        }
    }

    private static Vector3d toWorld(PanelFrame frame, Vector3d local) {
        return frame.center.func_178787_e(PropGeometry.rotate(frame.rotation, local));
    }

    public static final class Hit extends BlockRayTraceResult {
        public final Tile tile;
        public final Direction side;
        public final SculptureSquare square;

        public Hit current() {
            Tile current = at(tile.func_145831_w(), func_216350_a());
            return current == null || current == tile ? this : new Hit(current, square, func_216347_e());
        }

        Hit(Tile tile, Direction side, Vector3d point) {
            this(tile, SculptureSquare.at(tile.frame().localBox, side, tile.frame().localPoint(point)), point);
        }

        Hit(Tile tile, SculptureSquare square, Vector3d point) {
            super(point, cardinal(tile.normal(square.side)), tile.func_174877_v(), false);
            this.tile = tile;
            this.side = square.side;
            this.square = square;
        }

        /** Exact world-space outward normal of the hit square. */
        public Vector3d worldNormal() {
            return tile.normal(side);
        }

        private static Direction cardinal(Vector3d normal) {
            return Direction.func_210769_a(normal.field_72450_a, normal.field_72448_b, normal.field_72449_c);
        }

        PanelGel.Hit gelHit(double fraction) {
            return PanelGel.Hit.sculpture(tile.func_174877_v(), square, func_216347_e(), fraction, tile.normal(side));
        }
    }

    private static final class SquareData {
        BlockState material;
        Direction source;
        Block gel;
        int style, originU, originV, textureTurns;
    }

    public static final class Tile extends TileEntity implements ITickableTileEntity, IndicatorActivated {
        private SculptureTransform transform = SculptureTransform.DEFAULT;
        private SculptureTransform editorPreview;
        private SculptureAnimation animation;
        private int playhead, previousPlayhead, startPlayhead;
        private long signalTick;
        private boolean powered;
        private final Map<Integer, SquareData> squares = new HashMap<>();
        private final Map<Direction, BlockState> faceMaterials = new java.util.EnumMap<>(Direction.class);
        final ReactiveCoatings reactive=new ReactiveCoatings();
        private AxisAlignedBB renderBounds;
        private PanelFrame frame;

        WorldObject object;
        private boolean ghost;
        private boolean oldShading;
        private boolean lights;
        private long visualRevision;

        Tile() {
            super(tileType);
        }

        public boolean ghost() { return ghost; }
        public boolean oldShading() { return oldShading; }
        public boolean lights() { return lights; }
        public long visualRevision() { return visualRevision; }
        void oldShading(boolean value) { oldShading = value; changed(); }
        public boolean realSpace() { return object == null; }
        void ghost(boolean value) { ghost = value; changed(); }
        void lights(boolean value) { lights = value; changed(); }
        @Override public BlockState func_195044_w() { return object == null ? super.func_195044_w() : state(); }

        public void editorPreview(SculptureTransform pose) {
            if(func_145831_w()==null||!func_145831_w().field_72995_K||editorPreview==pose) return;
            editorPreview=pose;frame=null;renderBounds=null;visualRevision++;
        }
        public SculptureTransform transform() {
            return editorPreview==null?transform:editorPreview;
        }

        public SculptureTransform transform(float partial) {
            if(editorPreview!=null) return editorPreview;
            return animation == null || previousPlayhead == playhead ? transform
                : animation.sample(previousPlayhead + (playhead - previousPlayhead) * partial);
        }

        SculptureAnimation animation() {
            return animation;
        }

        SculptureTransform restPose() {
            return animation == null ? transform : animation.sample(0);
        }

        @Override
        public List<BlockPos> getIndicatorPositions(BlockState state, World world, BlockPos pos) {
            List<BlockPos> neighbors = new ArrayList<>(SIDES.length);
            for (Direction side : SIDES) {
                BlockPos neighbor = pos.func_177972_a(side);
                if (world.isAreaLoaded(neighbor, 0)) {
                    neighbors.add(neighbor);
                }
            }
            return neighbors;
        }

        @Override public net.portalmod.common.sorted.antline.indicator.IndicatorInfo checkIndicators(BlockState state, World world, BlockPos pos) {
            // The add-on patches the default method to normalize targets through real blocks.
            // Read adjacent indicators directly, then add raw-address wireless links exactly once.
            return SculptureSignals.withLinks(IndicatorActivated.checkPositions(world, getIndicatorPositions(state, world, pos)), world, pos);
        }

        @Override
        public void func_73660_a() {
            if (animation == null || animation.duration() == 0) {
                PanelMotion.Sweep sweep = PanelMotion.sweeps(func_145831_w()).get(func_174877_v());
                if (sweep != null && sweep.before != sweep.after && !ghost) {
                    PanelMotion.trackSculpture(func_145831_w(), func_174877_v(), this, null, 0);
                }
                return;
            }
            World world = func_145831_w();
            BlockPos pos = func_174877_v();
            long now = world.func_82737_E();
            int time = animation.playhead(startPlayhead, signalTick, powered, now);
            boolean wasMoving = previousPlayhead != playhead;
            previousPlayhead = playhead;
            if (time != playhead) {
                PanelFrame before = frame();
                double previousYaw = transform.component(SculptureTransform.ROTATION, 1);
                playhead = time;
                transform = animation.sample(playhead);
                float yawDelta = net.minecraft.util.math.MathHelper.func_76142_g(
                    (float) (previousYaw - transform.component(SculptureTransform.ROTATION, 1)));
                refresh(before, yawDelta);
            } else if (wasMoving) {
                refresh();
            }
            if (!world.field_72995_K) {
                // PortalMod Mod merges wireless targets into this IndicatorActivated lookup.
                boolean input = world.func_175687_A(pos) > 0 || checkIndicators(func_195044_w(), world, pos).activatedIndicators > 0;
                if (input != powered) {
                    powered = input;
                    signalTick = now;
                    startPlayhead = playhead;
                    sync();
                }
            }
        }

        public BlockState material(SculptureSquare square) {
            SquareData data = squares.get(square.key());
            return data == null || data.material == null ? faceMaterials.get(square.side) : data.material;
        }

        public BlockState displayMaterial(SculptureSquare square) {
            BlockState state = material(square);
            return state == null ? Blocks.field_150348_b.func_176223_P() : state;
        }

        public Direction source(SculptureSquare square) {
            SquareData data = squares.get(square.key());
            return data == null || data.source == null ? square.side : data.source;
        }

        public Block gel(SculptureSquare square) {
            SquareData data = squares.get(square.key());
            return data == null ? null : reactive.effective(data.gel,square.key());
        }

        boolean configureReactive(SculptureSquare square,Block gel,boolean on) {
            SquareData data=squares.get(square.key());
            if(data==null||!reactive.configure(data.gel,square.key(),gel,on)) return false;
            changed();return true;
        }
        boolean hasReactive() {return squares.values().stream().anyMatch(data->ReactiveCoatings.reactive(data.gel));}

        public BlockState pattern(SculptureSquare square) {
            SquareData data = squares.get(square.key());
            if (data == null || data.style == 0) {
                return null;
            }
            return SculpturePatterns.appearance(data.material, SculpturePatterns.Layout.of(data.style), square.side,
                square.u - data.originU, square.v - data.originV);
        }

        public int textureTurns(SculptureSquare square) {
            SquareData data = squares.get(square.key());
            return data == null ? 0 : data.textureTurns;
        }

        public Direction patternSource(SculptureSquare square) {
            return SculpturePatterns.source(SculpturePatterns.Layout.of(squares.get(square.key()).style), square.side);
        }

        public int patternTurns(SculptureSquare square) {
            return SculpturePatterns.turns(SculpturePatterns.Layout.of(squares.get(square.key()).style), square.side);
        }

        public int patternId(SculptureSquare square) {
            SquareData data = squares.get(square.key());
            return data == null ? 0 : data.style;
        }

        public boolean supportsPattern(SculptureSquare square) {
            return SculpturePatterns.supports(material(square));
        }

        private boolean rotateTexture(SculptureSquare square) {
            BlockState material=material(square);
            if(material==null) return false;
            SquareData data=squares.computeIfAbsent(square.key(),key->new SquareData());
            if(data.material==null) {data.material=material;data.source=square.side;}
            data.textureTurns = (data.textureTurns + 1) % 4;
            changed();
            return true;
        }

        private boolean cyclePattern(SculptureSquare square, ServerPlayerEntity player, ItemStack stack) {
            BlockState material = material(square);
            if (!SculpturePatterns.supports(material)) {
                return false;
            }
            SquareData clicked = squares.computeIfAbsent(square.key(),key->new SquareData());
            if(clicked.material==null) {clicked.material=material;clicked.source=square.side;}
            SculpturePatterns.Layout current = SculpturePatterns.Layout.of(clicked.style);
            SculpturePatterns.Layout next = current.next();
            SculptureSquare group = null;
            while (next != SculpturePatterns.Layout.SINGLE && group == null) {
                group = SculpturePatterns.fit(next, square, current == SculpturePatterns.Layout.SINGLE ? -1 : clicked.originV,
                    transform.box(), neighbor -> {
                        SquareData data = squares.get(neighbor.key());
                        return (data == null || (data.material == null || data.material.func_177230_c() == material.func_177230_c())
                            && (data.style == 0 || samePattern(clicked, data))) && canEditSquare(player, stack, neighbor);
                    });
                if (group == null) {
                    next = next.next();
                }
            }
            if (group == null && current == SculpturePatterns.Layout.SINGLE) {
                return false;
            }

            List<SquareData> oldGroup = new ArrayList<>(4);
            if (current != SculpturePatterns.Layout.SINGLE) {
                for (int y = clicked.originV; y < clicked.originV + current.height(square.side); y++) {
                    for (int x = clicked.originU; x < clicked.originU + current.width(square.side); x++) {
                        SculptureSquare neighbor = new SculptureSquare(square.side, x, y);
                        SquareData data = squares.get(neighbor.key());
                        if (samePattern(clicked, data)) {
                            if (neighbor.exists(transform.box()) && !canEditSquare(player, stack, neighbor)) {
                                return false;
                            }
                            oldGroup.add(data);
                        }
                    }
                }
            }

            Direction source = source(square);
            oldGroup.forEach(data -> data.style = 0);
            if (group != null) {
                for (int y = group.v; y < group.v + next.height(square.side); y++) {
                    for (int x = group.u; x < group.u + next.width(square.side); x++) {
                        SculptureSquare neighbor = new SculptureSquare(square.side, x, y);
                        SquareData data = squares.computeIfAbsent(neighbor.key(), key -> new SquareData());
                        if (data.material == null) {
                            data.material = material;
                            data.source = source;
                        }
                        data.style = next.ordinal();
                        data.originU = group.u;
                        data.originV = group.v;
                    }
                }
            }
            changed();
            return true;
        }

        private static boolean samePattern(SquareData a, SquareData b) {
            return b != null && b.material != null && a.style != 0 && a.style == b.style && a.originU == b.originU && a.originV == b.originV
                && a.material.func_177230_c() == b.material.func_177230_c();
        }

        private boolean canEditSquare(ServerPlayerEntity player, ItemStack stack, SculptureSquare square) {
            return canEdit(player, func_174877_v(), new BlockPos(toWorld(frame(), square.bounds(transform.box(), 0).func_189972_c())), stack);
        }

        public void forEachGel(BiConsumer<SculptureSquare, Block> action) {
            squares.forEach((key, data) -> {
                SculptureSquare square = SculptureSquare.fromKey(key);
                if (data.gel != null && square.exists(transform.box())) {
                    action.accept(square, reactive.effective(data.gel,key));
                }
            });
        }

        boolean coat(SculptureSquare square, Block gel) {
            if (!setCoat(square, gel)) {
                return false;
            }
            changed();
            return true;
        }

        boolean setCoat(SculptureSquare square, Block gel) {
            SquareData previous=squares.get(square.key());
            if (!square.exists(transform.box()) || previous!=null&&previous.gel == gel || previous==null&&gel==null) {
                return false;
            }
            SquareData data = squares.computeIfAbsent(square.key(), key -> new SquareData());
            data.gel = gel;
            reactive.clear(square.key());
            if (gel == null && data.material == null) {
                squares.remove(square.key());
            }
            return true;
        }

        void setMaterial(SculptureSquare square, BlockState material, Direction source) {
            SquareData data = squares.computeIfAbsent(square.key(), key -> new SquareData());
            if (data.material != material || data.source != source || data.style != 0) {
                if (data.material != material) {
                    data.textureTurns = 0;
                }
                data.material = material;
                data.source = source;
                data.style = 0;
                changed();
            }
        }

        public void restoreMaterials(CompoundNBT saved) {
            faceMaterials.clear();
            CompoundNBT defaults=saved.func_74775_l("FaceMaterials");
            for(Direction side:SIDES) if(defaults.func_150297_b(side.func_176610_l(),10))
                faceMaterials.put(side,NBTUtil.func_190008_d(defaults.func_74775_l(side.func_176610_l())));
            squares.values().forEach(data->{data.material=null;data.source=null;data.style=0;data.textureTurns=0;});
            CompoundNBT surface=saved.func_74775_l("Squares");
            for(String key:surface.func_150296_c()) {
                int id;
                try {id=Integer.parseInt(key);} catch(NumberFormatException ignored) {continue;}
                CompoundNBT value=surface.func_74775_l(key);
                if(!value.func_74764_b("State")) continue;
                SquareData data=squares.computeIfAbsent(id,k->new SquareData());
                data.material=NBTUtil.func_190008_d(value.func_74775_l("State"));
                data.source=Direction.func_82600_a(value.func_74762_e("Source"));
                data.style=value.func_74762_e("Style");data.originU=value.func_74762_e("GroupU");data.originV=value.func_74762_e("GroupV");
                data.textureTurns=value.func_74762_e("TextureTurns")&3;
            }
            squares.entrySet().removeIf(entry->entry.getValue().material==null&&entry.getValue().gel==null);
            refresh();
        }

        /** Fill the current face/region, or its expandable default, without changing coatings. */
        public boolean fill(SculptureSquare start, BlockState material, int mode, java.util.function.Predicate<SculptureSquare> allowed) {
            if (mode < 0 || mode > 3 || material == null || !start.exists(transform().box())) return false;
            List<SculptureSquare> targets = new ArrayList<>();
            if (mode == 1) {
                BlockState original = material(start);
                java.util.Set<Integer> seen = new java.util.HashSet<>();
                java.util.ArrayDeque<SculptureSquare> queue = new java.util.ArrayDeque<>();
                queue.add(start);
                while (!queue.isEmpty()) {
                    SculptureSquare square = queue.removeFirst();
                    if (!square.exists(transform().box()) || !seen.add(square.key()) || material(square) != original) continue;
                    targets.add(square);
                    queue.add(new SculptureSquare(square.side, square.u+1, square.v));
                    queue.add(new SculptureSquare(square.side, square.u-1, square.v));
                    queue.add(new SculptureSquare(square.side, square.u, square.v+1));
                    queue.add(new SculptureSquare(square.side, square.u, square.v-1));
                }
            } else for (Direction side : SIDES) if (mode == 3 || side == start.side) {
                SculptureSquare axes = new SculptureSquare(side,0,0);
                for (int v=0;v<axes.height(transform().box());v++) for(int u=0;u<axes.width(transform().box());u++)
                    targets.add(new SculptureSquare(side,u,v));
            }
            if (targets.stream().anyMatch(square -> !allowed.test(square))) return false;
            if (mode >= 2) {
                for (Direction side : SIDES) if (mode == 3 || side == start.side) faceMaterials.put(side,material);
                squares.forEach((key,data)-> {
                    if (mode == 3 || SculptureSquare.fromKey(key).side == start.side) {
                        data.material=null;data.source=null;data.style=0;data.textureTurns=0;
                    }
                });
                squares.entrySet().removeIf(entry -> entry.getValue().material==null && entry.getValue().gel==null);
            } else for (SculptureSquare square : targets) {
                SquareData data=squares.computeIfAbsent(square.key(), key->new SquareData());
                data.material=material;data.source=square.side;data.style=0;data.textureTurns=0;
            }
            changed();return true;
        }

        void setAnimation(SculptureTransform value, SculptureAnimation clip) {
            animation = clip;
            transform = clip == null ? value : clip.sample(0);
            playhead = previousPlayhead = startPlayhead = 0;
            powered = false;
            signalTick = func_145831_w().func_82737_E();
            changed();
        }

        PanelFrame frame() {
            if (frame == null) {
                frame = frame(transform());
            }
            return frame;
        }

        PanelFrame frame(SculptureTransform pose) {
            Vector3d corner = Vector3d.func_237491_b_(func_174877_v());
            return new PanelFrame(corner.func_178787_e(pose.origin()), pose.rotation(), pose.box());
        }

        PanelFrame frame(float partial) {
            return editorPreview!=null||previousPlayhead == playhead ? frame() : frame(transform(partial));
        }

        Vector3d normal(Direction face) {
            return PropGeometry.rotate(frame().rotation, Vector3d.func_237491_b_(face.func_176730_m()));
        }

        @Override
        public AxisAlignedBB getRenderBoundingBox() {
            if (renderBounds == null) {
                renderBounds = frame().bounds().func_186662_g(PanelGel.THICKNESS + .002);
                if (previousPlayhead != playhead) {
                    renderBounds = renderBounds.func_111270_a(frame(0f).bounds().func_186662_g(PanelGel.THICKNESS + .002));
                }
            }
            return renderBounds;
        }

        @Override
        public double func_145833_n() {
            double reach = 64 + getRenderBoundingBox().func_189972_c().func_72438_d(Vector3d.func_237491_b_(func_174877_v()));
            return reach * reach;
        }

        @Override
        public void onLoad() {
            World world = func_145831_w();
            SCULPTURES.computeIfAbsent(world, key -> new HashMap<>()).put(func_174877_v().func_185334_h(), this);
            refresh();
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
            World world = func_145831_w();
            Map<BlockPos, Tile> tiles = SCULPTURES.get(world);
            if (tiles != null && tiles.remove(func_174877_v(), this)) {
                PanelMotion.remove(world, func_174877_v());
            }
            DecorationLights.unregister(this);
        }

        void changed() {
            refresh();
            sync();
        }

        private void sync() {
            if (object != null) { object.sync(); return; }
            func_70296_d();
            World world = func_145831_w();
            world.func_184138_a(func_174877_v(), func_195044_w(), func_195044_w(), 3);
        }

        private void refresh() {
            refresh(null, 0);
        }

        private void refresh(PanelFrame before, float yawDelta) {
            visualRevision++;
            if (before == null) before = frame;
            frame = null;
            renderBounds = null;
            World world = func_145831_w();
            if (world != null && SCULPTURES.getOrDefault(world, Collections.emptyMap()).get(func_174877_v()) == this) {
                if (ghost) PanelMotion.remove(world, func_174877_v());
                else PanelMotion.trackSculpture(world, func_174877_v(), this, before, yawDelta);
            }
            DecorationLights.sync(this);
        }

        @Override
        public CompoundNBT func_189515_b(CompoundNBT tag) {
            super.func_189515_b(tag);
            reactive.write(tag);
            tag.func_74757_a("Ghost", ghost);
            tag.func_74757_a("OldShading", oldShading);
            tag.func_74757_a("Lights", lights);
            tag.func_218657_a("Transform", restPose().write());
            if (animation != null) {
                tag.func_218657_a("Animation", animation.write());
                tag.func_74768_a("Playhead", playhead);
                tag.func_74768_a("SignalPlayhead", startPlayhead);
                tag.func_74772_a("SignalTick", signalTick);
                tag.func_74757_a("Powered", powered);
            }
            CompoundNBT surface = new CompoundNBT();
            squares.forEach((key, data) -> {
                CompoundNBT value = new CompoundNBT();
                if (data.material != null) {
                    value.func_218657_a("State", NBTUtil.func_190009_a(data.material));
                    value.func_74768_a("Source", data.source.func_176745_a());
                    if (data.textureTurns != 0) {
                        value.func_74768_a("TextureTurns", data.textureTurns);
                    }
                }
                if (data.gel != null) {
                    value.func_74778_a("Gel", data.gel.getRegistryName().toString());
                }
                if (data.style != 0) {
                    value.func_74768_a("Style", data.style);
                    value.func_74757_a("PatternAxes", true);
                    value.func_74768_a("GroupU", data.originU);
                    value.func_74768_a("GroupV", data.originV);
                }
                surface.func_218657_a(Integer.toString(key), value);
            });
            tag.func_218657_a("Squares", surface);
            CompoundNBT defaults = new CompoundNBT();
            faceMaterials.forEach((side,material)->defaults.func_218657_a(side.func_176610_l(),NBTUtil.func_190009_a(material)));
            tag.func_218657_a("FaceMaterials", defaults);
            return tag;
        }

        @Override
        public void func_230337_a_(BlockState state, CompoundNBT tag) {
            super.func_230337_a_(state, tag);
            reactive.read(tag);
            ghost = tag.func_74767_n("Ghost");
            // Missing on existing saves: keep the current lighting by default.
            oldShading = tag.func_74767_n("OldShading");
            lights = tag.func_74767_n("Lights");
            transform = SculptureTransform.read(tag.func_74775_l("Transform"));
            animation = SculptureAnimation.read(tag.func_74775_l("Animation"), transform);
            powered = animation != null && tag.func_74767_n("Powered");
            signalTick = Math.max(0, tag.func_74763_f("SignalTick"));
            int duration = animation == null ? 0 : animation.duration();
            startPlayhead = Math.max(0, Math.min(duration, tag.func_74762_e("SignalPlayhead")));
            playhead = previousPlayhead = Math.max(0, Math.min(duration, tag.func_74762_e("Playhead")));
            if (animation != null) {
                transform = animation.sample(playhead);
            }
            faceMaterials.clear();
            CompoundNBT defaults = tag.func_74775_l("FaceMaterials");
            for (Direction side : SIDES) if(defaults.func_150297_b(side.func_176610_l(),10))
                faceMaterials.put(side,NBTUtil.func_190008_d(defaults.func_74775_l(side.func_176610_l())));
            squares.clear();
            if (tag.func_150297_b("Squares", 10)) {
                CompoundNBT surface = tag.func_74775_l("Squares");
                for (int key = 0; key < SculptureSquare.KEY_LIMIT; key++) {
                    String id = Integer.toString(key);
                    if (surface.func_150297_b(id, 10)) {
                        readSquare(SculptureSquare.fromKey(key), surface.func_74775_l(id));
                    }
                }
            } else {
                for (Direction side : SIDES) {
                    CompoundNBT oldFace = tag.func_74775_l(side.func_176610_l());
                    if (oldFace.func_150296_c().isEmpty()) {
                        continue;
                    }
                    SculptureSquare axes = new SculptureSquare(side, 0, 0);
                    for (int v = 0; v < axes.height(transform.box()); v++) {
                        for (int u = 0; u < axes.width(transform.box()); u++) {
                            readSquare(new SculptureSquare(side, u, v), oldFace);
                        }
                    }
                }
            }
            refresh();
        }

        private void readSquare(SculptureSquare square, CompoundNBT value) {
            SquareData data = new SquareData();
            data.material = value.func_74764_b("State") ? NBTUtil.func_190008_d(value.func_74775_l("State")) : null;
            data.source = data.material == null ? square.side : Direction.func_82600_a(value.func_74762_e("Source"));
            data.textureTurns = value.func_74762_e("TextureTurns") & 3;
            net.minecraft.util.ResourceLocation id = net.minecraft.util.ResourceLocation.func_208304_a(value.func_74779_i("Gel"));
            Block gel = id == null ? null : ForgeRegistries.BLOCKS.getValue(id);
            data.gel = gel instanceof AbstractGelBlock ? gel : null;
            SculpturePatterns.Layout layout = SculpturePatterns.Layout.of(value.func_74762_e("Style"));
            if (layout == SculpturePatterns.Layout.VERTICAL_PAIR && square.side.func_176740_k() == Direction.Axis.X
                && !value.func_74767_n("PatternAxes")) {
                layout = SculpturePatterns.Layout.HORIZONTAL_PAIR;
            }
            if (layout != SculpturePatterns.Layout.SINGLE && SculpturePatterns.supports(data.material)) {
                // Split old oversized layouts into groups of the native size.
                data.style = layout.ordinal();
                int savedU = Math.max(0, Math.min(square.u, value.func_74762_e("GroupU")));
                int savedV = Math.max(0, Math.min(square.v, value.func_74762_e("GroupV")));
                data.originU = square.u - (square.u - savedU) % layout.width(square.side);
                data.originV = square.v - (square.v - savedV) % layout.height(square.side);
            }
            if (data.material != null || data.gel != null) {
                squares.put(square.key(), data);
            }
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
