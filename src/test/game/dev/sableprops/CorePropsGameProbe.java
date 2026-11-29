package dev.sableprops;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import net.portalmod.common.entities.TestElementEntity;
import net.portalmod.common.sorted.portal.PortalEntity;
import net.portalmod.common.sorted.portal.PortalEnd;
import net.portalmod.common.sorted.portal.PortalManager;
import net.portalmod.core.init.EntityInit;

final class CorePropsGameProbe {
    static void check(ServerWorld world,BlockPos floor)throws Exception {
        Set<String> allowed=new HashSet<>(Arrays.asList("minecraft","forge","portalmod","sableprops","sculpturegametest"));
        for(net.minecraftforge.forgespi.language.IModInfo mod:ModList.get().getMods())
            require(allowed.contains(mod.getModId()),"Optional mod leaked into strict core test: "+mod.getModId());
        for(int x=-3;x<=3;x++) for(int z=-3;z<=3;z++) world.func_180501_a(floor.func_177982_a(x,0,z),Blocks.field_150348_b.func_176223_P(),2);
        TestElementEntity cube=EntityInit.STORAGE_CUBE.get().func_200721_a(world);
        cube.func_70107_b(floor.func_177958_n()+.5,floor.func_177956_o()+5,floor.func_177952_p()+.5);world.func_217376_c(cube);
        TestElementEntity turret=(TestElementEntity)ForgeRegistries.ENTITIES.getValue(new ResourceLocation("portalmod:turret")).func_200721_a(world);
        turret.func_70107_b(floor.func_177958_n()+2,floor.func_177956_o()+3,floor.func_177952_p()+.5);world.func_217376_c(turret);
        try {
            for(int tick=0;tick<90;tick++) GlacierUpdateGameProbe.tick(world);
            NativeSpace.Body body=GlacierUpdateGameProbe.body(world,cube);
            double bottom=PropGeometry.worldBounds(PropGeometry.localBox(cube),body.center(),body.rotation()).field_72338_b;
            require(bottom>floor.func_177956_o()+.99&&bottom<floor.func_177956_o()+1.08,"Core prop did not collide/rest on the floor: "+bottom);
            require(((PropAccess)cube).sableprops$active()&&((PropAccess)turret).sableprops$active(),"Core cube/turret physics did not activate");
            ((PropAccess)cube).sableprops$applyGel(GelType.REPULSION,GelType.REPULSION.rgb());
            double peak=cube.func_226278_cu_();
            for(int tick=0;tick<150;tick++) {GlacierUpdateGameProbe.tick(world);peak=Math.max(peak,cube.func_226278_cu_());}
            require(peak-floor.func_177956_o()-1>4.6,"Core repulsion coating did not produce a five-block bounce");
            ((PropAccess)cube).sableprops$washGelFromTube();
            require(((PropAccess)cube).sableprops$coating().gel==GelType.NONE,"Core coating wash needs an optional mod");
        } finally {cube.func_70106_y();turret.func_70106_y();}
        UUID channel=UUID.randomUUID();
        PortalEntity entry=TriShotCarryGameProbe.portal(world,channel,PortalEnd.PRIMARY,floor.func_177982_a(12,15,0),Direction.SOUTH,Direction.UP);
        PortalEntity exit=TriShotCarryGameProbe.portal(world,channel,PortalEnd.SECONDARY,floor.func_177982_a(35,15,0),Direction.UP,Direction.NORTH);
        try {
            TriShotCarryGameProbe.held(world,entry);
            TestElementEntity free=EntityInit.STORAGE_CUBE.get().func_200721_a(world);
            Vector3d start=entry.func_174813_aQ().func_189972_c().func_178787_e(PropPortals.normal(entry).func_186678_a(.7));
            free.func_70107_b(start.field_72450_a,start.field_72448_b-free.func_213302_cg()*.5,start.field_72449_c);free.func_189654_d(true);world.func_217376_c(free);
            try {
                GlacierUpdateGameProbe.tick(world);
                GlacierUpdateGameProbe.body(world,free).velocity(PropPortals.normal(entry).func_186678_a(-8));
                for(int tick=0;tick<12;tick++) GlacierUpdateGameProbe.tick(world);
                require(GlacierUpdateGameProbe.body(world,free).center().func_72438_d(exit.func_174813_aQ().func_189972_c())<8,"Free core prop did not traverse a portal");
            } finally {free.func_70106_y();}
        } finally {for(PortalEntity portal:new PortalEntity[]{entry,exit}){PortalManager.getInstance().remove(channel,portal);portal.func_70106_y();}}
        System.out.println("CORE_PROPS_PASS strict mod list (no GeckoLib/add-ons), cube/turret bodies, floor collision, gel bounce/wash, held/free wall-floor portal traversal and return");
    }
    private static void require(boolean ok,String why){if(!ok)throw new AssertionError(why);}
}
