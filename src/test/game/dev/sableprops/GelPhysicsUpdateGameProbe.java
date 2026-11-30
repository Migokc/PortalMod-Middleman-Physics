package dev.sableprops;

import java.lang.reflect.Method;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.registries.ForgeRegistries;
import net.portalmod.common.entities.TestElementEntity;
import net.portalmod.core.init.EntityInit;

final class GelPhysicsUpdateGameProbe {
    static void panels(ServerWorld world,BlockPos pos)throws Exception {
        for(String id:new String[]{"portalmod_mod:panel","portalmod_mod:tall_panel","portalmod_mod:absorbable_leaning_panel"}) {
            net.minecraft.block.BlockState state=block(id).func_176223_P();
            if(state.func_206871_b().containsKey(net.mcreator.portalmodmod.block.AnimatedPanelBlock.FACING))
                state=state.func_206870_a(net.mcreator.portalmodmod.block.AnimatedPanelBlock.FACING,Direction.UP);
            if(id.endsWith(":tall_panel")) state=state.func_206870_a(net.mcreator.portalmodmod.block.TallPanelBlock.UPPER,false);
            world.func_180501_a(pos,state,2);
            if(id.endsWith(":tall_panel")) world.func_180501_a(pos.func_177972_a(net.mcreator.portalmodmod.block.TallPanelBlock.upward(state)),state.func_206870_a(net.mcreator.portalmodmod.block.TallPanelBlock.UPPER,true),2);
            net.minecraft.tileentity.TileEntity panel=world.func_175625_s(pos);
            require(panel instanceof PanelGel.Carrier,"Panel fixture has no coating carrier: "+id+" state="+world.func_180495_p(pos)+" tile="+panel);
            PanelGel paint=PanelGel.of(panel);
            CompoundNBT data=new CompoundNBT(),coats=new CompoundNBT();
            for(int i=0;i<8;i++) coats.func_74778_a(Integer.toString(i),"moregels:compression_gel");
            data.func_218657_a("SablePropsPanelGel",coats);paint.read(data);
            if(panel instanceof net.minecraft.tileentity.ITickableTileEntity) ((net.minecraft.tileentity.ITickableTileEntity)panel).func_73660_a();
            LeaningPanels.track(world,pos,paint);
            PanelMotion.Sweep group=PanelMotion.sweeps(world).get(pos);
            require(group!=null&&!group.attachments.isEmpty(),"Native panel did not publish painted geometry: "+id);
            PanelMotion.Sweep part=group.attachments.get(0);
            Vector3d normal=PropGeometry.rotate(part.after.rotation,part.outward);
            LivingEntity pig=(LivingEntity)ForgeRegistries.ENTITIES.getValue(new ResourceLocation("minecraft:pig")).func_200721_a(world);
            double radius=(Math.abs(normal.field_72450_a)+Math.abs(normal.field_72449_c))*pig.func_213311_cf()*.5+Math.abs(normal.field_72448_b)*pig.func_213302_cg()*.5;
            net.minecraft.util.math.AxisAlignedBB box=part.after.localBox;
            double skin=(Math.abs(part.outward.field_72450_a)*box.func_216364_b()+Math.abs(part.outward.field_72448_b)*box.func_216360_c()+Math.abs(part.outward.field_72449_c)*box.func_216362_d())*.5;
            Vector3d center=part.after.center.func_178787_e(normal.func_186678_a(radius+skin+.001));
            pig.func_70107_b(center.field_72450_a,center.field_72448_b-pig.func_213302_cg()*.5,center.field_72449_c);world.func_217376_c(pig);
            try {
                require(MovingCoatings.touching(pig,block("moregels:compression_gel")),"Painted panel lost transformed contact: "+id);
                Class<?> context=Class.forName("net.moregels.api.GelContext"),size=Class.forName("net.moregels.common.SizeGel");
                size.getMethod("onLivingUpdate",context).invoke(null,context.getMethod("of",LivingEntity.class).invoke(null,pig));
                require(Math.abs(((Number)size.getMethod("scale",Entity.class,float.class).invoke(null,pig,10f)).floatValue()-.5)<.01,"Compression did not affect panel rider: "+id);
                for(int i=0;i<8;i++) coats.func_74778_a(Integer.toString(i),"moregels:reaction_gel");paint.read(data);
                if(panel instanceof net.minecraft.tileentity.ITickableTileEntity) ((net.minecraft.tileentity.ITickableTileEntity)panel).func_73660_a();
                LeaningPanels.track(world,pos,paint);MovingGelSignals.update(world);
                require(world.func_175651_c(pos,Direction.UP)==15,"Reaction Gel did not power panel: "+id);
                System.out.println("PANEL_NEW_GELS_PASS "+id+" transformed compression and reaction pressure");
            } finally {pig.func_70106_y();world.func_180501_a(pos,Blocks.field_150350_a.func_176223_P(),2);PanelMotion.remove(world,pos);}
            pos=pos.func_177982_a(8,0,0);
        }
    }
    static void verticalWall(ServerWorld world,BlockPos pos)throws Exception {
        world.func_180501_a(pos,block("sableprops:sculpture").func_176223_P(),2);
        Sculpture.Tile tile=Sculpture.at(world,pos);
        tile.setAnimation(new SculptureTransform(80,80,8,0,0,0,0,45,0,40,40,4),null);tile.changed();
        LivingEntity pig=(LivingEntity)ForgeRegistries.ENTITIES.getValue(new ResourceLocation("minecraft:pig")).func_200721_a(world);
        Vector3d normal=PropGeometry.rotate(tile.frame().rotation,new Vector3d(0,0,1));
        Vector3d tangent=PropGeometry.rotate(tile.frame().rotation,new Vector3d(1,0,0));
        double radius=pig.func_213311_cf()*.5*(Math.abs(normal.field_72450_a)+Math.abs(normal.field_72449_c));
        Vector3d center=tile.frame().hull().center.func_178787_e(normal.func_186678_a(.25+radius+.0001));
        pig.func_70107_b(center.field_72450_a,center.field_72448_b-pig.func_213302_cg()*.5,center.field_72449_c);world.func_217376_c(pig);
        try {
            Vector3d move=tangent.func_186678_a(.1).func_178788_d(normal.func_186678_a(.1));
            pig.func_213317_d(move);pig.func_213315_a(net.minecraft.entity.MoverType.SELF,move);
            require(pig.func_213322_ci().func_72430_b(tangent)>.09,"Walking against a rotated vertical Sculpture erased tangential momentum: "+pig.func_213322_ci());
        } finally {pig.func_70106_y();world.func_180501_a(pos,Blocks.field_150350_a.func_176223_P(),2);}
    }

