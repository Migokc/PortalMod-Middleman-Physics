package dev.sableprops;

import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.portalmod.common.blocks.QuadBlock;
import net.portalmod.common.sorted.button.SuperButtonBlock;

/** Prop-only contact assistance for the complete four-part button. */
final class ButtonPhysics {
    private static final java.util.Map<World,java.util.Map<BlockPos,java.util.UUID>> OWNERS=new java.util.WeakHashMap<>();
    private ButtonPhysics() {}

    static Vector3d center(SuperButtonBlock button,BlockState state,BlockPos position) {
        List<BlockPos> cells=button.getAllBlocks(position,state.func_177229_b(QuadBlock.CORNER),state.func_177229_b(QuadBlock.FACING));
        Vector3d center=Vector3d.field_186680_a;
        for(BlockPos cell:cells) center=center.func_178787_e(Vector3d.func_237489_a_(cell));
        return center.func_186678_a(1d/cells.size());
    }

    static Vector3d align(Vector3d position,Vector3d velocity,Vector3d center,Vector3d normal) {
        Vector3d error=center.func_178788_d(position);
        error=error.func_178788_d(normal.func_186678_a(error.func_72430_b(normal)));
        Vector3d tangent=velocity.func_178788_d(normal.func_186678_a(velocity.func_72430_b(normal)));
        if(tangent.func_72433_c()>5 || error.func_72433_c()>1.4) return velocity;
        Vector3d target=error.func_186678_a(4);
        double speed=target.func_72433_c();
        if(speed>2) target=target.func_186678_a(2/speed);
        return velocity.func_178787_e(target.func_178788_d(tangent));
    }

    static void assist(World world,NativeSpace.Body body,AxisAlignedBB bounds) {
        if(!(body.entity instanceof net.portalmod.common.sorted.cube.Cube)) return;
        for(BlockPos pos:BlockPos.func_239581_a_(bounds.func_186662_g(.1)).map(BlockPos::func_185334_h).toArray(BlockPos[]::new)) {
            BlockState state=world.func_180495_p(pos);
            if(!(state.func_177230_c() instanceof SuperButtonBlock)) continue;
            SuperButtonBlock button=(SuperButtonBlock)state.func_177230_c();
            Vector3d normal=Vector3d.func_237491_b_(state.func_177229_b(QuadBlock.FACING).func_176730_m());
            net.minecraft.util.math.shapes.VoxelShape shape=state.func_196952_d(world,pos);
            if(shape.func_197766_b()||normal.func_72430_b(body.up())<.7||Math.abs(body.velocity().func_72430_b(normal))>1.5) continue;
            boolean contact=false;double plane=Double.NEGATIVE_INFINITY;
            // Glacier's cube button has raised rails and a recessed center.
            // The union AABB's top is not the surface supporting the cube.
            for(AxisAlignedBB local:shape.func_197756_d()) {
                AxisAlignedBB surface=local.func_186670_a(pos);
                plane=Math.max(plane,surface.func_189972_c().func_72430_b(normal)+PortalFit.span(surface,normal)*.5);
                double gap=bounds.func_189972_c().func_178788_d(surface.func_189972_c()).func_72430_b(normal)
                    -(PortalFit.span(bounds,normal)+PortalFit.span(surface,normal))*.5;
                if(gap>=-.1&&gap<=.08&&bounds.func_186662_g(.08).func_72326_a(surface)) contact=true;
            }
            if(!contact) continue;
            Vector3d target=center(button,state,pos);
            java.util.Map<BlockPos,java.util.UUID> owners=OWNERS.computeIfAbsent(world,ignored->new java.util.HashMap<>());
            BlockPos key=new BlockPos(target);
            List<AxisAlignedBB> triggers=new java.util.ArrayList<>();
            for(BlockPos cell:button.getAllBlocks(pos,state.func_177229_b(QuadBlock.CORNER),state.func_177229_b(QuadBlock.FACING))) {
                BlockState part=world.func_180495_p(cell);
                if(part.func_177230_c()==button) triggers.add(button.getTrigger(part,cell).func_186662_g(.025));
            }
            java.util.UUID owner=PropSimulation.buttonPresser(world,triggers,target,owners.get(key));
            if(owner==null) owners.remove(key);else owners.put(key,owner);
            if(owner!=null&&!owner.equals(body.entity.func_110124_au())) continue;
            Vector3d tangent=body.velocity().func_178788_d(normal.func_186678_a(body.velocity().func_72430_b(normal)));
            Vector3d delta=target.func_178788_d(body.center());delta=delta.func_178788_d(normal.func_186678_a(delta.func_72430_b(normal)));
            if(tangent.func_72433_c()>5||delta.func_72433_c()>1.4) continue;
            body.velocity(align(body.center(),body.velocity(),target,normal));
            body.buttonNormal=normal;
            body.buttonPlane=plane;
            return;
        }
    }
}
