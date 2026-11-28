package dev.sableprops;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.registries.ForgeRegistries;

final class GelGunGameProbe {
    static void check(ServerWorld world,BlockPos pos)throws Exception {
        Block gel=block("portalmod:repulsion_gel"),clean=block("moregels:cleansing_gel");
        for(boolean more:new boolean[]{false,true}) for(double angle:new double[]{0,27}) {
            world.func_180501_a(pos,block("sableprops:sculpture").func_176223_P(),2);
            Sculpture.Tile tile=(Sculpture.Tile)world.func_175625_s(pos);
            tile.setAnimation(new SculptureTransform(80,8,80,0,0,0,angle,angle,0,40,4,40),null);
            SculptureSquare square=new SculptureSquare(Direction.UP,2,2);
            PanelFrame frame=tile.frame();
            Vector3d point=frame.center.func_178787_e(PropGeometry.rotate(frame.rotation,square.bounds(frame.localBox,0).func_189972_c()));
            Vector3d normal=PropGeometry.rotate(frame.rotation,new Vector3d(0,1,0));
            shoot(world,more,gel,point,normal);
            require(tile.gel(square)==gel,"Gun missed visible Sculpture: more="+more+" angle="+angle);
            require(tile.gel(new SculptureSquare(Direction.UP,0,0))==null,"Gun coated outside splash radius");
            shoot(world,more,more?clean:net.minecraft.block.Blocks.field_150355_j,point,normal);
            require(tile.gel(square)==null,"Gun cleaner did not wash Sculpture");
            world.func_180501_a(pos,net.minecraft.block.Blocks.field_150350_a.func_176223_P(),2);
        }
        Entity prop=ForgeRegistries.ENTITIES.getValue(new ResourceLocation("portalmod:storage_cube")).func_200721_a(world);
        prop.func_70107_b(pos.func_177958_n(),pos.func_177956_o()+8,pos.func_177952_p());world.func_217376_c(prop);
        try {
            ((PropAccess)prop).sableprops$applyGel(GelType.REPULSION,0x0055ff);
            Class<?> coats=Class.forName("net.moregels.common.coat.GelCoats");
            coats.getMethod("set",Entity.class,Block.class).invoke(null,prop,clean);
            require(((PropAccess)prop).sableprops$coating().gel==GelType.NONE,"Cleansing left our coating on prop");
            require(coats.getMethod("get",Entity.class).invoke(null,prop)==null,"Cleansing became a prop coating");
            ((PropAccess)prop).sableprops$applyGel(GelType.REPULSION,0x0055ff);
            coats.getMethod("set",Entity.class,Block.class).invoke(null,prop,null);
            require(((PropAccess)prop).sableprops$coating().gel==GelType.REPULSION,"Native coat synchronization washed independent physics coating");
            coats.getMethod("wash",Entity.class).invoke(null,prop);
            require(((PropAccess)prop).sableprops$coating().gel==GelType.NONE,"Explicit wash no longer clears independent physics coating");
            coats.getMethod("set",Entity.class,Block.class).invoke(null,prop,block("portalmod:propulsion_gel"));
            GelCoating converted=((PropAccess)prop).sableprops$coating();
            require(converted.gel==GelType.PROPULSION,"Native propulsion coat did not become our coating");
            require(converted.rgb==GelType.PROPULSION.rgb(),"Native propulsion coat kept foreign colour");
        } finally {prop.func_70106_y();}
        for(boolean more:new boolean[]{false,true}) bounce(world,pos.func_177982_a(more?12:0,20,0),more,gel);
    }
    private static void bounce(ServerWorld world,BlockPos floor,boolean more,Block gel)throws Exception {
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++) world.func_180501_a(floor.func_177982_a(x,0,z),net.minecraft.block.Blocks.field_150348_b.func_176223_P(),2);
        Entity prop=ForgeRegistries.ENTITIES.getValue(new ResourceLocation("portalmod:storage_cube")).func_200721_a(world);
        prop.func_70107_b(floor.func_177958_n()+.5,floor.func_177956_o()+1.03,floor.func_177952_p()+.5);world.func_217376_c(prop);
        Entity shot=more?(Entity)Class.forName("net.moregels.common.paintgun.PaintBlobEntity").getConstructor(World.class,Block.class).newInstance(world,gel)
            :(Entity)Class.forName("ua.axolotl.portalmodadditions.entity.GelBallEntity").getConstructor(World.class,double.class,double.class,double.class,Block.class,float.class).newInstance(world,prop.func_226277_ct_(),prop.func_226278_cu_()+1,prop.func_226281_cx_(),gel,.5f);
        try {
            java.lang.reflect.Method hit=shot.getClass().getDeclaredMethod("func_70227_a",net.minecraft.util.math.RayTraceResult.class);hit.setAccessible(true);
            hit.invoke(shot,new net.minecraft.util.math.EntityRayTraceResult(prop));
            java.lang.reflect.Field levels=PropSimulation.class.getDeclaredField("LEVELS");levels.setAccessible(true);Object sim=((java.util.Map<?,?>)levels.get(null)).get(world);
            java.lang.reflect.Method tick=PropSimulation.class.getDeclaredMethod("tick");tick.setAccessible(true);tick.invoke(sim);
            java.lang.reflect.Field props=PropSimulation.class.getDeclaredField("props");props.setAccessible(true);Object state=((java.util.Map<?,?>)props.get(sim)).get(prop);
            java.lang.reflect.Field bodyField=state.getClass().getDeclaredField("body");bodyField.setAccessible(true);NativeSpace.Body body=(NativeSpace.Body)bodyField.get(state);
            require(body.material()==GelType.REPULSION,"Gun coating did not reach physics material: more="+more+" material="+body.material());
            double peak=prop.func_226278_cu_();
            for(int i=0;i<150;i++) {tick.invoke(sim);peak=Math.max(peak,prop.func_226278_cu_());}
            double rise=peak-floor.func_177956_o()-1;
            require(rise>4.6&&rise<5.5,"Gun-coated bounce height was "+rise+" more="+more);
        } finally {shot.func_70106_y();prop.func_70106_y();}
    }
    private static void shoot(ServerWorld world,boolean more,Block gel,Vector3d point,Vector3d normal)throws Exception {
        Vector3d from=point.func_178787_e(normal.func_186678_a(.8));
        Entity shot=more?(Entity)Class.forName("net.moregels.common.paintgun.PaintBlobEntity").getConstructor(World.class,Block.class).newInstance(world,gel)
            :(Entity)Class.forName("ua.axolotl.portalmodadditions.entity.GelBallEntity").getConstructor(World.class,double.class,double.class,double.class,Block.class,float.class).newInstance(world,from.field_72450_a,from.field_72448_b,from.field_72449_c,gel,.5f);
        shot.func_70107_b(from.field_72450_a,from.field_72448_b,from.field_72449_c);shot.func_213317_d(normal.func_186678_a(-1.2));
        try {shot.func_70071_h_();}finally{shot.func_70106_y();}
    }
    private static Block block(String id){Block b=ForgeRegistries.BLOCKS.getValue(new ResourceLocation(id));require(b!=null,"Missing "+id);return b;}
    private static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