    static void platforms(ServerWorld world,BlockPos pos)throws Exception {
        for(String kind:new String[]{"PistonPanelEntity","HeavyDutyPlatformEntity","ElevatorPlatformEntity"}) {
            Entity platform=(Entity)Class.forName("org.lex.apertureprops.entity."+kind).getConstructor(net.minecraft.world.World.class).newInstance(world);
            platform.func_70107_b(pos.func_177958_n()+.5,pos.func_177956_o()+2,pos.func_177952_p()+.5);world.func_217376_c(platform);
            net.minecraft.util.math.AxisAlignedBB deck=(net.minecraft.util.math.AxisAlignedBB)platform.getClass()
                .getMethod(kind.equals("ElevatorPlatformEntity")?"getFloorCollisionBox":"getDeckBox").invoke(platform);
            require(deck!=null,"Platform fixture has no native deck: "+kind);
            TestElementEntity cube=EntityInit.STORAGE_CUBE.get().func_200721_a(world);
            // Elevator shells include a roof: start inside the cabin, not above it.
            cube.func_70107_b(deck.func_189972_c().field_72450_a,deck.field_72337_e+(kind.equals("ElevatorPlatformEntity")?.15:2),deck.func_189972_c().field_72449_c);world.func_217376_c(cube);
            try {
                for(int i=0;i<100;i++) GlacierUpdateGameProbe.tick(world);
                NativeSpace.Body body=GlacierUpdateGameProbe.body(world,cube);
                double bottom=PropGeometry.worldBounds(PropGeometry.localBox(cube),body.center(),body.rotation()).field_72338_b;
                require(Math.abs(bottom-deck.field_72337_e)<.06,"Physics hull did not rest on "+kind+": bottom="+bottom+" deck="+deck.field_72337_e);
                for(int i=0;i<20;i++) {
                    platform.func_70107_b(platform.func_226277_ct_(),platform.func_226278_cu_()+.02,platform.func_226281_cx_());
                    Vector3d before=cube.func_213303_ch();
                    String owner=kind.equals("PistonPanelEntity")?"piston.PistonPanelCollider":kind.equals("HeavyDutyPlatformEntity")?"heavyduty.HeavyDutyCollider":"elevator.ElevatorCollider";
                    Class<?> nativeCarry=Class.forName("org.lex.apertureprops."+owner);
                    if(kind.equals("PistonPanelEntity")) nativeCarry.getMethod("pushEntities",platform.getClass()).invoke(null,platform);
                    else nativeCarry.getMethod(kind.equals("HeavyDutyPlatformEntity")?"carryRiders":"carryEntitiesByDelta",platform.getClass(),double.class,double.class,double.class).invoke(null,platform,0d,.02d,0d);
                    require(before.func_72436_e(cube.func_213303_ch())<1e-12,"Native AABB carrying moved a physics prop twice: "+kind);
                    GlacierUpdateGameProbe.tick(world);
                }
                deck=(net.minecraft.util.math.AxisAlignedBB)platform.getClass().getMethod(kind.equals("ElevatorPlatformEntity")?"getFloorCollisionBox":"getDeckBox").invoke(platform);
                bottom=PropGeometry.worldBounds(PropGeometry.localBox(cube),body.center(),body.rotation()).field_72338_b;
                require(Math.abs(bottom-deck.field_72337_e)<.08,"Moving platform did not carry the physics hull: "+kind);
                System.out.println("APERTURE_PLATFORM_PHYSICS_PASS "+kind+" native shell, rising deck, no duplicate AABB carry");
            } finally {cube.func_70106_y();platform.func_70106_y();}
            pos=pos.func_177982_a(12,0,0);
        }
    }
    static void sizeGel(ServerWorld world, BlockPos pos) throws Exception {
        world.func_180501_a(pos,block("sableprops:sculpture").func_176223_P(),2);
        Sculpture.Tile tile=Sculpture.at(world,pos);
        tile.setAnimation(new SculptureTransform(48,8,48,0,0,0,0,20,0,24,4,24),null);
        Block gel=block("moregels:expansion_gel");
        SculptureSquare square=new SculptureSquare(Direction.UP,1,1);
        tile.setCoat(square,gel);tile.changed();
        PanelFrame frame=tile.frame();
        Vector3d p=frame.center.func_178787_e(PropGeometry.rotate(frame.rotation,square.bounds(frame.localBox,0).func_189972_c()));
        LivingEntity pig=(LivingEntity)ForgeRegistries.ENTITIES.getValue(new ResourceLocation("minecraft:pig")).func_200721_a(world);
        pig.func_70107_b(p.field_72450_a,p.field_72448_b+.001,p.field_72449_c);
        world.func_217376_c(pig);
        try {
            Class<?> type=Class.forName("net.moregels.api.GelContext");
            Object context=type.getMethod("of",LivingEntity.class).invoke(null,pig);
            require((Boolean)type.getMethod("standsOn",Block.class).invoke(context,gel),"Native gel context cannot see a painted Sculpture tile");
            Class<?> size=Class.forName("net.moregels.common.SizeGel");
            size.getMethod("onLivingUpdate",type).invoke(null,context);
            float scale=((Number)size.getMethod("scale",Entity.class,float.class).invoke(null,pig,10f)).floatValue();
            require(Math.abs(scale-2)<.01,"Expansion gel did not resize a Sculpture rider: "+scale);
            Block compression=block("moregels:compression_gel");tile.setCoat(square,compression);tile.changed();
            context=type.getMethod("of",LivingEntity.class).invoke(null,pig);
            size.getMethod("onLivingUpdate",type).invoke(null,context);
            scale=((Number)size.getMethod("scale",Entity.class,float.class).invoke(null,pig,10f)).floatValue();
            require(Math.abs(scale-.5)<.01,"Compression gel did not resize a Sculpture rider: "+scale);
            tile.setCoat(square,block("moregels:retention_gel"));tile.changed();
            Class<?> retention=Class.forName("net.moregels.common.RetentionHandler");
            require((Boolean)retention.getMethod("held",LivingEntity.class).invoke(null,pig),"Retention Gel did not recognize transformed contact");
            pig.func_213317_d(new Vector3d(0,.42,0));
            retention.getMethod("onJump",net.minecraftforge.event.entity.living.LivingEvent.LivingJumpEvent.class)
                .invoke(null,new net.minecraftforge.event.entity.living.LivingEvent.LivingJumpEvent(pig));
            require(Math.abs(pig.func_213322_ci().field_72448_b)<1e-8,"Retention Gel allowed a jump from a Sculpture");
            TestElementEntity retained=EntityInit.STORAGE_CUBE.get().func_200721_a(world);
            retained.func_70107_b(p.field_72450_a,p.field_72448_b+.001,p.field_72449_c);world.func_217376_c(retained);
            try {
                net.minecraft.entity.player.ServerPlayerEntity holder=net.minecraftforge.common.util.FakePlayerFactory.get(world,
                    new com.mojang.authlib.GameProfile(java.util.UUID.fromString("00000000-0000-0000-0000-000000000093"),"RetentionTest"));
                holder.func_70107_b(p.field_72450_a,p.field_72448_b,p.field_72449_c+1);
                require(!retained.func_184220_m(holder),"Retention Gel allowed a cube to be picked up from a Sculpture");
                retained.func_70107_b(p.field_72450_a,p.field_72448_b+4,p.field_72449_c);
                holder.func_70107_b(p.field_72450_a,p.field_72448_b+4,p.field_72449_c+1);
                require(retained.func_184220_m(holder),"Pickup control failed away from Retention Gel");
                // Detach the synthetic mount directly: no entity tick has yet
                // initialized PortalMod's release-velocity history.
                retained.func_233575_bb_();
            } finally {retained.func_70106_y();}
            tile.setCoat(square,block("moregels:reaction_gel"));tile.changed();MovingGelSignals.update(world);
            require(world.func_175651_c(pos,Direction.UP)==15,"Reaction Gel did not emit pressure power");
            Method wireConnect=net.minecraft.block.RedstoneWireBlock.class.getDeclaredMethod("canConnectTo",net.minecraft.block.BlockState.class,net.minecraft.world.IBlockReader.class,BlockPos.class,Direction.class);
            wireConnect.setAccessible(true);
            require((Boolean)wireConnect.invoke(null,world.func_180495_p(pos),world,pos,Direction.WEST),"Native redstone wire did not connect to a Reaction Gel source");
            net.minecraft.block.BlockState signal=MovingGelSignals.antlineState(world,pos,world.func_180495_p(pos));
            require(signal.func_177230_c() instanceof net.portalmod.common.sorted.antline.AntlineActivator
                &&((net.portalmod.common.sorted.antline.AntlineActivator)signal.func_177230_c()).isAntlineActive(signal),"Reaction Gel did not expose a native antline source");
            BlockPos wire=pos.func_177976_e();
            world.func_180501_a(wire,block("portalmod:antline").func_176223_P(),2);
            Object connection=net.portalmod.common.sorted.antline.AntlineBlock.getConnectionType(world,wire,Direction.DOWN,Direction.EAST,4);
            require(connection.toString().equals("ELEMENT"),"Native antline graph did not connect to transformed Reaction Gel: "+connection);
            world.func_180501_a(wire,Blocks.field_150350_a.func_176223_P(),2);
            tile.setCoat(square,null);tile.changed();MovingGelSignals.update(world);
            require(world.func_175651_c(pos,Direction.UP)==0,"Washed Reaction Gel retained its pressure signal");
            tile.setCoat(square,block("moregels:reactive_gel"));tile.changed();
            require(tile.configureReactive(square,compression,false)&&tile.configureReactive(square,gel,true),"Reactive Gel choices were not configurable");
            MovingGelSignals.update(world);require(tile.gel(square)==compression,"Unpowered Reactive Gel did not use its off choice");
            world.func_180501_a(pos.func_177977_b(),block("minecraft:redstone_block").func_176223_P(),3);
            MovingGelSignals.update(world);require(tile.gel(square)==gel,"Powered Reactive Gel did not use its on choice");
            CompoundNBT saved=tile.func_189517_E_();Sculpture.Tile copy=new Sculpture.Tile();
            copy.func_230337_a_(world.func_180495_p(pos),saved);
            require(copy.gel(square)==gel,"Reactive Gel config did not survive Sculpture NBT copying");
            world.func_180501_a(pos.func_177977_b(),Blocks.field_150350_a.func_176223_P(),3);
            MovingGelSignals.update(world);require(tile.gel(square)==compression,"Reactive Gel did not return to its off choice");
            System.out.println("NEW_GEL_SURFACES_PASS expansion, compression, retention jump, reaction power/antline/wash, reactive choices and NBT");
        } finally {pig.func_70106_y();world.func_180501_a(pos,Blocks.field_150350_a.func_176223_P(),2);}
    }

