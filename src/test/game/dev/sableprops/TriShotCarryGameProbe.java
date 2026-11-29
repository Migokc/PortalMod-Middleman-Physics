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
                held(world,entry);
            }
            System.out.println("TRISHOT_CARRY_PASS directed native routes, held target/range inverse, mixed wall/floor orientations");
        } finally {
            for(PortalEntity portal:portals) {PortalManager.getInstance().remove(portal.getGunUUID(),portal);portal.func_70106_y();}
            api.getMethod("unregisterRoot",UUID.class).invoke(null,root);
        }
    }
    static void held(ServerWorld world,PortalEntity entry)throws Exception {
        Vector3d normal=PropPortals.normal(entry),center=entry.func_174813_aQ().func_189972_c();
        net.minecraftforge.common.util.FakePlayer holder=net.minecraftforge.common.util.FakePlayerFactory.get(world,
            new com.mojang.authlib.GameProfile(UUID.fromString("00000000-0000-0000-0000-000000000098"),"TriShotCarry"));
        holder.field_71075_bZ.field_75101_c=true;
        Vector3d eye=center.func_178787_e(normal.func_186678_a(1.2));
        holder.func_70107_b(eye.field_72450_a,eye.field_72448_b-holder.func_70047_e(),eye.field_72449_c);
        holder.field_70177_z=(float)Math.toDegrees(Math.atan2(normal.field_72450_a,-normal.field_72449_c));
        holder.field_70125_A=(float)Math.toDegrees(Math.asin(normal.field_72448_b));
        net.portalmod.common.entities.TestElementEntity cube=EntityInit.STORAGE_CUBE.get().func_200721_a(world);
        double half=cube.func_213302_cg()*.5;
        Vector3d start=center.func_178787_e(normal.func_186678_a(.65)).func_72441_c(0,-half,0);
        cube.func_70107_b(start.field_72450_a,start.field_72448_b,start.field_72449_c);world.func_217376_c(cube);
        require(cube.func_184205_a(holder,true),"Could not hold tri-shot test cube");
        Vector3d target=entry.teleportPoint(new Vec3(center.func_178788_d(normal.func_186678_a(.55)))).to3d();
        try {
            GlacierUpdateGameProbe.tick(world);
            for(int tick=0;tick<45;tick++) {
                PropSimulation.observeCarryAim(cube,target.func_72441_c(0,-half,0),entry.func_145782_y());
                GlacierUpdateGameProbe.tick(world);
                require(cube.func_184187_bx()==holder,"Tri-shot crossing dropped its held prop");
            }
            double error=GlacierUpdateGameProbe.body(world,cube).center().func_72438_d(target);
            require(error<.25,"Held cube did not cross native tri-shot portal: error="+error);
            Vector3d back=center.func_178787_e(normal.func_186678_a(.65));
            for(int tick=0;tick<90;tick++) {
                PropSimulation.observeCarryAim(cube,back.func_72441_c(0,-half,0));
                GlacierUpdateGameProbe.tick(world);
                require(cube.func_184187_bx()==holder,"Tri-shot recovery dropped its held prop");
            }
            require(GlacierUpdateGameProbe.body(world,cube).center().func_72438_d(back)<.3,
                "Held tri-shot prop could not return through the directed portal cycle");
        } finally {cube.func_184210_p();cube.func_70106_y();}
    }
    static PortalEntity portal(ServerWorld world,UUID channel,PortalEnd end,BlockPos pos,Direction facing,Direction up)throws Exception {
        PortalEntity portal=EntityInit.PORTAL.get().func_200721_a(world);
        portal.setGunUUID(channel);portal.setEnd(end);portal.setUpVector(up);portal.setDirection(facing);
        portal.func_70107_b(pos.func_177958_n()+.5,pos.func_177956_o()+1,pos.func_177952_p()+.5);
        java.lang.reflect.Method box=PortalEntity.class.getDeclaredMethod("recalculateBoundingBox");box.setAccessible(true);box.invoke(portal);
        world.func_217376_c(portal);PortalManager.getInstance().put(channel,end,portal);return portal;
    }
    private static void require(boolean ok,String why){if(!ok)throw new AssertionError(why);}
}
