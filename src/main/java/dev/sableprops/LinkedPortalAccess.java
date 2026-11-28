package dev.sableprops;

import java.util.Set;
import net.minecraft.util.math.BlockPos;

public interface LinkedPortalAccess {
    Set<BlockPos> sableprops$linkedPanels();
    void sableprops$linkedPanels(Set<BlockPos> owners);
    MountedPortalFrame sableprops$mountedFrame();
    void sableprops$mountedFrame(MountedPortalFrame frame);
}
