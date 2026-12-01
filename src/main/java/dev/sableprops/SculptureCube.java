package dev.sableprops;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.EntityClassification;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUseContext;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Hand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.network.NetworkHooks;
import net.minecraftforge.registries.ForgeRegistries;
import net.portalmod.common.sorted.cube.Cube;

/** The Sculpture item's crouch-place variant is a PortalMod cube, not a decoration. */
public final class SculptureCube extends Cube {
    public static EntityType<SculptureCube> type;
    public SculptureCube(EntityType<? extends net.minecraft.entity.LivingEntity> type,World world) {
        super(type,world);
        // Glacier's shared profile is for PortalMod's 13-pixel storage model.
        // This model is 12 pixels; its live entity dimensions are the exact hull.
        getPersistentData().func_74757_a("GlacierUseOriginalCubeCollision",true);
    }
    static void register(IEventBus bus) {
        bus.addGenericListener(EntityType.class,(RegistryEvent.Register<EntityType<?>> event)->{
            type=EntityType.Builder.<SculptureCube>func_220322_a(SculptureCube::new,EntityClassification.MISC)
                .func_220321_a(.75f,.75f).func_206830_a("sableprops:sculpture_cube");
            event.getRegistry().register(type.setRegistryName("sableprops","sculpture_cube"));
        });
        bus.addListener((EntityAttributeCreationEvent event)->event.put(type,Cube.createAttributes().func_233813_a_()));
    }
    public static ItemStack item() {return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("sableprops","sculpture")));}
    public static boolean held(ItemStack stack) {return new ResourceLocation("sableprops","sculpture").equals(stack.func_77973_b().getRegistryName());}
    public static ActionResultType place(ItemUseContext context) {
        World world=context.func_195991_k();PlayerEntity player=context.func_195999_j();
        BlockPos clicked=context.func_195995_a();
        net.minecraft.block.BlockState state=world.func_180495_p(clicked);
        if(player!=null&&player.func_225608_bj_()&&state.func_177230_c() instanceof net.portalmod.common.sorted.cubedropper.CubeDropperBlock) {
            BlockPos main=((net.portalmod.common.sorted.cubedropper.CubeDropperBlock)state.func_177230_c()).getMainPosition(state,clicked);
            if(!world.func_175660_a(player,main)||!player.func_175151_a(main,context.func_196000_l(),context.func_195996_i())) return ActionResultType.FAIL;
            if(!world.field_72995_K) {
                net.minecraft.tileentity.TileEntity tile=world.func_175625_s(main);
                if(!(tile instanceof net.portalmod.common.sorted.cubedropper.CubeDropperTileEntity)) return ActionResultType.FAIL;
                net.portalmod.common.sorted.cubedropper.CubeDropperTileEntity dropper=(net.portalmod.common.sorted.cubedropper.CubeDropperTileEntity)tile;
                if(!player.field_71075_bZ.field_75098_d) {
                    if(dropper.getEntityType().orElse(null)==type) player.func_191521_c(new ItemStack(context.func_195996_i().func_77973_b()));
                    else dropper.dropEgg();
                    context.func_195996_i().func_190918_g(1);
                }
                dropper.removeAllEntities();dropper.setEntityNBT(type);dropper.func_70296_d();
                world.func_184138_a(main,dropper.func_195044_w(),dropper.func_195044_w(),3);
            }
            return ActionResultType.SUCCESS;
        }
        return place(context.func_195991_k(),context.func_195999_j(),context.func_221531_n(),context.func_195996_i(),context.func_221532_j(),
            Vector3d.func_237491_b_(context.func_196000_l().func_176730_m()),context.func_195995_a());
    }
    static ActionResultType place(World world,PlayerEntity player,Hand hand,ItemStack stack,Vector3d point,Vector3d normal,BlockPos surface) {
        if(player==null||!player.func_225608_bj_()||!world.func_175660_a(player,surface)
            ||!player.func_175151_a(new BlockPos(point),player.func_174811_aO(),stack)) return ActionResultType.FAIL;
        if(world.field_72995_K) return ActionResultType.SUCCESS;
        SculptureCube cube=type.func_200721_a(world);if(cube==null) return ActionResultType.FAIL;
        cube.field_70177_z=player.field_70177_z;
        Vector3d pivot=SculptureSpawning.outsideFace(point,normal,PropGeometry.localBox(cube),Rotations.upright(cube.field_70177_z));
        cube.func_70107_b(pivot.field_72450_a,pivot.field_72448_b-.375,pivot.field_72449_c);
        if(!world.func_226665_a__(cube,cube.func_174813_aQ())||!world.func_217376_c(cube)) return ActionResultType.FAIL;
        cube.onSpawnedByPlayer();
        if(!player.field_71075_bZ.field_75098_d) stack.func_190918_g(1);
        world.func_184133_a(null,cube.func_233580_cy_(),Sculpture.placeholder().getSoundType(world,new BlockPos(point),cube).func_185841_e(),net.minecraft.util.SoundCategory.BLOCKS,.6f,1);
        return ActionResultType.SUCCESS;
    }
    @Override public net.minecraft.network.IPacket<?> func_213297_N() {return NetworkHooks.getEntitySpawningPacket(this);}
    @Override public ItemStack getPickedResult(RayTraceResult target) {return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("sableprops","sculpture")));}
}