    static void zone(ServerWorld world, BlockPos pos) throws Exception {
        world.func_180501_a(pos,block("glacier:clipbrush_zone").func_176223_P(),2);
        Object tile=world.func_175625_s(pos);
        require(tile!=null,"Clipbrush fixture did not create its controller");
        Class<?> type=tile.getClass();
        type.getMethod("setQuarterField",int.class,int.class,int.class,int.class,int.class,int.class)
            .invoke(tile,8,-40,0,9,40,12);
        CompoundNBT config=(CompoundNBT)Class.forName("net.glacier.common.sorted.clipbrush.ClipbrushZoneConfiguration")
            .getMethod("defaultBrushProfile").invoke(null);
        config.func_74757_a("BlockCubes",true);
        type.getMethod("setBoundaryProfile",int.class,CompoundNBT.class).invoke(tile,0,config);
        type.getMethod("setBoundarySolidVolume",int.class,boolean.class).invoke(tile,0,true);
        TestElementEntity cube=EntityInit.STORAGE_CUBE.get().func_200721_a(world);
        cube.func_70107_b(pos.func_177958_n()+.8,pos.func_177956_o()+2,pos.func_177952_p()+1.5);world.func_217376_c(cube);
        try {
            GlacierUpdateGameProbe.tick(world);
            NativeSpace.Body body=GlacierUpdateGameProbe.body(world,cube);
            for(int i=0;i<7;i++) {body.velocity(new Vector3d(20,0,0));GlacierUpdateGameProbe.tick(world);}
            require(body.center().field_72450_a<pos.func_177958_n()+1.8,"Physics cube crossed a cube-blocking Clipbrush Zone");
        } finally {cube.func_70106_y();world.func_180501_a(pos,Blocks.field_150350_a.func_176223_P(),2);}
    }

