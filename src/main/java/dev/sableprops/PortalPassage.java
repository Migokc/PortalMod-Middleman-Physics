package dev.sableprops;

import net.minecraft.util.math.vector.Vector3d;

/** Aperture alignment is a 2D test: depth is checked separately by the collision tunnel. */
final class PortalPassage {
    private PortalPassage() {}

    static boolean aligned(Vector3d point, Vector3d center, Vector3d right, Vector3d up) {
        Vector3d offset = point.func_178788_d(center);
        return Math.abs(offset.func_72430_b(right)) < .5 && Math.abs(offset.func_72430_b(up)) < 1;
    }
}
