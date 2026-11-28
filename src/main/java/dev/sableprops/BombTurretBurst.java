package dev.sableprops;

import net.mcreator.portalmodmod.entity.TubeBombEntity;
import net.mcreator.portalmodmod.turret.BombTurretEntity;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.server.ServerWorld;
import net.portalmod.common.sorted.turret.TurretEntity;

final class BombTurretBurst {
    private BombTurretBurst() {}

    static boolean fire(ServerWorld world, TurretEntity turret, Vector3d muzzle, Vector3d direction, int elapsed) {
        if (!(turret instanceof BombTurretEntity)) {
            return false;
        }
        if (elapsed % 6 == 0 && turret.viewDistance > 0) {
            boolean armed = turret.canShoot();
            if (armed) {
                if (!turret.getInfiniteAmmo()) {
                    turret.setAmmo(turret.getAmmo() - 1);
                }
                double speed = Math.min(0.55, Math.sqrt(TubeBombEntity.GRAVITY * turret.viewDistance * 0.5));
                world.func_217376_c(new TubeBombEntity(world, turret, muzzle, direction.func_186678_a(speed), 4));
            }
            world.func_184148_a(null, muzzle.field_72450_a, muzzle.field_72448_b, muzzle.field_72449_c,
                armed ? SoundEvents.field_187578_au : SoundEvents.field_187576_at, SoundCategory.HOSTILE, 1,
                armed ? 0.8F + turret.func_70681_au().nextFloat() * 0.2F : 1.2F);
        }
        return true;
    }
}
