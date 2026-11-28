package dev.sableprops.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import dev.sableprops.Sculpture;
import dev.sableprops.SculptureTransform;
import net.minecraft.block.Blocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Atlases;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.texture.AtlasTexture;
import net.minecraft.client.renderer.texture.NativeImage;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;
import net.minecraftforge.registries.ForgeRegistries;

public final class SculptureLightingGameProbe {
    private static float[] capturedDepth;
    public static void check(Minecraft game) throws Exception {
        BlockPos pos = new BlockPos(game.field_71439_g.func_213303_ch()).func_177982_a(0, 5, 3);
        for (int x = -2; x <= 2; x++) for (int y = -3; y <= 3; y++) for (int z = -2; z <= 2; z++)
            game.field_71441_e.func_180501_a(pos.func_177982_a(x,y,z), Blocks.field_150350_a.func_176223_P(), 2);
        game.field_71441_e.func_180501_a(pos, ForgeRegistries.BLOCKS.getValue(new ResourceLocation("sableprops:sculpture")).func_176223_P(), 2);
        Sculpture.Tile tile = (Sculpture.Tile) game.field_71441_e.func_175625_s(pos);
        checkBreakProtection(game,tile);
        Vector3d anchor = Vector3d.func_237491_b_(pos);
        SculptureLighting lighting = new SculptureLighting(game.field_71441_e, SculptureTransform.DEFAULT, anchor, false);
        float up = lighting.sample(Direction.UP,.5,1,.5,Blocks.field_150348_b.func_176223_P(),true,0).shade;
        float east = lighting.sample(Direction.EAST,1,.5,.5,Blocks.field_150348_b.func_176223_P(),true,0).shade;
        java.util.List<String> failures = new java.util.ArrayList<>();
        if (Math.abs(up - east) > .001 || Math.abs(up - 1) > .001)
            failures.add("Vertex colours apply a second directional shade: up=" + up + " east=" + east);
        for(int[] roof:new int[][]{{0,1,0},{1,1,0},{2,1,0},{0,1,1}})
            game.field_71441_e.func_180501_a(pos.func_177982_a(roof[0],roof[1],roof[2]),ForgeRegistries.BLOCKS.getValue(new ResourceLocation("minecraft:redstone_block")).func_176223_P(),2);
        SculptureTransform thin = SculptureTransform.DEFAULT.with(SculptureTransform.SIZE,0,80)
            .with(SculptureTransform.SIZE,1,8).with(SculptureTransform.SIZE,2,80)
            .with(SculptureTransform.PIVOT,0,40).with(SculptureTransform.PIVOT,2,40);
        SculptureLighting half = new SculptureLighting(game.field_71441_e,thin,anchor,false);
        float suspended = half.sample(Direction.UP,1,.50015,1,Blocks.field_150348_b.func_176223_P(),true,0).shade;
        float touching = half.sample(Direction.UP,1,1.00015,1,Blocks.field_150348_b.func_176223_P(),true,0).shade;
        if(suspended<.9f || suspended<touching+.2f)
            failures.add("Half-block Sculpture receives contact AO from a floating L-shaped roof: gap="+suspended+" contact="+touching);
        for(int[] roof:new int[][]{{0,1,0},{1,1,0},{2,1,0},{0,1,1}})
            game.field_71441_e.func_180501_a(pos.func_177982_a(roof[0],roof[1],roof[2]),Blocks.field_150350_a.func_176223_P(),2);
        BlockPos standing=game.field_71439_g.func_233580_cy_().func_177982_a(4,0,0);
        while(game.field_71441_e.func_180495_p(standing.func_177977_b()).func_196958_f() && standing.func_177956_o()>0)
            standing=standing.func_177977_b();
        SculptureTransform tall=SculptureTransform.DEFAULT.with(SculptureTransform.SIZE,0,80)
            .with(SculptureTransform.SIZE,1,48).with(SculptureTransform.SIZE,2,80);
        SculptureLighting wallLight=new SculptureLighting(game.field_71441_e,tall,Vector3d.func_237491_b_(standing),false);
        SculptureLighting.Sample bottom=wallLight.sample(Direction.NORTH,.5,.001,0,Blocks.field_150348_b.func_176223_P(),true,0);
        SculptureLighting.Sample next=wallLight.sample(Direction.NORTH,.5,1.001,0,Blocks.field_150348_b.func_176223_P(),true,0);
        if((bottom.light>>>16)<(next.light>>>16)-16)
            failures.add("Three-block wall bottom row samples light from inside the floor: bottom="+(bottom.light>>>16)+" next="+(next.light>>>16));
        // Coplanar real blocks behind a north-facing Sculpture face must not add an AO seam.
        game.field_71441_e.func_180501_a(pos.func_177982_a(1,0,0), Blocks.field_150348_b.func_176223_P(), 2);
        SculptureLighting wall = new SculptureLighting(game.field_71441_e, SculptureTransform.DEFAULT, anchor, false);
        float seam = wall.sample(Direction.NORTH,1,.5,0,Blocks.field_150348_b.func_176223_P(),true,0).shade;
        float middle = wall.sample(Direction.NORTH,.5,.5,0,Blocks.field_150348_b.func_176223_P(),true,0).shade;
        if (Math.abs(seam - middle) > .001) throw new AssertionError("Flush real/Sculpture seam acquired false ambient occlusion");
        game.field_71441_e.func_180501_a(pos.func_177982_a(1,0,0), Blocks.field_150350_a.func_176223_P(), 2);
        for (int x=-1;x<=1;x++) for(int z=-1;z<=1;z++) game.field_71441_e.func_180501_a(pos.func_177982_a(x,-2,z), Blocks.field_150348_b.func_176223_P(), 2);
        double originalGamma=game.field_71474_y.field_74333_Y;
        game.field_71474_y.field_74333_Y=.5;
        game.field_71460_t.func_228384_l_().func_205107_a();
        game.field_71460_t.func_228384_l_().func_205106_a(1);
        Framebuffer frame = new Framebuffer(192,192,true,false);
        RenderSystem.matrixMode(5889); RenderSystem.pushMatrix(); RenderSystem.loadIdentity(); RenderSystem.ortho(-1,2,-2,1,-100,100);
        RenderSystem.matrixMode(5888); RenderSystem.pushMatrix(); RenderSystem.loadIdentity(); RenderSystem.enableDepthTest();
        try {
            checkAtlasGradient(game, frame, failures);
            Class<?> palette=Class.forName("dev.sableprops.client.SculptureShadows$Palette");
            java.lang.reflect.Constructor<?> constructor=palette.getDeclaredConstructor(net.minecraft.world.World.class); constructor.setAccessible(true);
            java.lang.reflect.Field contrast=palette.getDeclaredField("contrast"); contrast.setAccessible(true);
            float[][] values=(float[][])contrast.get(constructor.newInstance(game.field_71441_e));
            if(values[3][12*16]<.01) failures.add("An already shaded receiver cancels the Sculpture shadow, creating a hole");
            checkWallContact(game,frame,tile,failures);
            int[] plain = capture(game, frame, tile, false);
            float[] receiverDepth=capturedDepth.clone();
            PortalViewWork.newFrame();
            long preparations=SculptureShadows.scenePreparations;
            int[] shadow = capture(game, frame, tile, true);
            if(!java.util.Arrays.equals(shadow,capture(game,frame,tile,true)) || SculptureShadows.scenePreparations!=preparations+1)
                failures.add("Portal views did not reuse identical shadow preparation");
            dev.sableprops.ModSettings.OPTIMIZED_PORTALS.set(false);
            if(!java.util.Arrays.equals(shadow,capture(game,frame,tile,true))) failures.add("Optimized portal shadow preparation changed visible pixels");
            dev.sableprops.ModSettings.OPTIMIZED_PORTALS.set(true);
            net.minecraft.nbt.CompoundNBT shadingSave=tile.func_189517_E_();
            net.minecraft.nbt.CompoundNBT oldStyle=shadingSave.func_74737_b(); oldStyle.func_74757_a("OldShading",true);
            tile.func_230337_a_(tile.func_195044_w(),oldStyle);
            if(!java.util.Arrays.equals(plain,capture(game,frame,tile,true)))
                failures.add("Old shading still contributes custom shadows or AO");
            checkOldModelLighting(tile,failures);
            tile.func_230337_a_(tile.func_195044_w(),shadingSave);
            capture(game,frame,tile,true);
            if(!java.util.Arrays.equals(receiverDepth,capturedDepth)) failures.add("Shadow pass wrote into the receiver depth buffer");
            int darkened=0;
            for(int i=0;i<plain.length;i++) if((plain[i]&255)-(shadow[i]&255)>1) darkened++;
            if(darkened<100) throw new AssertionError("Sculpture cast no visible GPU shadow: pixels="+darkened);
            java.util.Set<Integer> falloff = new java.util.HashSet<>();
            for (int x = 40; x < 152; x++) {
                int delta = (plain[96*192+x]&255)-(shadow[96*192+x]&255);
                if(delta>0) falloff.add(delta);
            }
            if(falloff.size()<4) failures.add("Shadow edge lacks soft falloff: intensity levels="+falloff.size());
            long normalDarkness=0;
            for(int i=0;i<plain.length;i++) normalDarkness+=Math.max(0,(plain[i]&255)-(shadow[i]&255));
            game.field_71474_y.field_74333_Y=1;
            game.field_71460_t.func_228384_l_().func_205107_a();
            game.field_71460_t.func_228384_l_().func_205106_a(1);
            int[] brightPlain=capture(game,frame,tile,false),brightShadow=capture(game,frame,tile,true);
            long brightDarkness=0;
            for(int i=0;i<plain.length;i++) brightDarkness+=Math.max(0,(brightPlain[i]&255)-(brightShadow[i]&255));
            if(normalDarkness<100 || brightDarkness>=normalDarkness*.8)
                failures.add("Sculpture shadows ignore native brightness/lightmap: normal="+normalDarkness+" bright="+brightDarkness);
            game.field_71474_y.field_74333_Y=.5;
            game.field_71460_t.func_228384_l_().func_205107_a();
            game.field_71460_t.func_228384_l_().func_205106_a(1);
            net.minecraft.nbt.CompoundNBT original = tile.func_189517_E_();
            net.minecraft.nbt.CompoundNBT moved = original.func_74737_b();
            moved.func_218657_a("Transform", SculptureTransform.DEFAULT.with(SculptureTransform.POSITION,1,80).write());
            tile.func_230337_a_(tile.func_195044_w(),moved);
            MatrixStack identity = new MatrixStack();
            RenderViewCulling.push(identity.func_227866_c_().func_227870_a_(),
                net.minecraft.util.math.vector.Matrix4f.func_195877_a(4,2,-100,100), anchor.func_72441_c(0,-1,0));
            try {
                if(RenderViewCulling.visible(tile,1)) throw new AssertionError("Offscreen caster fixture is still model-visible");
                int[] hiddenCaster = capture(game,frame,tile,true);
                int visibleShadow=0;
                for(int i=0;i<plain.length;i++) if((plain[i]&255)-(hiddenCaster[i]&255)>1) visibleShadow++;
                if(visibleShadow<100) failures.add("Culled caster lost its visible shadow: pixels="+visibleShadow);
            } finally { RenderViewCulling.pop(); tile.func_230337_a_(tile.func_195044_w(),original); }
            net.minecraft.nbt.CompoundNBT wide = original.func_74737_b();
            wide.func_218657_a("Transform",SculptureTransform.DEFAULT.with(SculptureTransform.SIZE,0,48).write());
            tile.func_230337_a_(tile.func_195044_w(),wide);
            BlockPos blocker=pos.func_177982_a(1,3,0);
            game.field_71441_e.func_180501_a(blocker,Blocks.field_150348_b.func_176223_P(),2);
            int[] lit=capture(game,frame,tile,false,1), blocked=capture(game,frame,tile,true,1);
            int blockShadow=0;
            for(int i=0;i<lit.length;i++) if((lit[i]&255)-(blocked[i]&255)>1) blockShadow++;
            if(blockShadow>8) failures.add("Ordinary block lighting was counted again by the cast-shadow overlay: pixels="+blockShadow);
            game.field_71441_e.func_180501_a(blocker,Blocks.field_150350_a.func_176223_P(),2);
            int[] cleared=capture(game,frame,tile,true,1);
            int stale=0;
            for(int i=0;i<lit.length;i++) if((lit[i]&255)-(cleared[i]&255)>1) stale++;
            if(stale>8) failures.add("Removed block retained a stale shadow: pixels="+stale);
            game.field_71441_e.func_180501_a(blocker,ForgeRegistries.BLOCKS.getValue(new ResourceLocation("sableprops:sculpture")).func_176223_P(),2);
            Sculpture.Tile other=(Sculpture.Tile)game.field_71441_e.func_175625_s(blocker);
            net.minecraft.nbt.CompoundNBT otherData=other.func_189517_E_();
            game.field_71441_e.func_180501_a(blocker,Blocks.field_150350_a.func_176223_P(),2);
            java.lang.reflect.Method create=dev.sableprops.WorldObject.class.getDeclaredMethod("create",net.minecraft.world.World.class,
                net.minecraft.tileentity.TileEntity.class,net.minecraft.nbt.CompoundNBT.class);
            create.setAccessible(true);
            dev.sableprops.WorldObject virtual=(dev.sableprops.WorldObject)create.invoke(null,game.field_71441_e,other,otherData);
            int[] otherShadow=capture(game,frame,tile,true,1);
            int sculptureShadow=0;
            for(int i=0;i<lit.length;i++) if((lit[i]&255)-(otherShadow[i]&255)>1) sculptureShadow++;
            if(sculptureShadow<100) failures.add("Grid-free Sculpture did not cast onto Sculpture: pixels="+sculptureShadow);
            virtual.func_70106_y();
            tile.func_230337_a_(tile.func_195044_w(),original);
            if(!failures.isEmpty()) throw new AssertionError(failures.toString());
            System.out.println("SCULPTURE_LIGHTING_PASS native shading, AO, soft edges, offscreen casters, block and Sculpture receivers; pixels="+darkened);
        } finally {
            game.field_71474_y.field_74333_Y=originalGamma;
            game.field_71460_t.func_228384_l_().func_205107_a();
            game.field_71460_t.func_228384_l_().func_205106_a(1);
            RenderSystem.popMatrix(); RenderSystem.matrixMode(5889); RenderSystem.popMatrix(); RenderSystem.matrixMode(5888);
            game.func_147110_a().func_147610_a(true); frame.func_147608_a();
        }
    }
    private static int[] capture(Minecraft game, Framebuffer frame, Sculpture.Tile tile, boolean shadow) throws Exception {
        return capture(game,frame,tile,shadow,-1);
    }
    private static int[] capture(Minecraft game, Framebuffer frame, Sculpture.Tile tile, boolean shadow, float height) throws Exception {
        IRenderTypeBuffer.Impl buffers=game.func_228019_au_().func_228487_b_(); buffers.func_228461_a_();
        frame.func_147604_a(.1f,.1f,.1f,1);frame.func_216493_b(false);frame.func_147610_a(true);
        MatrixStack matrix=new MatrixStack();matrix.func_227863_a_(new Vector3f(1,0,0).func_229187_a_(90));
        TextureAtlasSprite sprite=game.func_228015_a_(AtlasTexture.field_110575_b).apply(new ResourceLocation("minecraft:block/white_concrete"));
        IVertexBuilder out=buffers.getBuffer(Atlases.func_228783_h_());
        for(float[] p:new float[][]{{-1,-1,-1},{-1,-1,2},{2,-1,2},{2,-1,-1}})
            out.func_227888_a_(matrix.func_227866_c_().func_227870_a_(),p[0],height,p[2]).func_227885_a_(1,1,1,1)
                .func_225583_a_(sprite.func_94214_a(8),sprite.func_94207_b(8)).func_227891_b_(655360).func_227886_a_(15728880)
                .func_225584_a_(0,1,0).func_181675_d();
        buffers.func_228462_a_(Atlases.func_228783_h_());
        if(shadow) SculptureShadows.renderScene(game.field_71441_e,1,Vector3d.func_237491_b_(tile.func_174877_v()),matrix);
        buffers.func_228461_a_();
        java.nio.FloatBuffer depth=org.lwjgl.BufferUtils.createFloatBuffer(192*192);
        org.lwjgl.opengl.GL11.glReadPixels(0,0,192,192,org.lwjgl.opengl.GL11.GL_DEPTH_COMPONENT,org.lwjgl.opengl.GL11.GL_FLOAT,depth);
        capturedDepth=new float[192*192]; depth.get(capturedDepth);
        try(NativeImage image=ScreenShotHelper.func_198052_a(192,192,frame)) {
            int[] pixels=new int[192*192];for(int y=0;y<192;y++)for(int x=0;x<192;x++)pixels[y*192+x]=image.func_195709_a(x,y);
            if(shadow)image.func_209270_a(java.nio.file.Paths.get("sculpture-shadow-preview.png"));
            return pixels;
        }
    }

