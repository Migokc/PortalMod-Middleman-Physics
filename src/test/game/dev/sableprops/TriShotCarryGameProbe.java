package dev.sableprops;

import java.util.Collections;
import java.util.UUID;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.server.ServerWorld;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.common.sorted.portal.PortalEnd;
import net.portalmod.common.sorted.portal.PortalManager;
import net.portalmod.core.init.EntityInit;
import net.portalmod.core.math.Vec3;

final class TriShotCarryGameProbe {
    static void check(ServerWorld world,BlockPos pos)throws Exception {
        if(!AddonSupport.loaded("glacier")) return;
        Class<?> api=Class.forName("net.glacier.portal.TriShotPortalRuntime");
        UUID root=UUID.randomUUID(),third=(UUID)api.getMethod("companionUuid",UUID.class).invoke(null,root);
        api.getMethod("registerRoot",UUID.class).invoke(null,root);
        PortalEntity[] portals={portal(world,root,PortalEnd.PRIMARY,pos,Direction.SOUTH,Direction.UP),
            portal(world,root,PortalEnd.SECONDARY,pos.func_177982_a(25,0,0),Direction.WEST,Direction.UP),
            portal(world,third,PortalEnd.PRIMARY,pos.func_177982_a(0,8,25),Direction.UP,Direction.NORTH)};
        try {
            for(int i=0;i<3;i++) {
                PortalEntity entry=portals[i];
                require(entry.getOtherPortal().orElse(null)==portals[(i+1)%3],"Native tri-shot fixture did not form a directed cycle");
                Vector3d local=entry.func_174813_aQ().func_189972_c().func_178787_e(PropPortals.normal(entry).func_186678_a(.7));
                Vector3d remote=entry.teleportPoint(new Vec3(local)).to3d();
                require(CarryRouting.distance(local,remote,Collections.singletonList(entry))<1e-6,
                    "Held tri-shot aim/range used the exit's next portal instead of the inverse entry transform: slot "+(i+1));
            }
            System.out.println("TRISHOT_CARRY_PASS directed native routes, held target/range inverse, mixed wall/floor orientations");
        } finally {
            for(PortalEntity portal:portals) {PortalManager.getInstance().remove(portal.getGunUUID(),portal);portal.func_70106_y();}
            api.getMethod("unregisterRoot",UUID.class).invoke(null,root);
        }
    }
    private static PortalEntity portal(ServerWorld world,UUID channel,PortalEnd end,BlockPos pos,Direction facing,Direction up)throws Exception {
        PortalEntity portal=EntityInit.PORTAL.get().func_200721_a(world);
        portal.setGunUUID(channel);portal.setEnd(end);portal.setUpVector(up);portal.setDirection(facing);
        portal.func_70107_b(pos.func_177958_n()+.5,pos.func_177956_o()+1,pos.func_177952_p()+.5);
        java.lang.reflect.Method box=PortalEntity.class.getDeclaredMethod("recalculateBoundingBox");box.setAccessible(true);box.invoke(portal);
        world.func_217376_c(portal);PortalManager.getInstance().put(channel,end,portal);return portal;
    }
    private static void require(boolean ok,String why){if(!ok)throw new AssertionError(why);}
}
