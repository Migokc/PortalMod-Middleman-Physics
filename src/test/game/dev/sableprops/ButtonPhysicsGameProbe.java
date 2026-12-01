package dev.sableprops;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.registries.ForgeRegistries;
import net.portalmod.common.blocks.QuadBlock;
import net.portalmod.common.entities.TestElementEntity;
import net.portalmod.common.sorted.button.QuadBlockCorner;
import net.portalmod.common.sorted.button.SuperButtonBlock;
import net.portalmod.core.init.EntityInit;

final class ButtonPhysicsGameProbe {
    static void check(ServerWorld world,BlockPos pos)throws Exception {
        for(String id:new String[]{"portalmod:super_button","glacier:cube_super_button"}) {
            Block block=ForgeRegistries.BLOCKS.getValue(new ResourceLocation(id));
            if(!(block instanceof SuperButtonBlock)) {if(id.startsWith("glacier:"))continue;throw new AssertionError("Missing core button");}
            SuperButtonBlock button=(SuperButtonBlock)block;
            QuadBlockCorner first=QuadBlockCorner.values()[0];
            BlockState origin=button.func_176223_P().func_206870_a(QuadBlock.FACING,Direction.UP).func_206870_a(QuadBlock.CORNER,first);
            Vector3d center=ButtonPhysics.center(button,origin,pos);
            for(QuadBlockCorner corner:QuadBlockCorner.values()) {
                BlockPos cell=button.getOtherBlock(pos,first,corner,Direction.UP);
                BlockState state=origin.func_206870_a(QuadBlock.CORNER,corner);
                world.func_180501_a(cell.func_177977_b(),Blocks.field_150348_b.func_176223_P(),2);
                world.func_180501_a(cell,state,2);
                if(ButtonPhysics.center(button,state,cell).func_72436_e(center)>1e-9) throw new AssertionError("Each button quadrant must target the same full center");
            }
            TestElementEntity cube=EntityInit.STORAGE_CUBE.get().func_200721_a(world);
            cube.func_70107_b(center.field_72450_a+.35,pos.func_177956_o()+.8,center.field_72449_c-.3);
            world.func_217376_c(cube);
            try {
                GlacierUpdateGameProbe.tick(world);
                NativeSpace.Body initial=GlacierUpdateGameProbe.body(world,cube);
                initial.snapRotation(Rotations.upright(165));
                for(int tick=0;tick<140;tick++) GlacierUpdateGameProbe.tick(world);
                Vector3d actual=GlacierUpdateGameProbe.body(world,cube).center();
                double error=Math.hypot(actual.field_72450_a-center.field_72450_a,actual.field_72449_c-center.field_72449_c);
                if(error>.12) {
                    NativeSpace.Body body=GlacierUpdateGameProbe.body(world,cube);
                    Vector3d before=body.velocity();
                    ButtonPhysics.assist(world,body,PropGeometry.worldBounds(PropGeometry.localBox(cube),body.center(),body.rotation()));
                    System.out.println("BUTTON_DIAGNOSTIC velocityBefore="+before+" afterAssist="+body.velocity()+" bounds="+PropGeometry.worldBounds(PropGeometry.localBox(cube),body.center(),body.rotation())+" plate="+world.func_180495_p(pos).func_196952_d(world,pos).func_197752_a().func_186670_a(pos));
                }
                if(error>.12) throw new AssertionError("Prop did not settle at full button center: "+id+" error="+error+" actual="+actual+" target="+center+" supported="+GlacierUpdateGameProbe.body(world,cube).bottomSupported()+" origin="+pos+" state="+world.func_180495_p(pos));
                Vector3d x=PropGeometry.rotate(GlacierUpdateGameProbe.body(world,cube).rotation(),new Vector3d(1,0,0));
                if(Math.max(Math.abs(x.field_72450_a),Math.abs(x.field_72449_c))<.998)
                    throw new AssertionError("Button did not align cube to its nearest equivalent angle: "+id+" x="+x+" velocity="+GlacierUpdateGameProbe.body(world,cube).velocity()+" angular="+GlacierUpdateGameProbe.body(world,cube).spin()+" supported="+GlacierUpdateGameProbe.body(world,cube).bottomSupported());
                TestElementEntity second=EntityInit.STORAGE_CUBE.get().func_200721_a(world);
                second.field_70177_z=0;
                second.func_70107_b(cube.func_226277_ct_()+.8,cube.func_226278_cu_(),cube.func_226281_cx_());world.func_217376_c(second);
                try {
                    GlacierUpdateGameProbe.tick(world);
                    NativeSpace.Body other=GlacierUpdateGameProbe.body(world,second);other.velocity(Vector3d.field_186680_a);
                    ButtonPhysics.assist(world,other,PropGeometry.worldBounds(PropGeometry.localBox(second),other.center(),other.rotation()));
                    if(other.velocity().func_72433_c()>.001)throw new AssertionError("Occupied button attracts a second cube: "+other.velocity());
                    cube.func_70106_y();GlacierUpdateGameProbe.tick(world);other.velocity(Vector3d.field_186680_a);
                    ButtonPhysics.assist(world,other,PropGeometry.worldBounds(PropGeometry.localBox(second),other.center(),other.rotation()));
                    if(other.velocity().func_72433_c()<.01)throw new AssertionError("Button did not release its old presser");
                } finally {second.func_70106_y();}
                System.out.println("BUTTON_PHYSICS_PASS "+id+" shared quadrant center, resting prop error="+error);
            } finally {cube.func_70106_y();}
            pos=pos.func_177982_a(6,0,0);
        }
    }
}
