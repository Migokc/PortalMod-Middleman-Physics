package dev.sableprops;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityType;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.portalmod.common.items.WrenchItem;

public final class GelHelper extends Block {
    private static final Map<World, Map<BlockPos, GelSettings>> HELPERS =
        Collections.synchronizedMap(new WeakHashMap<>());
    private static GelHelper block;
    private static Item helperItem;
    private static TileEntityType<HelperTile> tileType;
    static final ItemGroup TAB = new ItemGroup("sableprops") {
        @Override
        public ItemStack func_78016_d() {
            return new ItemStack(tabIcon);
        }
    };
    private static Item tabIcon;

    private GelHelper() {
        super(Properties.func_200945_a(Material.field_151573_f).func_200942_a().func_200946_b()
            .func_200948_a(.5f, 1200f).func_200947_a(SoundType.field_185852_e));
        setRegistryName("sableprops", "gel_helper");
    }

    static void register(IEventBus mod, IEventBus forge) {
        mod.addGenericListener(Block.class, GelHelper::registerBlock);
        mod.addGenericListener(Item.class, GelHelper::registerItem);
        mod.addGenericListener(TileEntityType.class, GelHelper::registerTile);
        forge.addListener(GelHelper::login);
        forge.addListener(GelHelper::changeDimension);
        forge.addListener(GelHelper::breakBlock);
        GelHelperNetwork.register();
    }

    private static void registerBlock(RegistryEvent.Register<Block> event) {
        block = new GelHelper();
        event.getRegistry().register(block);
    }

    private static void registerItem(RegistryEvent.Register<Item> event) {
        helperItem = new BlockItem(block, new Item.Properties().func_200916_a(TAB)).setRegistryName(block.getRegistryName());
        tabIcon = new Item(new Item.Properties()).setRegistryName("sableprops", "tab_icon");
        event.getRegistry().registerAll(helperItem, tabIcon);
    }

    private static void registerTile(RegistryEvent.Register<TileEntityType<?>> event) {
        tileType = TileEntityType.Builder.func_223042_a(HelperTile::new, block).func_206865_a(null);
        event.getRegistry().register(tileType.setRegistryName(block.getRegistryName()));
    }

