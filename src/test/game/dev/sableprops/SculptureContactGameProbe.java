package dev.sableprops;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.block.Blocks;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.item.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.registries.ForgeRegistries;
import net.portalmod.common.entities.TestElementEntity;
import net.portalmod.core.init.EntityInit;

final class SculptureContactGameProbe {
    private interface Check { void run() throws Exception; }
    private static final List<String> failures=new ArrayList<>();
    private static void check(String name,Check check) {
        try {check.run();System.out.println("CONTACT_PASS "+name);}
        catch(Throwable failure) {failures.add(name+": "+failure);failure.printStackTrace();}
    }
    static void check(ServerWorld world,BlockPos pos)throws Exception {
        check("static-edit-settles",()-> {
            Sculpture.Tile tile=tile(world,pos,new SculptureTransform(80,8,80,0,0,0,0,0,0,40,4,40));
            PanelMotion.Sweep sweep=PanelMotion.sweeps(world).get(pos);
            require(sweep.before==sweep.after,"Static edit retains a replayable movement sweep");
        });
        check("prop-rests-after-edit",()-> {
            BlockPos at=pos.func_177982_a(12,0,0);
            Sculpture.Tile tile=tile(world,at,new SculptureTransform(80,8,80,0,0,0,0,0,0,40,4,40));
            Vector3d center=tile.frame().hull().center;double top=tile.frame().bounds().field_72337_e;
            TestElementEntity cube=EntityInit.STORAGE_CUBE.get().func_200721_a(world);
            cube.field_70177_z=0;cube.func_70107_b(center.field_72450_a,top+1,center.field_72449_c);world.func_217376_c(cube);
            try {
                for(int i=0;i<100;i++) {tile.func_73660_a();GlacierUpdateGameProbe.tick(world);}
                NativeSpace.Body body=GlacierUpdateGameProbe.body(world,cube);
                double bottom=PropGeometry.worldBounds(PropGeometry.localBox(cube),body.center(),body.rotation()).field_72338_b;
                require(body.velocity().func_72433_c()<.2&&Math.abs(bottom-top)<.025,"Prop launched or sank after a static edit: bottom="+bottom+" top="+top+" velocity="+body.velocity());
            } finally {cube.func_70106_y();}
        });
        check("dropped-item-friction",()-> {
            Sculpture.Tile tile=tile(world,pos.func_177982_a(24,0,0),new SculptureTransform(160,8,160,0,0,0,0,0,0,80,4,80));
            Vector3d center=tile.frame().hull().center;double top=tile.frame().bounds().field_72337_e;
            ItemEntity item=new ItemEntity(world,center.field_72450_a,top+.01,center.field_72449_c,new ItemStack(Blocks.field_150348_b));
            item.func_213317_d(new Vector3d(.1,0,0));world.func_217376_c(item);
            try {
                for(int i=0;i<50;i++) item.func_70071_h_();
                require(item.func_233570_aj_()&&item.func_226277_ct_()-center.field_72450_a<.7,"Item lacks solid-floor friction: grounded="+item.func_233570_aj_()+" displacement="+(item.func_226277_ct_()-center.field_72450_a));
            } finally {item.func_70106_y();}
        });
        for(int sign:new int[]{-1,1}) check("quarter-turn-wall-"+sign,()-> {
            Sculpture.Tile tile=tile(world,pos.func_177982_a(40+sign*8,0,0),new SculptureTransform(96,1,80,0,0,0,90,0,0,48,.5,40));
            Vector3d center=tile.frame().hull().center;
            double edge=sign>0?tile.frame().bounds().field_72334_f:tile.frame().bounds().field_72339_c;
            FakePlayer player=FakePlayerFactory.get(world,new GameProfile(UUID.randomUUID(),"SculptureWall"));
            for(double vertical:new double[]{-.02,.42,-.42}) {
                player.func_70107_b(center.field_72450_a,center.field_72448_b-.9,edge+sign*(player.func_213311_cf()*.5+.00002));
                for(int i=0;i<8;i++) {
                    Vector3d motion=new Vector3d(.05,vertical,-sign*.02);
                    player.func_213317_d(motion);double x=player.func_226277_ct_(),y=player.func_226278_cu_();
                    player.func_213315_a(MoverType.SELF,motion);
                    require(Math.abs(player.func_226277_ct_()-x-.05)<1e-7&&Math.abs(player.func_226278_cu_()-y-vertical)<1e-7&&!player.field_70124_G
                        &&Math.abs(player.func_213322_ci().field_72448_b-vertical)<1e-12,
                        "Quarter-turn wall changed tangent/jump/falling motion: velocity="+player.func_213322_ci()+" expectedY="+vertical+" vertical="+player.field_70124_G);
                }
            }
        });
        check("occupied-super-button",()->ButtonPhysicsGameProbe.check(world,pos.func_177982_a(68,0,0)));
        if(!failures.isEmpty())throw new AssertionError(failures.toString());
        System.out.println("SCULPTURE_CONTACTS_PASS");
    }
    private static Sculpture.Tile tile(ServerWorld world,BlockPos pos,SculptureTransform pose) {
        world.func_180501_a(pos,ForgeRegistries.BLOCKS.getValue(new ResourceLocation("sableprops:sculpture")).func_176223_P(),2);
        Sculpture.Tile tile=Sculpture.at(world,pos);tile.frame();tile.setAnimation(pose,null);tile.func_73660_a();return tile;
    }
    private static void require(boolean yes,String message) {if(!yes)throw new AssertionError(message);}
}