    static void buoyancy(ServerWorld world,BlockPos pos)throws Exception {
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)for(int y=0;y<4;y++)
            world.func_180501_a(pos.func_177982_a(x,y,z),Blocks.field_150355_j.func_176223_P(),2);
        TestElementEntity cube=EntityInit.STORAGE_CUBE.get().func_200721_a(world);
        cube.func_70107_b(pos.func_177958_n()+.5,pos.func_177956_o()+4.06,pos.func_177952_p()+.5);world.func_217376_c(cube);
        try {
            Class<?> options=Class.forName("net.glacier.util.IcePickConfig");
            int flags=((Number)options.getMethod("flags",Entity.class).invoke(null,cube)).intValue();
            options.getMethod("setFlags",Entity.class,int.class).invoke(null,cube,flags|65536);
            GlacierUpdateGameProbe.tick(world);
            NativeSpace.Body body=GlacierUpdateGameProbe.body(world,cube);
            body.moveTo(new Vector3d(pos.func_177958_n()+.5,pos.func_177956_o()+4.46,pos.func_177952_p()+.5));
            body.snapRotation(Vector3f.field_229183_f_.func_229187_a_(45));body.velocity(Vector3d.field_186680_a);
            GlacierUpdateGameProbe.tick(world);
            require(body.velocity().field_72448_b> -1.2,"Rotated hull touching water received no buoyancy: "+body.velocity());
        } finally {cube.func_70106_y();for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)for(int y=0;y<4;y++)world.func_180501_a(pos.func_177982_a(x,y,z),Blocks.field_150350_a.func_176223_P(),2);}
    }
    private static Block block(String id) {Block b=ForgeRegistries.BLOCKS.getValue(new ResourceLocation(id));require(b!=null,"Missing fixture "+id);return b;}
    private static void require(boolean yes,String why){if(!yes)throw new AssertionError(why);}
}