    private static void checkAtlasGradient(Minecraft game, Framebuffer frame, java.util.List<String> failures) throws Exception {
        IRenderTypeBuffer.Impl buffers=game.func_228019_au_().func_228487_b_(); buffers.func_228461_a_();
        frame.func_147604_a(0,0,0,1); frame.func_216493_b(false); frame.func_147610_a(true);
        TextureAtlasSprite sprite=game.func_228015_a_(AtlasTexture.field_110575_b).apply(new ResourceLocation("minecraft:block/white_concrete"));
        IVertexBuilder out=buffers.getBuffer(Atlases.func_228783_h_());
        for(float[] p:new float[][]{{-1,-2,.15f},{2,-2,1},{2,1,1},{-1,1,.15f}})
            out.func_225582_a_(p[0],p[1],0).func_227885_a_(p[2],p[2],p[2],1)
                .func_225583_a_(sprite.func_94214_a(8),sprite.func_94207_b(8)).func_227891_b_(655360)
                .func_227886_a_(15728880).func_225584_a_(0,0,1).func_181675_d();
        buffers.func_228461_a_();
        try(NativeImage image=ScreenShotHelper.func_198052_a(192,192,frame)) {
            java.util.Set<Integer> shades=new java.util.HashSet<>();
            for(int x=32;x<160;x++) shades.add(image.func_195709_a(x,96)&255);
            if(shades.size()<20) failures.add("Canonical Sculpture atlas flattens vertex AO across entire tiles: shades="+shades.size());
        }
    }
    private static void checkOldModelLighting(Sculpture.Tile tile,java.util.List<String> failures) {
        java.util.List<Integer> lights=new java.util.ArrayList<>();
        IVertexBuilder vertices=(IVertexBuilder)java.lang.reflect.Proxy.newProxyInstance(IVertexBuilder.class.getClassLoader(),new Class<?>[]{IVertexBuilder.class},(proxy,method,args)-> {
            if(method.getName().equals("func_227886_a_")) lights.add((Integer)args[0]);
            return method.getReturnType()==Void.TYPE?null:proxy;
        });
        int supplied=0x00100020;
        SculptureRenderer.render(tile,tile.transform(),new MatrixStack(),type->vertices,supplied,655360);
        if(lights.isEmpty() || lights.stream().anyMatch(value->value!=supplied)) failures.add("Old model lighting no longer uses its original uniform light");
    }
    private static void checkBreakProtection(Minecraft game,Sculpture.Tile tile) throws Exception {
        net.minecraft.util.math.RayTraceResult before=game.field_71476_x;
        java.lang.reflect.Constructor<Sculpture.Hit> constructor=Sculpture.Hit.class.getDeclaredConstructor(Sculpture.Tile.class,Direction.class,Vector3d.class);
        constructor.setAccessible(true);
        net.minecraft.util.math.BlockRayTraceResult hit=constructor.newInstance(tile,Direction.NORTH,Vector3d.func_237489_a_(tile.func_174877_v()));
        try {
            BlockPos front=tile.func_174877_v().func_177982_a(0,0,-2);
            game.field_71441_e.func_180501_a(front,Blocks.field_150348_b.func_176223_P(),2);
            game.field_71476_x=new net.minecraft.util.math.BlockRayTraceResult(Vector3d.func_237489_a_(front),Direction.NORTH,front,false);
            SculptureInput.click(new net.minecraftforge.client.event.InputEvent.ClickInputEvent(0,game.field_71474_y.field_74312_F,net.minecraft.util.Hand.MAIN_HAND));
            if(!game.field_71442_b.func_187103_a(front)) throw new AssertionError("Native foreground block break failed");
            game.field_71476_x=hit;
            net.minecraftforge.client.event.InputEvent.ClickInputEvent click=new net.minecraftforge.client.event.InputEvent.ClickInputEvent(0,game.field_71474_y.field_74312_F,net.minecraft.util.Hand.MAIN_HAND);
            SculptureInput.click(click);
            if(!click.isCanceled() || click.shouldSwingHand()) throw new AssertionError("Held mining click leaked into revealed Sculpture");
            SculptureInput.tick(new net.minecraftforge.event.TickEvent.ClientTickEvent(net.minecraftforge.event.TickEvent.Phase.START));
            click=new net.minecraftforge.client.event.InputEvent.ClickInputEvent(0,game.field_71474_y.field_74312_F,net.minecraft.util.Hand.MAIN_HAND);
            SculptureInput.click(click);
            if(!click.isCanceled() || click.shouldSwingHand()) throw new AssertionError("Rapid released/repressed click bypassed post-break cooldown");
        } finally { game.field_71476_x=before; }
    }

