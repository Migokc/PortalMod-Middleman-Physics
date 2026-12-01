package dev.sableprops.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sableprops.PhysicsProps;
import dev.sableprops.PropAccess;
import dev.sableprops.PropGeometry;
import dev.sableprops.PropPose;
import net.minecraft.client.entity.player.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Matrix3f;

public final class PropRendering {
    private static final ThreadLocal<java.util.Deque<Root>> ROOTS=ThreadLocal.withInitial(java.util.ArrayDeque::new);
    private static final java.util.Map<Entity,Prediction> PREDICTIONS=new java.util.WeakHashMap<>();
    private static long frame;
    private static float framePartial=Float.NaN;
    private PropRendering() {}

    /** Capture the feet frame before Pehkui and renderer-specific model transforms. */
    public static void begin(Entity entity,MatrixStack matrix) {
        if(!PhysicsProps.active(entity)&&!(entity instanceof dev.sableprops.SculptureCube)) return;
        Root root=new Root(entity,matrix);
        if(root.valid) ROOTS.get().push(root);
    }
    public static void end(Entity entity,MatrixStack matrix) {
        Root root=ROOTS.get().peek();
        if(root!=null && root.entity==entity && root.matrix==matrix) ROOTS.get().pop();
    }
    public static void newFrame() { ROOTS.get().clear(); frame++;framePartial=Float.NaN; }
    public static void framePartial(float partial) {framePartial=partial;}

    public static PropPose pose(Entity entity, float partialTick) {
        PropPose pose = PhysicsProps.active(entity) ? ((PropAccess) entity).sableprops$renderPose(partialTick) : null;
        if (pose != null && entity.func_184187_bx() instanceof ClientPlayerEntity
            && pose.carryOffset.func_189985_c() < .25 * .25) {
            return pose.predictHeldYaw(entity.func_184187_bx().field_70177_z);
        }
        return pose;
    }

    public static Vector3d feet(Entity entity, PropPose pose, float partialTick) {
        boolean held=entity.func_184187_bx() instanceof ClientPlayerEntity;
        Prediction prediction=PREDICTIONS.get(entity);
        if(!held&&prediction==null) return pose.feet;
        if(prediction==null) {prediction=new Prediction();PREDICTIONS.put(entity,prediction);}
        if(prediction.frame==frame) return prediction.feet;
        long now=System.nanoTime();
        double seconds=prediction.time==0?1d/60:(now-prediction.time)*1e-9;
        prediction.time=now;prediction.frame=frame;
        Vector3d anchor=held?PropPose.vanillaFeet(entity,Float.isFinite(framePartial)?framePartial:partialTick):null;
        // A server epoch owns portal crossings. Never predict across an opening
        // with an unconfirmed coordinate frame or blend through its backing wall.
        if(held&&!net.portalmod.common.sorted.portal.PortalEntity.getOpenPortals(entity.field_70170_p,
            new AxisAlignedBB(pose.feet,anchor).func_186662_g(1),portal->true).isEmpty()) held=false;
        prediction.feet=prediction.state.sample(pose,anchor,held,seconds,
            (from,to)->dev.sableprops.SculptureCollision.clipHeldVisual(entity,pose,from,to));
        Vector3d result=prediction.feet;
        if(!prediction.state.active()&&!held) PREDICTIONS.remove(entity);
        return result;
    }
    private static final class Prediction {
        final dev.sableprops.HeldPrediction state=new dev.sableprops.HeldPrediction();
        long time,frame=Long.MIN_VALUE;Vector3d feet;
    }

    public static AxisAlignedBB bounds(Entity entity, float partialTick, AxisAlignedBB fallback) {
        PropPose pose = pose(entity, partialTick);
        if (pose == null) {
            return fallback;
        }
        Vector3d pivot = feet(entity, pose, partialTick).func_72441_c(0, entity.func_213302_cg() * 0.5, 0);
        return PropGeometry.worldBounds(PropGeometry.localBox(entity), pivot, pose.rotation);
    }

