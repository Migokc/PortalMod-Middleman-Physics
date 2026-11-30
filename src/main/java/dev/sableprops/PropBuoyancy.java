package dev.sableprops;

import net.minecraft.entity.Entity;
import net.minecraft.fluid.FluidState;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;

/** Glacier's selected-fluid float control, applied to the rotated native hull. */
final class PropBuoyancy {
    private PropBuoyancy() {}
    static void apply(World world,Entity entity,NativeSpace.Body body,AxisAlignedBB local) {
        if(!AddonSupport.loaded("glacier")||!GlacierPhysics.buoyant(entity)) return;
        Vector3d pivot=body.center();
        AxisAlignedBB hull=PropGeometry.worldBounds(local,pivot,body.rotation());
        double surface=Double.NEGATIVE_INFINITY;
        for(BlockPos cell:BlockPos.func_218278_a(new BlockPos(hull.field_72340_a,hull.field_72338_b,hull.field_72339_c),
            new BlockPos(hull.field_72336_d,hull.field_72337_e,hull.field_72334_f))) {
            if(!world.func_175667_e(cell)) continue;
            FluidState fluid=world.func_204610_c(cell);
            if(fluid.func_206888_e()||!GlacierPhysics.floatsIn(entity,fluid)) continue;
            double top=cell.func_177956_o()+fluid.func_215679_a(world,cell);
            AxisAlignedBB water=new AxisAlignedBB(cell.func_177958_n(),cell.func_177956_o(),cell.func_177952_p(),cell.func_177958_n()+1,top,cell.func_177952_p()+1);
            if(!PropGeometry.overlaps(local,pivot,body.rotation(),water)) continue;
            for(int y=cell.func_177956_o()+1;y<Math.min(256,cell.func_177956_o()+33);y++) {
                BlockPos above=new BlockPos(cell.func_177958_n(),y,cell.func_177952_p());
                if(!world.func_175667_e(above)) break;
                FluidState next=world.func_204610_c(above);
                if(!GlacierPhysics.floatsIn(entity,next)||next.func_206888_e()) break;
                top=y+next.func_215679_a(world,above);
            }
            surface=Math.max(surface,top);
        }
        if(!Double.isFinite(surface)) return;
        double center=pivot.func_178787_e(PropGeometry.rotate(body.rotation(),local.func_189972_c())).field_72448_b;
        double error=surface-center;
        Vector3d velocity=body.velocity();
        double target=Math.max(-2.8,Math.min(2.8,error*3.6));
        double vertical=velocity.field_72448_b*.7+target*.3;
        if(Math.abs(error)<.018&&Math.abs(vertical)<.15) vertical=0;
        body.gravity(Direction.DOWN,0);
        body.velocity(new Vector3d(velocity.field_72450_a*.92,vertical,velocity.field_72449_c*.92));
        entity.field_70143_R=0;
    }
}