    private static void checkWallContact(Minecraft game,Framebuffer frame,Sculpture.Tile tile,java.util.List<String> failures) throws Exception {
        BlockPos anchor=tile.func_174877_v();
        for(int x=-1;x<=1;x++) for(int y=-1;y<=1;y++)
            game.field_71441_e.func_180501_a(anchor.func_177982_a(x,y,-1),Blocks.field_150348_b.func_176223_P(),2);
        int[] plain=contactWallImage(game,frame,tile,false), ao=contactWallImage(game,frame,tile,true);
        int dark=0;
        for(int i=0;i<plain.length;i++) if((plain[i]&255)-(ao[i]&255)>2) dark++;
        if(dark<100) failures.add("Sculpture contributes no contact AO to ordinary vertical block faces: pixels="+dark);
        for(int x=-1;x<=1;x++) for(int y=-1;y<=1;y++)
            game.field_71441_e.func_180501_a(anchor.func_177982_a(x,y,-1),Blocks.field_150350_a.func_176223_P(),2);
        BlockPos wall=anchor.func_177982_a(0,0,-1);
        game.field_71441_e.func_180501_a(wall,ForgeRegistries.BLOCKS.getValue(new ResourceLocation("sableprops:sculpture")).func_176223_P(),2);
        Sculpture.Tile receiver=(Sculpture.Tile)game.field_71441_e.func_175625_s(wall);
        net.minecraft.nbt.CompoundNBT data=receiver.func_189517_E_();
        data.func_218657_a("Transform",SculptureTransform.DEFAULT.with(SculptureTransform.SIZE,0,48).with(SculptureTransform.SIZE,1,48)
            .with(SculptureTransform.POSITION,0,-16).with(SculptureTransform.POSITION,1,-16).write());
        receiver.func_230337_a_(receiver.func_195044_w(),data);
        plain=contactWallImage(game,frame,tile,false); ao=contactWallImage(game,frame,tile,true); dark=0;
        for(int i=0;i<plain.length;i++) if((plain[i]&255)-(ao[i]&255)>2) dark++;
        if(dark<100) failures.add("Sculpture contributes no contact AO to another Sculpture wall: pixels="+dark);
        game.field_71441_e.func_180501_a(wall,Blocks.field_150350_a.func_176223_P(),2);
    }
    private static int[] contactWallImage(Minecraft game,Framebuffer frame,Sculpture.Tile tile,boolean ao) throws Exception {
        IRenderTypeBuffer.Impl buffers=game.func_228019_au_().func_228487_b_(); buffers.func_228461_a_();
        frame.func_147604_a(.1f,.1f,.1f,1); frame.func_216493_b(false); frame.func_147610_a(true);
        TextureAtlasSprite sprite=game.func_228015_a_(AtlasTexture.field_110575_b).apply(new ResourceLocation("minecraft:block/white_concrete"));
        IVertexBuilder out=buffers.getBuffer(Atlases.func_228783_h_());
        for(float[] p:new float[][]{{-1,-2},{2,-2},{2,1},{-1,1}})
            out.func_225582_a_(p[0],p[1],0).func_227885_a_(1,1,1,1)
                .func_225583_a_(sprite.func_94214_a(8),sprite.func_94207_b(8)).func_227891_b_(655360)
                .func_227886_a_(15728880).func_225584_a_(0,0,1).func_181675_d();
        buffers.func_228461_a_();
        if(ao) SculptureShadows.renderScene(game.field_71441_e,1,Vector3d.func_237491_b_(tile.func_174877_v()),new MatrixStack());
        try(NativeImage image=ScreenShotHelper.func_198052_a(192,192,frame)) {
            int[] pixels=new int[192*192]; for(int y=0;y<192;y++)for(int x=0;x<192;x++)pixels[y*192+x]=image.func_195709_a(x,y);
            return pixels;
        }
    }
}