    public static void worldFrame(Entity entity,MatrixStack matrix) {
        Root root=ROOTS.get().peek();
        if(root!=null&&root.entity==entity&&root.matrix==matrix) {
            matrix.func_227866_c_().func_227870_a_().func_226591_a_();matrix.func_227866_c_().func_227870_a_().func_226595_a_(root.position);
            matrix.func_227866_c_().func_227872_b_().func_226114_a_(root.normal);
        }
    }
    public static void rotate(Entity entity, MatrixStack matrix, Quaternion rotation) {
        rotate(entity, matrix, rotation, 1);
    }

    public static void rotate(Entity entity, MatrixStack matrix, Quaternion rotation, float partial) {
        Root root=ROOTS.get().peek();
        if(root!=null && root.entity==entity && root.matrix==matrix) {
            MatrixStack.Entry entry=matrix.func_227866_c_();
            Matrix4f local=new Matrix4f(root.inverse); local.func_226595_a_(entry.func_227870_a_());
            Matrix3f localNormal=new Matrix3f(root.inverseNormal); localNormal.func_226118_b_(entry.func_227872_b_());
            entry.func_227870_a_().func_226591_a_(); entry.func_227870_a_().func_226595_a_(root.position);
            entry.func_227872_b_().func_226114_a_(root.normal);
            double center=entity.func_213302_cg()*.5;
            double modelCenter=center*PropModelScale.height(entity,partial)/PropModelScale.boxHeight(entity);
            matrix.func_227861_a_(0,center,0); matrix.func_227863_a_(rotation); matrix.func_227861_a_(0,-modelCenter,0);
            entry.func_227870_a_().func_226595_a_(local); entry.func_227872_b_().func_226118_b_(localNormal);
            return;
        }
        // Direct model callers without a dispatcher frame retain the Pehkui fallback.
        float width = PropModelScale.width(entity, partial), height = PropModelScale.height(entity, partial);
        // Pehkui scales the parent stack. Physics rotates already-scaled hulls,
        // so rotate in world units, then restore model scale for the renderer.
        if (width != 1 || height != 1) matrix.func_227862_a_(1 / width, 1 / height, 1 / width);
        double center = entity.func_213302_cg() * 0.5;
        matrix.func_227861_a_(0, center, 0);
        matrix.func_227863_a_(rotation);
        double modelCenter = center * height / PropModelScale.boxHeight(entity);
        matrix.func_227861_a_(0, -modelCenter, 0);
        if (width != 1 || height != 1) matrix.func_227862_a_(width, height, width);
    }

    private static final class Root {
        final Entity entity; final MatrixStack matrix;
        final Matrix4f position,inverse; final Matrix3f normal,inverseNormal; final boolean valid;
        Root(Entity entity,MatrixStack matrix) {
            this.entity=entity;this.matrix=matrix;
            position=new Matrix4f(matrix.func_227866_c_().func_227870_a_()); inverse=new Matrix4f(position);
            normal=new Matrix3f(matrix.func_227866_c_().func_227872_b_()); inverseNormal=new Matrix3f(normal);
            valid=inverse.func_226600_c_() && inverseNormal.func_226123_f_();
        }
    }

    public static Vector3d lightProbe(Entity entity, PropPose pose, float partialTick) {
        Vector3d sample = feet(entity, pose, partialTick).func_72441_c(0, entity.func_213302_cg() * 0.65 + 0.02, 0);
        BlockPos block = new BlockPos(sample);
        if (entity.field_70170_p.func_180495_p(block).func_196952_d(entity.field_70170_p, block).func_197766_b()) {
            return sample;
        }
        for (Direction direction : new Direction[] {Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST}) {
            BlockPos neighbor = block.func_177972_a(direction);
            if (entity.field_70170_p.func_180495_p(neighbor).func_196952_d(entity.field_70170_p, neighbor).func_197766_b()) {
                return new Vector3d(neighbor.func_177958_n() + 0.5, neighbor.func_177956_o() + 0.5, neighbor.func_177952_p() + 0.5);
            }
        }
        return sample;
    }
}
