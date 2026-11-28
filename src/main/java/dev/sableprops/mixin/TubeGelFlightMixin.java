package dev.sableprops.mixin;

import dev.sableprops.GelType;
import dev.sableprops.MoreGelsCoat;
import dev.sableprops.PanelGel;
import dev.sableprops.PhysicsProps;
import dev.sableprops.PropAccess;
import dev.sableprops.PropGeometry;
import dev.sableprops.PropPose;
import dev.sableprops.TubeGelWorld;
import java.util.Iterator;
import java.util.Optional;
import net.mcreator.portalmodmod.block.TubeGel.Colour;
import net.mcreator.portalmodmod.block.TubeGelFlight;
import net.mcreator.portalmodmod.block.TubeGelSplats;
import net.mcreator.portalmodmod.block.TubeGelFlight.Hit;
import net.mcreator.portalmodmod.block.TubeGelFlight.Parcel;
import net.mcreator.portalmodmod.block.TubeGelFlight.Run;
import net.mcreator.portalmodmod.block.TubeGelFlight.Surroundings;
import net.minecraft.entity.Entity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.portalmod.common.entities.TestElementEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.block.TubeGelFlight", remap = false)
abstract class TubeGelFlightMixin {
    @Unique private static final int SABLEPROPS_PROP_HIT = -1;
    @Unique private static final int SABLEPROPS_PANEL_HIT = -2;
    @Unique private static final ThreadLocal<Parcel> SABLEPROPS_PARCEL = new ThreadLocal<>();
    @Unique private static final ThreadLocal<PanelGel.Hit> SABLEPROPS_PANEL = new ThreadLocal<>();
    @Unique private static final ThreadLocal<Direction> SABLEPROPS_PANEL_FACE = new ThreadLocal<>();

    @Redirect(method = "fly", at = @At(value = "INVOKE", target = "Ljava/util/Iterator;next()Ljava/lang/Object;"))
    private static Object sableprops$trackFlyingParcel(Iterator<?> parcels) {
        Object parcel = parcels.next();
        SABLEPROPS_PARCEL.set((Parcel) parcel);
        return parcel;
    }

    @Inject(method = "fly", at = @At("RETURN"))
    private static void sableprops$finishFlight(Run run, Surroundings surroundings, CallbackInfo info) {
        SABLEPROPS_PARCEL.remove();
        SABLEPROPS_PANEL.remove();
        SABLEPROPS_PANEL_FACE.remove();
    }

    @Redirect(method = "fly", at = @At(value = "INVOKE",
        target = "Lnet/mcreator/portalmodmod/block/TubeGelFlight$Surroundings;firstHit([D[D)Lnet/mcreator/portalmodmod/block/TubeGelFlight$Hit;"))
    private static Hit sableprops$firstPropOrBlock(Surroundings surroundings, double[] from, double[] to) {
        Hit hit = surroundings.firstHit(from, to);
        Parcel parcel = SABLEPROPS_PARCEL.get();
        if (!(surroundings instanceof TubeGelWorld) || parcel == null) {
            return hit;
        }
        boolean washing = parcel.style.colour.water();
        if (!washing && !TubeGelSplats.paints(parcel.style.colour)) {
            return hit;
        }
        World world = ((TubeGelWorld) surroundings).sableprops$world();
        if (!TubeGelFlight.gelAt(parcel.style, parcel.u, world.func_82737_E() * 0.05)) {
            return hit;
        }
        Vector3d start = new Vector3d(from[0], from[1], from[2]);
        Vector3d end = new Vector3d(to[0], to[1], to[2]);
        double length = start.func_72438_d(end);
        if (length < 1e-8) {
            return hit;
        }
        double best = hit == null ? 1.000001 : hit.fraction;
        PanelGel.Hit panel = hit == null ? PanelGel.trace(world, start, end, best)
            : PanelGel.traceImpact(world, start, end, new BlockPos(hit.x, hit.y, hit.z), Direction.func_82600_a(hit.face), hit.fraction);
        SABLEPROPS_PANEL.set(panel);
        if (panel != null && panel.fraction < best + .0002) {
            best = Math.min(best, panel.fraction);
            BlockPos backing = PanelGel.splashCell(world, panel);
            SABLEPROPS_PANEL_FACE.set(PanelGel.splashDirection(world, panel, end.func_178788_d(start)));
            hit = new Hit(best, backing.func_177958_n(), backing.func_177956_o(), backing.func_177952_p(), SABLEPROPS_PANEL_HIT);
        }
        if (!washing && sableprops$gel(parcel) == GelType.NONE) {
            return hit;
        }
        for (TestElementEntity prop : world.func_175647_a(TestElementEntity.class, new AxisAlignedBB(start, end).func_186662_g(1.5),
            entity -> PhysicsProps.active(entity) && entity.func_70089_S() && !entity.isFizzling())) {
            PropAccess access = (PropAccess) prop;
            if (washing && access.sableprops$coating().gel == GelType.NONE && !MoreGelsCoat.coated(prop)) {
                continue;
            }
            PropPose pose = access.sableprops$renderPose(1);
            if (pose != null) {
                Optional<Vector3d> contact = PropGeometry.clip(PropGeometry.localBox(prop), PropGeometry.pivot(prop, pose),
                    pose.rotation, start, end);
                if (contact.isPresent()) {
                    double fraction = start.func_72438_d(contact.get()) / length;
                    if (fraction < best) {
                        best = fraction;
                        hit = new Hit(fraction, prop.func_145782_y(), 0, 0, SABLEPROPS_PROP_HIT);
                    }
                }
            }
        }
        return hit;
    }

    @Redirect(method = "fly", at = @At(value = "INVOKE",
        target = "Lnet/mcreator/portalmodmod/block/TubeGelFlight$Surroundings;landed(Lnet/mcreator/portalmodmod/block/TubeGelFlight$Run;Lnet/mcreator/portalmodmod/block/TubeGelFlight$Parcel;Lnet/mcreator/portalmodmod/block/TubeGelFlight$Hit;)V"))
    private static void sableprops$coatOnImpact(Surroundings surroundings, Run run, Parcel parcel, Hit hit) {
        if (hit.face == SABLEPROPS_PANEL_HIT) {
            PanelGel.Hit panel = SABLEPROPS_PANEL.get();
            if (panel != null) {
                Hit surface = new Hit(hit.fraction, hit.x, hit.y, hit.z, SABLEPROPS_PANEL_FACE.get().func_176745_a());
                TubeGelWorld.PANEL_IMPACT.set(panel);
                try {
                    surroundings.landed(run, parcel, surface);
                } finally {
                    TubeGelWorld.PANEL_IMPACT.remove();
                }
            }
            return;
        }
        if (hit.face != SABLEPROPS_PROP_HIT) {
            surroundings.landed(run, parcel, hit);
            return;
        }
        World world = ((TubeGelWorld) surroundings).sableprops$world();
        if (!world.field_72995_K) {
            Entity entity = world.func_73045_a(hit.x);
            if (PhysicsProps.active(entity)) {
                PropAccess access = (PropAccess) entity;
                if (parcel.style.colour.water()) {
                    access.sableprops$washGelFromTube();
                } else {
                    access.sableprops$applyGel(sableprops$gel(parcel), parcel.style.rgb);
                }
            }
        }
    }

    @Unique
    private static GelType sableprops$gel(Parcel parcel) {
        Colour colour = parcel.style.colour;
        return colour == Colour.PROPULSION ? GelType.PROPULSION : colour == Colour.REPULSION ? GelType.REPULSION : GelType.NONE;
    }
}