    @Override
    public boolean hasTileEntity(BlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(BlockState state, IBlockReader world) {
        return new HelperTile();
    }

    @Override
    public BlockRenderType func_149645_b(BlockState state) {
        return BlockRenderType.INVISIBLE;
    }

    @Override
    public VoxelShape func_220053_a(BlockState state, IBlockReader world, BlockPos pos, ISelectionContext context) {
        return context.getEntity() instanceof PlayerEntity && holdingTool((PlayerEntity) context.getEntity())
            ? VoxelShapes.func_197868_b() : VoxelShapes.func_197880_a();
    }

    @Override
    public ActionResultType func_225533_a_(BlockState state, World world, BlockPos pos, PlayerEntity player,
        Hand hand, BlockRayTraceResult hit) {
        if (!holdingTool(player)) {
            return ActionResultType.PASS;
        }
        if (player instanceof ServerPlayerEntity && canEdit(player, pos)) {
            TileEntity tile = world.func_175625_s(pos);
            if (tile instanceof HelperTile) {
                GelHelperNetwork.open((ServerPlayerEntity) player, pos, ((HelperTile) tile).settings);
                if (Sculpture.wrench(player.func_184586_b(hand))) {
                    WrenchItem.playUseSound(world, hit.func_216347_e());
                }
            }
        }
        return ActionResultType.func_233537_a_(world.field_72995_K);
    }

    static boolean canEdit(PlayerEntity player, BlockPos pos) {
        return holdingTool(player) && !player.func_175149_v() && player.field_71075_bZ.field_75101_c
            && player.func_213303_ch().func_72436_e(Vector3d.func_237489_a_(pos)) <= 64
            && player.field_70170_p.func_175660_a(player, pos);
    }

    public static boolean holdingTool(PlayerEntity player) {
        return isTool(player.func_184614_ca()) || isTool(player.func_184592_cb());
    }

    private static boolean isTool(ItemStack stack) {
        Item item = stack.func_77973_b();
        return item == helperItem || item instanceof WrenchItem;
    }

    private static void breakBlock(BlockEvent.BreakEvent event) {
        if (event.getState().func_177230_c() == block && !holdingTool(event.getPlayer())) {
            event.setCanceled(true);
        }
    }

    public static boolean present(World world) {
        Map<BlockPos, GelSettings> helpers = HELPERS.get(world);
        return helpers != null && !helpers.isEmpty();
    }

    public static GelSettings at(World world, Vector3d point) {
        double nearest = Double.POSITIVE_INFINITY;
        BlockPos best = null;
        GelSettings result = GelSettings.DEFAULT;
        for (Map.Entry<BlockPos, GelSettings> entry : all(world).entrySet()) {
            BlockPos pos = entry.getKey();
            GelSettings settings = entry.getValue();
            double strength = settings.volume.strength(point, pos);
            double distance = point.func_186679_c(pos.func_177958_n() + .5, pos.func_177956_o() + .5, pos.func_177952_p() + .5);
            if (strength > 0
                && (distance < nearest || distance == nearest && pos.compareTo(best) < 0)) {
                nearest = distance;
                best = pos;
                result = settings.withStrength(strength);
            }
        }
        return result;
    }

    public static GelSettings at(World world, BlockPos gel) {
        return at(world, Vector3d.func_237489_a_(gel));
    }

    public static void forEach(World world, BiConsumer<BlockPos, GelSettings> action) {
        all(world).forEach(action);
    }

    private static Map<BlockPos, GelSettings> all(World world) {
        return HELPERS.getOrDefault(world, Collections.emptyMap());
    }

    public static void update(World world, BlockPos pos, GelSettings settings) {
        if (settings != null) {
            HELPERS.computeIfAbsent(world, key -> new HashMap<>()).put(pos, settings);
        } else {
            Map<BlockPos, GelSettings> helpers = HELPERS.get(world);
            if (helpers != null) {
                helpers.remove(pos);
            }
        }
    }

    public static void replace(World world, Map<BlockPos, GelSettings> settings) {
        HELPERS.put(world, new HashMap<>(settings));
    }

    private static void login(PlayerEvent.PlayerLoggedInEvent event) {
        sendSettings(event.getPlayer());
    }

    private static void changeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        sendSettings(event.getPlayer());
    }

    private static void sendSettings(PlayerEntity player) {
        if (player instanceof ServerPlayerEntity) {
            GelHelperNetwork.snapshot((ServerPlayerEntity) player, all(player.field_70170_p));
        }
    }

    public static final class HelperTile extends TileEntity {
        private GelSettings settings = GelSettings.DEFAULT;
        private boolean registered;

        private HelperTile() {
            super(tileType);
        }

        void change(GelSettings value) {
            settings = value;
            func_70296_d();
            publish(value);
        }

        @Override
        public void onLoad() {
            if (func_145831_w() instanceof ServerWorld) {
                registered = true;
                publish(settings);
            }
        }

        @Override
        public void onChunkUnloaded() {
            unregister();
            super.onChunkUnloaded();
        }

        @Override
        public void func_145843_s() {
            unregister();
            super.func_145843_s();
        }

        private void unregister() {
            if (registered) {
                registered = false;
                publish(null);
            }
        }

        private void publish(GelSettings value) {
            ServerWorld level = (ServerWorld) func_145831_w();
            BlockPos pos = func_174877_v().func_185334_h();
            update(level, pos, value);
            GelHelperNetwork.update(level, pos, value);
        }

        @Override
        public CompoundNBT func_189515_b(CompoundNBT tag) {
            CompoundNBT saved = super.func_189515_b(tag);
            World world = func_145831_w();
            GelSettings value = world != null && world.field_72995_K
                ? all(world).getOrDefault(func_174877_v(), settings) : settings;
            value.write(saved);
            return saved;
        }

        @Override
        public void func_230337_a_(BlockState state, CompoundNBT tag) {
            super.func_230337_a_(state, tag);
            settings = GelSettings.read(tag);
            if (registered) {
                publish(settings);
            }
        }
    }
}
