package dev.sableprops;

import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;

public interface PropAccess {
    boolean sableprops$active();

    Quaternion sableprops$rotation();

    Quaternion sableprops$renderRotation(float partialTick);

    PropPose sableprops$renderPose(float partialTick);

    void sableprops$publish(PropPose pose);

    GelCoating sableprops$coating();

    void sableprops$setCoating(GelCoating coating);

    void sableprops$applyGel(GelType gel, int rgb);

    void sableprops$washGel();

    void sableprops$washGelFromTube();

    Vector3d sableprops$releaseVelocity();

    void sableprops$clearReleaseVelocity();
}
