package dev.sableprops;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.block.Blocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.model.IBakedModel;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUseContext;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.util.math.vector.*;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.registries.ForgeRegistries;

final class SculptureAssetsGameProbe {
    private static CompletableFuture<Integer> created;
    private static boolean finished;
    private static int wait;
    static boolean tick(Minecraft game)throws Exception {
        if(finished) return true;
        if(created==null) {
            created=new CompletableFuture<>();BlockPos origin=game.field_71439_g.func_233580_cy_().func_177982_a(8,14,0);
            game.func_71401_C().execute(()->{try {created.complete(server(game.func_71401_C().func_241755_D_(),origin));}catch(Throwable error){created.completeExceptionally(error);}});
            return false;
        }
        if(!created.isDone()) return false;
        Entity replica=game.field_71441_e.func_73045_a(created.get());
        if((replica==null||((PropAccess)replica).sableprops$coating().gel!=GelType.PROPULSION)&&++wait<120) return false;
        require(replica instanceof SculptureCube,"New cube did not spawn over the native client/server connection");
        require(((PropAccess)replica).sableprops$coating().gel==GelType.PROPULSION,"New cube coating did not synchronize to its client replica");
        ItemStack item=new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("sableprops:sculpture")));
        IBakedModel model=game.func_175599_af().func_184393_a(item,game.field_71441_e,null);
        require(model.func_177556_c(),"Sculpture item stayed a flat generated model");
        require(model.func_200117_a(null,null,new Random(0)).size()>=20,"3D item lost the supplied axis faces");
        List<Vector3d> upright=render(game,new Quaternion(0,0,0,1),1,false);
        List<Vector3d> rotated=render(game,new Quaternion(35,45,20,true),1,true);
        for(int i=24;i<upright.size();i++) require(upright.get(i).func_72438_d(rotated.get(i))<1e-4,"Marker position followed body rotation: vertex="+i);
        checkItemLighting(game,item,model);
        if(net.minecraftforge.fml.ModList.get().isLoaded("pehkui")) render(game,new Quaternion(35,45,20,true),2,true);
        snapshot(game);
        finished=true;
        System.out.println("SCULPTURE_ASSETS_CLIENT_PASS real network spawn, supplied 3D item, physical body vertices, world-axis crossed markers, body-only coating");
        return true;
    }
    private static int server(ServerWorld world,BlockPos floor)throws Exception {
        ItemStack stack=new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("sableprops:sculpture")),4);
        FakePlayer player=FakePlayerFactory.get(world,new GameProfile(UUID.fromString("00000000-0000-0000-0000-000000000094"),"SculptureCubeTest"));
        player.func_70107_b(floor.func_177958_n()+2,floor.func_177956_o()+2,floor.func_177952_p()+2);player.field_70177_z=0;
        player.func_184611_a(Hand.MAIN_HAND,stack);player.field_71075_bZ.field_75101_c=true;player.field_71075_bZ.field_75098_d=false;
        SculptureToolsGameProbe.check(world,floor.func_177982_a(0,8,0),player);
        player.func_70107_b(floor.func_177958_n()+2,floor.func_177956_o()+2,floor.func_177952_p()+2);
        player.func_184611_a(Hand.MAIN_HAND,stack);player.field_71075_bZ.field_75098_d=false;
        for(int x=-2;x<=2;x++) for(int z=-2;z<=2;z++) world.func_180501_a(floor.func_177982_a(x,0,z),Blocks.field_150348_b.func_176223_P(),2);
        Vector3d point=new Vector3d(floor.func_177958_n()+.5,floor.func_177956_o()+1,floor.func_177952_p()+.5);
        BlockRayTraceResult hit=new BlockRayTraceResult(point,Direction.UP,floor,false);
        player.func_226284_e_(false);
        require(stack.func_196084_a(new ItemUseContext(player,Hand.MAIN_HAND,hit)).func_226246_a_(),"Normal Sculpture placement failed");
        require(Sculpture.at(world,floor.func_177984_a())!=null,"Normal placement spawned a cube instead of a Sculpture");
        world.func_180501_a(floor.func_177984_a(),Blocks.field_150350_a.func_176223_P(),2);
        int before=stack.func_190916_E();player.func_226284_e_(true);
        require(stack.func_196084_a(new ItemUseContext(player,Hand.MAIN_HAND,hit)).func_226246_a_(),"Crouch cube placement failed");
        require(stack.func_190916_E()==before-1,"Survival crouch placement consumed the wrong item count");
        List<SculptureCube> found=world.func_175647_a(SculptureCube.class,new AxisAlignedBB(floor).func_186662_g(3),e->true);
        require(found.size()==1&&Sculpture.at(world,floor.func_177984_a())==null,"Crouch placement occupied a block cell");
        SculptureCube cube=found.get(0);require(cube.getPickedResult(hit).func_77973_b()==stack.func_77973_b(),"Cube pick block did not return the Sculpture item");
        for(int i=0;i<70;i++) GlacierUpdateGameProbe.tick(world);
        NativeSpace.Body body=GlacierUpdateGameProbe.body(world,cube);
        require(body!=null&&((PropAccess)(Object)cube).sableprops$active(),"New cube did not join native physics");
        double bottom=PropGeometry.worldBounds(PropGeometry.localBox(cube),body.center(),body.rotation()).field_72338_b;
        require(bottom>floor.func_177956_o()+.99&&bottom<floor.func_177956_o()+1.08,"New cube did not rest on its actual hull");
        ((PropAccess)(Object)cube).sableprops$applyGel(GelType.REPULSION,GelType.REPULSION.rgb());double peak=bottom;
        for(int i=0;i<130;i++) {GlacierUpdateGameProbe.tick(world);peak=Math.max(peak,cube.func_226278_cu_());}
        require(peak-floor.func_177956_o()-1>4.6,"Sculpture cube lost normal repulsion coating behavior");((PropAccess)(Object)cube).sableprops$washGel();
        // Creative crouch placement onto a transformed Sculpture uses its real normal.
        BlockPos plate=floor.func_177982_a(5,0,0);world.func_180501_a(plate,Sculpture.placeholder(),2);
        Sculpture.Tile tile=Sculpture.at(world,plate);tile.setAnimation(new SculptureTransform(48,8,48,0,0,0,30,20,0,24,4,24),null);
        PanelFrame frame=tile.frame();Vector3d normal=PropGeometry.rotate(frame.rotation,new Vector3d(0,1,0));
        Vector3d surface=frame.center.func_178787_e(PropGeometry.rotate(frame.rotation,frame.localBox.func_189972_c().func_72441_c(0,.25,0)));
        Sculpture.Hit angled=Sculpture.trace(world,surface.func_178787_e(normal.func_186678_a(2)),surface.func_178788_d(normal),1);
        require(angled!=null,"Missing angled Sculpture fixture");player.field_71075_bZ.field_75098_d=true;before=stack.func_190916_E();
        Sculpture.use(player,Hand.MAIN_HAND,angled,SculptureNetwork.Edit.USE,null);
        found=world.func_175647_a(SculptureCube.class,new AxisAlignedBB(plate).func_186662_g(5),e->e!=cube);
        ActionResultType direct=found.isEmpty()?SculptureCube.place(world,player,Hand.MAIN_HAND,stack,angled.func_216347_e(),angled.worldNormal(),plate):null;
        require(found.size()==1&&stack.func_190916_E()==before,"Creative angled placement failed or consumed the item: cubes="+found.size()+" before="+before+" after="+stack.func_190916_E()+" direct="+direct+" canEdit="+Sculpture.canEdit(player,plate,new BlockPos(angled.func_216347_e()),stack));
        SculptureCube angledCube=found.get(0);Vector3d center=angledCube.func_213303_ch().func_72441_c(0,.375,0);
        require(center.func_178788_d(angled.func_216347_e()).func_72430_b(angled.worldNormal())>.38,"Cube was placed inside the angled Sculpture");
        angledCube.func_70106_y();world.func_180501_a(plate,Blocks.field_150350_a.func_176223_P(),2);
        System.out.println("SCULPTURE_CUBE_PLACEMENT_PASS normal block, survival cube/count, creative angled hit, physical floor, five-block gel bounce, pick item");
        ((PropAccess)(Object)cube).sableprops$applyGel(GelType.PROPULSION,GelType.PROPULSION.rgb());
        return cube.func_145782_y();
    }
    private static List<Vector3d> render(Minecraft game,Quaternion rotation,float scale,boolean coated)throws Exception {
        SculptureCube cube=SculptureCube.type.func_200721_a(game.field_71441_e);cube.func_70107_b(0,100,0);
        if(scale!=1) {
            Class<?> scaleType=Class.forName("virtuoel.pehkui.api.ScaleType");Object base=Class.forName("virtuoel.pehkui.api.ScaleTypes").getField("BASE").get(null);
            Object data=scaleType.getMethod("getScaleData",Entity.class).invoke(base,cube);
            data.getClass().getMethod("setScaleTickDelay",int.class).invoke(data,0);data.getClass().getMethod("setScale",float.class).invoke(data,scale);
        }
        if(coated) ((PropAccess)(Object)cube).sableprops$setCoating(new GelCoating(GelType.REPULSION,GelType.REPULSION.rgb(),17));
        cube.field_70142_S=cube.field_70169_q=0;cube.field_70137_T=cube.field_70167_r=100;cube.field_70136_U=cube.field_70166_s=0;
        ((PropAccess)(Object)cube).sableprops$publish(new PropPose(new Vector3d(0,100,0),rotation,Vector3d.field_186680_a,1,false));
        List<Vector3d> points=new ArrayList<>();final Vector3d[] pending={null};final IVertexBuilder[] vertex={null};
        vertex[0]=(IVertexBuilder)Proxy.newProxyInstance(SculptureAssetsGameProbe.class.getClassLoader(),new Class[]{IVertexBuilder.class},(o,m,args)->{
            if(m.getName().equals("func_227888_a_")) {
                Vector4f p=new Vector4f((Float)args[1],(Float)args[2],(Float)args[3],1);p.func_229372_a_((Matrix4f)args[0]);pending[0]=new Vector3d(p.func_195910_a(),p.func_195913_b(),p.func_195914_c());
            }
            if(m.getName().equals("func_181675_d")) points.add(pending[0]);
            return m.getReturnType()==void.class?null:vertex[0];
        });
        List<ResourceLocation> skins=new ArrayList<>();
        IRenderTypeBuffer buffers=type->{
            Object state=((dev.sableprops.mixin.EditorRenderTypeAccess)type).sableprops$editorValue();
            Object layer=((dev.sableprops.mixin.EditorRenderStateAccess)state).sableprops$editorValue();
            skins.add(((dev.sableprops.mixin.EditorTextureAccess)layer).sableprops$editorValue().orElse(null));
            if(skins.size()>1) {
                type.func_228547_a_();
                require(!org.lwjgl.opengl.GL11.glIsEnabled(2896),"Prop marker retained directional shading");
                type.func_228549_b_();
            }
            return vertex[0];
        };game.func_175598_ae().func_178633_a(false);
        try {game.func_175598_ae().func_229084_a_(cube,0,0,0,0,1,new MatrixStack(),buffers,15728880);}
        finally {game.func_175598_ae().func_178633_a(true);}
        require(points.size()==168,"Baked body/cross marker vertex count disagreed: "+points.size());
        ResourceLocation originalSkin=new ResourceLocation("sableprops","textures/item/sculpture.png");
        if(coated) require(!originalSkin.equals(skins.get(0)),"New cube body lost its gel coating");
        for(int i=1;i<skins.size();i++) require(originalSkin.equals(skins.get(i)),"Gel coating recolored an axis marker");
        AxisAlignedBB actual=bounds(points.subList(0,24));AxisAlignedBB expected=PropGeometry.worldBounds(PropGeometry.localBox(cube),new Vector3d(0,cube.func_213302_cg()*.5,0),rotation);
        require(actual.func_189972_c().func_72438_d(expected.func_189972_c())<.001&&Math.abs(actual.func_216364_b()-expected.func_216364_b())<.001&&Math.abs(actual.func_216360_c()-expected.func_216360_c())<.001,"Body renderer did not match physics bounds: scale="+scale+" actual="+actual+" expected="+expected+" dimensions="+cube.func_213311_cf()+","+cube.func_213302_cg());
        for(int axis=0;axis<3;axis++) {
            AxisAlignedBB marker=bounds(points.subList(24+axis*48,24+(axis+1)*48));
            double length=axis==0?marker.func_216364_b():axis==1?marker.func_216360_c():marker.func_216362_d();
            require(Math.abs(length-.625*Math.max(cube.func_213311_cf(),cube.func_213302_cg())/.75)<.001,"Marker rotated away from world axis "+axis+" length="+length);
        }
        cube.func_70106_y();return points;
    }
    private static void checkItemLighting(Minecraft game,ItemStack item,IBakedModel model) {
        final int[] unlit={0};
        final IVertexBuilder[] vertex={null};
        vertex[0]=(IVertexBuilder)Proxy.newProxyInstance(SculptureAssetsGameProbe.class.getClassLoader(),new Class[]{IVertexBuilder.class},(o,m,args)->m.getReturnType()==void.class?null:vertex[0]);
        IRenderTypeBuffer buffers=type->{
            type.func_228547_a_();
            if(!org.lwjgl.opengl.GL11.glIsEnabled(2896)) unlit[0]++;
            type.func_228549_b_();return vertex[0];
        };
        game.func_175599_af().func_229111_a_(item,net.minecraft.client.renderer.model.ItemCameraTransforms.TransformType.GUI,false,new MatrixStack(),buffers,0,net.minecraft.client.renderer.texture.OverlayTexture.field_229196_a_,model);
        require(unlit[0]>=3,"Item axes do not use an unlit layer");
    }
    private static void snapshot(Minecraft game)throws Exception {
        net.minecraft.client.shader.Framebuffer image=new net.minecraft.client.shader.Framebuffer(768,384,true,false);
        image.func_147604_a(.08f,.08f,.1f,1);image.func_216493_b(false);image.func_147610_a(true);
        com.mojang.blaze3d.systems.RenderSystem.matrixMode(5889);com.mojang.blaze3d.systems.RenderSystem.pushMatrix();com.mojang.blaze3d.systems.RenderSystem.loadIdentity();
        com.mojang.blaze3d.systems.RenderSystem.ortho(-3,3,-1.5,1.5,-100,100);
        com.mojang.blaze3d.systems.RenderSystem.matrixMode(5888);com.mojang.blaze3d.systems.RenderSystem.pushMatrix();com.mojang.blaze3d.systems.RenderSystem.loadIdentity();
        com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
        net.minecraft.client.renderer.ActiveRenderInfo previous=game.func_175598_ae().field_217783_c;
        net.minecraft.entity.item.ArmorStandEntity camera=new net.minecraft.entity.item.ArmorStandEntity(game.field_71441_e,4,103,6);
        camera.field_70142_S=camera.field_70169_q=4;camera.field_70137_T=camera.field_70167_r=103;camera.field_70136_U=camera.field_70166_s=6;
        net.minecraft.client.renderer.ActiveRenderInfo view=new net.minecraft.client.renderer.ActiveRenderInfo();view.func_216772_a(game.field_71441_e,camera,false,false,1);
        game.func_175598_ae().field_217783_c=view;game.func_175598_ae().func_178633_a(false);
        IRenderTypeBuffer.Impl buffers=IRenderTypeBuffer.func_228455_a_(new net.minecraft.client.renderer.BufferBuilder(65536));
        try {
            for(int i=0;i<3;i++) {
                SculptureCube cube=SculptureCube.type.func_200721_a(game.field_71441_e);double x=(i-1)*2;
                cube.func_70107_b(x,100,0);cube.field_70142_S=cube.field_70169_q=x;cube.field_70137_T=cube.field_70167_r=100;cube.field_70136_U=cube.field_70166_s=0;
                ((PropAccess)(Object)cube).sableprops$publish(new PropPose(cube.func_213303_ch(),new Quaternion(i==0?0:35,i==0?0:45,i==0?0:20,true),Vector3d.field_186680_a,1,false));
                if(i==2) ((PropAccess)(Object)cube).sableprops$setCoating(new GelCoating(GelType.REPULSION,GelType.REPULSION.rgb(),17));
                MatrixStack matrix=new MatrixStack();matrix.func_227863_a_(Vector3f.field_229179_b_.func_229187_a_(22));matrix.func_227863_a_(Vector3f.field_229181_d_.func_229187_a_(-25));
                game.func_175598_ae().func_229084_a_(cube,x,-.375,0,0,1,matrix,buffers,15728880);cube.func_70106_y();
            }
            buffers.func_228461_a_();
            try(net.minecraft.client.renderer.texture.NativeImage pixels=net.minecraft.util.ScreenShotHelper.func_198052_a(768,384,image)) {pixels.func_209270_a(java.nio.file.Paths.get("sculpture-cube-preview.png"));}
        } finally {
            game.func_175598_ae().field_217783_c=previous;game.func_175598_ae().func_178633_a(true);
            com.mojang.blaze3d.systems.RenderSystem.matrixMode(5888);com.mojang.blaze3d.systems.RenderSystem.popMatrix();com.mojang.blaze3d.systems.RenderSystem.matrixMode(5889);com.mojang.blaze3d.systems.RenderSystem.popMatrix();com.mojang.blaze3d.systems.RenderSystem.matrixMode(5888);
            game.func_147110_a().func_147610_a(true);image.func_147608_a();
        }
    }
    private static AxisAlignedBB bounds(List<Vector3d> points) {
        AxisAlignedBB box=new AxisAlignedBB(points.get(0),points.get(0));for(Vector3d point:points) box=box.func_111270_a(new AxisAlignedBB(point,point));return box;
    }
    private static void require(boolean ok,String why){if(!ok)throw new AssertionError(why);}
}
