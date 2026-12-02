package dev.sableprops.client;

import dev.sableprops.*;
import java.lang.reflect.*;
import java.nio.file.Paths;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;

/** Drives the actual Screen input handlers in a hidden real world. */
public final class SculptureEditorGameProbe {
    private static int phase,ticks,bodyRenders,frames,phaseFrame;
    private static final java.util.List<String> controlFailures=new java.util.ArrayList<>();
    private static Sculpture.Tile tile;
    private static SculptureScreen screen;
    private static Entity previous;
    private static Vector3d initialEye;
    private static SculptureTransform original;
    private static double verticalStart;
    private static int originalGuiScale;
    private static BlockPos pos;
    private static final Object LISTENER=new Object() {
        @net.minecraftforge.eventbus.api.SubscribeEvent public void frame(net.minecraftforge.event.TickEvent.RenderTickEvent event) {
            if(event.phase==net.minecraftforge.event.TickEvent.Phase.END) frames++;
        }
        @net.minecraftforge.eventbus.api.SubscribeEvent public void body(net.minecraftforge.client.event.RenderPlayerEvent.Pre event) {
            if(event.getPlayer()==Minecraft.func_71410_x().field_71439_g&&SculptureEditor.alpha(event.getPlayer())>.1) bodyRenders++;
        }
    };
    public static boolean tick(Minecraft game)throws Exception {
        if(++ticks>150) throw new AssertionError("Editor lifecycle timed out");
        if(phase==0) {
            originalGuiScale=game.field_71474_y.field_74335_Z;
            previous=game.func_175606_aa();initialEye=game.field_71460_t.func_215316_n().func_216785_c();
            pos=game.field_71439_g.func_233580_cy_().func_177982_a(0,0,4);
            game.field_71441_e.func_180501_a(pos,ForgeRegistries.BLOCKS.getValue(new ResourceLocation("sableprops:sculpture")).func_176223_P(),2);
            tile=Sculpture.at(game.field_71441_e,pos);require(tile!=null,"Missing loaded editor fixture");
            original=tile.transform();
            SculptureScreen.open(GelHelperNetwork.worldId(game.field_71441_e),pos,UUID.randomUUID(),original,null);
            screen=(SculptureScreen)game.field_71462_r;
            require(screen.cameraState().position.func_72438_d(initialEye)<1e-5,"Camera did not start at the current view");
            require(game.field_71474_y.field_74335_Z==SculptureCamera.guiScale(game.func_228018_at_().func_198109_k(),game.func_228018_at_().func_198091_l()),"Editor did not choose its responsive GUI scale");
            require(game.func_175606_aa()!=game.field_71439_g,"Editor still uses the player's body as its camera");
            screen.func_231044_a_(20,40,0);screen.func_231048_c_(20,40,0);
            screen.func_231044_a_(20,88,0);screen.func_231048_c_(20,88,0);
            require(screen.cameraState().tool(SculptureTransform.SIZE)&&screen.cameraState().tool(SculptureTransform.POSITION)&&screen.cameraState().tool(SculptureTransform.ROTATION),"Toolbar modes are still exclusive");
            Field fields=SculptureScreen.class.getDeclaredField("fields");fields.setAccessible(true);
            TextFieldWidget field=((TextFieldWidget[][])fields.get(screen))[SculptureTransform.SIZE][0];
            screen.func_231044_a_(field.field_230690_l_+3,field.field_230691_m_+3,0);screen.func_231048_c_(field.field_230690_l_+3,field.field_230691_m_+3,0);
            screen.func_231046_a_(GLFW.GLFW_KEY_HOME,0,0);
            for(int i=0;i<8;i++) screen.func_231046_a_(GLFW.GLFW_KEY_DELETE,0,0);
            screen.func_231042_a_('8',0);screen.func_231042_a_('0',0);
            screen.func_231044_a_(screen.field_230708_k_*.5,screen.field_230709_l_*.5,0);screen.func_231048_c_(screen.field_230708_k_*.5,screen.field_230709_l_*.5,0);
            screen.cameraState().position=initialEye.func_72441_c(5,3,-6);
            Vector3d delta=new Vector3d(pos.func_177958_n()+2,pos.func_177956_o()+.5,pos.func_177952_p()+.5).func_178788_d(screen.cameraState().position);
            screen.cameraState().yaw=(float)Math.toDegrees(Math.atan2(-delta.field_72450_a,delta.field_72449_c));
            screen.cameraState().pitch=(float)Math.toDegrees(Math.atan2(-delta.field_72448_b,Math.hypot(delta.field_72450_a,delta.field_72449_c)));
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(LISTENER);
            phase=1;ticks=0;phaseFrame=frames;return false;
        }
        if(phase==1&&frames-phaseFrame>=4) {
            require(game.field_71460_t.func_215316_n().func_216785_c().func_72438_d(screen.cameraState().position)<1e-4,"World camera added third-person/eye-height offsets");
            require(tile.transform().component(SculptureTransform.SIZE,0)==80,"Numeric editor input did not reach live preview");
            require(SculptureTransform.read(tile.func_189517_E_().func_74775_l("Transform")).component(SculptureTransform.SIZE,0)==original.component(SculptureTransform.SIZE,0),"Preview modified serialized state before Done");
            require(bodyRenders>0,"The player body was not rendered in the real world");
            checkFadeBatches();checkFadeBuffer();checkFontFade();
            try {checkFadeDepth(game);} catch(AssertionError failure) {controlFailures.add(failure.getMessage());System.out.println("EDITOR_FADE_DEPTH_FAIL "+failure.getMessage());}
            try {checkToolPixels(game);} catch(AssertionError failure) {controlFailures.add(failure.getMessage());}
            checkGizmoLabels();
            snapshot(game,"sculpture-editor-world.png");
            // Use projected handle position, then deliver a real mouse drag.
            Field mode=SculptureScreen.class.getDeclaredField("mode");mode.setAccessible(true);mode.setInt(screen,SculptureTransform.POSITION);
            Method end=SculptureScreen.class.getDeclaredMethod("handleEnd",int.class);end.setAccessible(true);
            Vector3d handle=(Vector3d)end.invoke(screen,0);
            double before=tile.transform().component(SculptureTransform.POSITION,0);
            screen.func_231044_a_(handle.field_72450_a,handle.field_72448_b,0);
            screen.func_231045_a_(handle.field_72450_a+20,handle.field_72448_b,0,20,0);
            screen.func_231048_c_(handle.field_72450_a+20,handle.field_72448_b,0);
            screen.advance();require(tile.transform().component(SculptureTransform.POSITION,0)!=before,"Projected position gizmo drag did not edit the Sculpture");
            Method center=SculptureScreen.class.getDeclaredMethod("center");center.setAccessible(true);
            Vector3d orbitCenter=(Vector3d)center.invoke(screen);
            double orbitDistance=screen.cameraState().position.func_72438_d(orbitCenter);
            double mx=screen.field_230708_k_*.5,my=screen.field_230709_l_*.5;
            screen.func_231044_a_(mx,my,2);
            screen.func_231045_a_(mx+40,my+20,2,40,20);
            screen.func_231048_c_(mx+40,my+20,2);
            require(Math.abs(screen.cameraState().position.func_72438_d(orbitCenter)-orbitDistance)<1e-5,"Middle mouse changed orbit radius");
            require(screen.cameraState().forward().func_72430_b(orbitCenter.func_178788_d(screen.cameraState().position).func_72432_b())>.99999,"Middle mouse did not orbit the Sculpture");
            Vector3d beforePan=screen.cameraState().position;
            float panYaw=screen.cameraState().yaw,panPitch=screen.cameraState().pitch;
            screen.func_231046_a_(GLFW.GLFW_KEY_LEFT_SHIFT,0,0);
            screen.func_231044_a_(mx,my,2);
            screen.func_231045_a_(mx+20,my+10,2,20,10);
            screen.func_231048_c_(mx+20,my+10,2);
            screen.func_223281_a_(GLFW.GLFW_KEY_LEFT_SHIFT,0,0);
            require(screen.cameraState().position.func_72438_d(beforePan)>.5,"Shift-middle mouse did not pan");
            require(screen.cameraState().yaw==panYaw&&screen.cameraState().pitch==panPitch,"Shift-middle mouse orbited instead of panning");
            screen.func_231044_a_(24,screen.field_230709_l_-16,0);
            screen.func_231048_c_(24,screen.field_230709_l_-16,0);
            require(screen.cameraState().forward().func_72430_b(orbitCenter.func_178788_d(screen.cameraState().position).func_72432_b())>.99999,"Frame did not preserve orbit focus");
            checkBucket(game);
            screen.func_231046_a_(GLFW.GLFW_KEY_W,0,0);
            phase=2;ticks=0;phaseFrame=frames;return false;
        }
        if(phase==2&&frames-phaseFrame>=3) {
            screen.func_223281_a_(GLFW.GLFW_KEY_W,0,0);
            screen.cameraState().pitch=0;verticalStart=screen.cameraState().position.field_72448_b;
            screen.func_231046_a_(GLFW.GLFW_KEY_E,0,0);
            screen.func_231044_a_(screen.field_230708_k_-Math.max(112,Math.min(154,screen.field_230708_k_/4)),12,0);screen.func_231048_c_(screen.field_230708_k_-Math.max(112,Math.min(154,screen.field_230708_k_/4)),12,0);
            Field animated=SculptureScreen.class.getDeclaredField("animate");animated.setAccessible(true);
            require(animated.getBoolean(screen),"Animation toolbar button did not open the timeline");
            phase=3;ticks=0;phaseFrame=frames;return false;
        }
        if(phase==3&&frames-phaseFrame>=3) {
            screen.func_223281_a_(GLFW.GLFW_KEY_E,0,0);
            require(screen.cameraState().position.field_72448_b>verticalStart+.05,"E did not move the free camera up");
            require(game.field_71462_r==screen&&game.func_175606_aa()!=game.field_71439_g,"Animation tab lost the free camera");
            try {checkChangedKeys();} catch(AssertionError failure) {controlFailures.add(failure.getMessage());}
            snapshot(game,"sculpture-editor-animation.png");
            screen.cameraState().position=game.field_71439_g.func_213303_ch().func_72441_c(1.3,1,0);
            screen.cameraState().yaw=90;screen.cameraState().pitch=0;
            verticalStart=screen.cameraState().position.field_72448_b;screen.func_231046_a_(GLFW.GLFW_KEY_Q,0,0);
            phase=4;ticks=0;phaseFrame=frames;return false;
        }
        if(phase==4&&frames-phaseFrame>=3) {
            screen.func_223281_a_(GLFW.GLFW_KEY_Q,0,0);
            require(screen.cameraState().position.field_72448_b<verticalStart-.05,"Q did not move the free camera down");
            require(SculptureEditor.alpha(game.field_71439_g)>.1&&SculptureEditor.alpha(game.field_71439_g)<.9,"Near player did not become partially transparent");
            snapshot(game,"sculpture-editor-fade.png");
            screen.cameraState().position=initialEye.func_72441_c(10000,10000,10000);screen.advance();
            require(screen.cameraState().position.func_72438_d(game.field_71439_g.func_174824_e(1))<=game.field_71474_y.field_151451_c*16+.001,"Editor escaped the configured render distance");
            game.func_147108_a(null);
            require(game.field_71474_y.field_74335_Z==originalGuiScale,"Editor did not restore the original GUI scale");
            require(tile.material(new SculptureSquare(net.minecraft.util.Direction.UP,0,0))==null,"Cancel retained bucket preview materials");
            require(game.func_175606_aa()==previous,"Closing editor did not restore the prior camera");
            require(tile.transform().write().equals(original.write()),"Cancel retained the preview geometry");
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(LISTENER);
            game.field_71441_e.func_180501_a(pos,net.minecraft.block.Blocks.field_150350_a.func_176223_P(),2);
            require(controlFailures.isEmpty(),controlFailures.toString());
            System.out.println("SCULPTURE_EDITOR_GAME_PASS current-view entry, real player body, combined toolbar tools, typed preview, projected gizmo drag, bounded flight, transparent equipment, cancel restoration");
            return true;
        }
        return false;
    }
    private static void checkGizmoLabels()throws Exception {
        Method owners=SculptureScreen.class.getDeclaredMethod("gizmoLabelOwners");owners.setAccessible(true);
        int[] labels=(int[])owners.invoke(screen);
        require(labels.length==3,"Gizmo labels were not limited to one X/Y/Z set");
        for(int owner:labels) require(owner==SculptureTransform.SIZE,"Combined gizmos did not label the outermost handles");
        screen.cameraState().toggle(SculptureTransform.SIZE);
        try {for(int owner:(int[])owners.invoke(screen)) require(owner==SculptureTransform.POSITION,"Position labels did not return when scale was hidden");}
        finally {screen.cameraState().toggle(SculptureTransform.SIZE);}
    }
    private static void checkBucket(Minecraft game)throws Exception {
        net.minecraft.item.ItemStack old=game.field_71439_g.field_71071_by.func_70301_a(9);
        game.field_71439_g.field_71071_by.func_70299_a(9,new net.minecraft.item.ItemStack(net.minecraft.block.Blocks.field_150348_b));
        Field bucket=SculptureScreen.class.getDeclaredField("bucketButton");bucket.setAccessible(true);
        net.minecraft.client.gui.widget.button.Button button=(net.minecraft.client.gui.widget.button.Button)bucket.get(screen);
        screen.func_231044_a_(button.field_230690_l_+3,button.field_230691_m_+3,0);
        screen.func_231048_c_(button.field_230690_l_+3,button.field_230691_m_+3,0);
        Field picking=SculptureScreen.class.getDeclaredField("pickingMaterial");picking.setAccessible(true);
        require(picking.getBoolean(screen),"Bucket did not request an inventory material first");
        Method ix=SculptureScreen.class.getDeclaredMethod("inventoryX"),iy=SculptureScreen.class.getDeclaredMethod("inventoryY");ix.setAccessible(true);iy.setAccessible(true);
        screen.func_231044_a_((Integer)ix.invoke(screen)+4,(Integer)iy.invoke(screen)+4,0);
        screen.func_231048_c_((Integer)ix.invoke(screen)+4,(Integer)iy.invoke(screen)+4,0);
        require(!picking.getBoolean(screen),"Inventory block selection did not enable painting");
        screen.func_230430_a_(new com.mojang.blaze3d.matrix.MatrixStack(),0,0,0);
        Field fill=SculptureScreen.class.getDeclaredField("fillButton");fill.setAccessible(true);
        Field fillMode=SculptureScreen.class.getDeclaredField("fillMode");fillMode.setAccessible(true);
        net.minecraft.client.gui.widget.button.Button modes=(net.minecraft.client.gui.widget.button.Button)fill.get(screen);
        for(int expected=1;expected<=4;expected++) {
            screen.func_231044_a_(modes.field_230690_l_+5,modes.field_230691_m_+5,0);
            screen.func_231048_c_(modes.field_230690_l_+5,modes.field_230691_m_+5,0);
            require(fillMode.getInt(screen)==expected%4,"Fill-mode button did not cycle to mode "+expected%4);
        }
        Field material=SculptureScreen.class.getDeclaredField("materialButton");material.setAccessible(true);
        net.minecraft.client.gui.widget.button.Button change=(net.minecraft.client.gui.widget.button.Button)material.get(screen);
        screen.func_231044_a_(change.field_230690_l_+5,change.field_230691_m_+5,0);
        screen.func_231048_c_(change.field_230690_l_+5,change.field_230691_m_+5,0);
        require(picking.getBoolean(screen),"Material button did not reopen inventory selection");
        screen.func_231046_a_(GLFW.GLFW_KEY_ESCAPE,0,0);
        // Render matrices belong to the preceding frame. Project the current center through those same matrices.
        Method center=SculptureScreen.class.getDeclaredMethod("center");center.setAccessible(true);
        Method projection=SculptureScreen.class.getDeclaredMethod("projection",Vector3d.class);projection.setAccessible(true);
        Vector3d projected=(Vector3d)projection.invoke(screen,center.invoke(screen));
        // Restore the rendered camera position so the exact mouse ray uses a consistent view.
        Field rendered=SculptureScreen.class.getDeclaredField("renderedCamera");rendered.setAccessible(true);
        Vector3d position=screen.cameraState().position;
        screen.cameraState().position=(Vector3d)rendered.get(screen);
        screen.func_231044_a_(projected.field_72450_a,projected.field_72448_b,0);
        screen.func_231048_c_(projected.field_72450_a,projected.field_72448_b,0);
        screen.cameraState().position=position;
        Field fills=SculptureScreen.class.getDeclaredField("fills");fills.setAccessible(true);
        require(((java.util.List<?>)fills.get(screen)).size()==1,"Viewport bucket click did not fill a face");
        screen.func_231044_a_(button.field_230690_l_+3,button.field_230691_m_+3,0);
        screen.func_231048_c_(button.field_230690_l_+3,button.field_230691_m_+3,0);
        game.field_71439_g.field_71071_by.func_70299_a(9,old);
    }
    private static void checkChangedKeys() throws Exception {
        Field time=SculptureScreen.class.getDeclaredField("timeField");time.setAccessible(true);
        ((TextFieldWidget)time.get(screen)).func_146180_a("2");
        Field fields=SculptureScreen.class.getDeclaredField("fields");fields.setAccessible(true);
        ((TextFieldWidget[][])fields.get(screen))[SculptureTransform.ROTATION][0].func_146180_a("30");
        Field capture=SculptureScreen.class.getDeclaredField("capture");capture.setAccessible(true);
        net.minecraft.client.gui.widget.button.Button button=(net.minecraft.client.gui.widget.button.Button)capture.get(screen);
        screen.func_231044_a_(button.field_230690_l_+3,button.field_230691_m_+3,0);
        screen.func_231048_c_(button.field_230690_l_+3,button.field_230691_m_+3,0);
        Field clip=SculptureScreen.class.getDeclaredField("animation");clip.setAccessible(true);
        SculptureAnimation animation=(SculptureAnimation)clip.get(screen);
        require(animation.hasKey(40,SculptureTransform.ROTATION),"Add Key missed the modified rotation");
        for(int track:new int[]{SculptureTransform.SIZE,SculptureTransform.POSITION,SculptureTransform.PIVOT})
            require(!animation.hasKey(40,track),"Add Key captured unchanged track "+track);
        ((TextFieldWidget)time.get(screen)).func_146180_a("3");
        screen.func_231044_a_(button.field_230690_l_+3,button.field_230691_m_+3,0);
        screen.func_231048_c_(button.field_230690_l_+3,button.field_230691_m_+3,0);
        require(!((SculptureAnimation)clip.get(screen)).hasKey(60,SculptureAnimation.ALL_TRACKS),"Add Key created keys without edits");
        ((TextFieldWidget[][])fields.get(screen))[SculptureTransform.SIZE][0].func_146180_a("96");
        screen.func_231044_a_(button.field_230690_l_+3,button.field_230691_m_+3,0);
        screen.func_231048_c_(button.field_230690_l_+3,button.field_230691_m_+3,0);
        animation=(SculptureAnimation)clip.get(screen);
        require(animation.hasKey(60,SculptureTransform.SIZE)&&!animation.hasKey(60,SculptureTransform.ROTATION),"Size-only edit keyed unrelated rotation");
        ((TextFieldWidget[][])fields.get(screen))[SculptureTransform.ROTATION][0].func_146180_a("45");
        screen.func_231044_a_(button.field_230690_l_+3,button.field_230691_m_+3,0);
        screen.func_231048_c_(button.field_230690_l_+3,button.field_230691_m_+3,0);
        animation=(SculptureAnimation)clip.get(screen);
        require(animation.hasKey(60,SculptureTransform.SIZE)&&animation.hasKey(60,SculptureTransform.ROTATION)
            &&animation.sample(60).component(SculptureTransform.SIZE,0)==96,"Capture overwrote another track at the same time");
    }
    private static void checkToolPixels(Minecraft game)throws Exception {
        Field height=SculptureScreen.class.getDeclaredField("toolHeight");height.setAccessible(true);
        net.minecraft.client.shader.Framebuffer frame=game.func_147110_a();
        try(net.minecraft.client.renderer.texture.NativeImage image=net.minecraft.util.ScreenShotHelper.func_198052_a(frame.field_147621_c,frame.field_147618_d,frame)) {
            int x=(int)(34.5*image.func_195702_a()/screen.field_230708_k_);
            int top=(int)(32.5*image.func_195714_b()/screen.field_230709_l_);
            int bottom=(int)((30+height.getInt(screen)-2.5)*image.func_195714_b()/screen.field_230709_l_);
            require(image.func_195709_a(x,top)==image.func_195709_a(x,bottom),"Transform toggle leaks widget atlas pixels along its bottom");
            Field step=SculptureScreen.class.getDeclaredField("toolStep");step.setAccessible(true);
            int bucketY=30+4*step.getInt(screen);
            int bucketTop=(int)((bucketY+2.5)*image.func_195714_b()/screen.field_230709_l_);
            int bucketBottom=(int)((bucketY+height.getInt(screen)-2.5)*image.func_195714_b()/screen.field_230709_l_);
            require(image.func_195709_a(x,bucketTop)==image.func_195709_a(x,bucketBottom),"Bucket toggle leaks widget atlas pixels along its bottom");
        }
    }
    private static void checkFadeDepth(Minecraft game) {
        final RenderType[] selected={null};
        final com.mojang.blaze3d.vertex.IVertexBuilder[] sink={null};
        sink[0]=(com.mojang.blaze3d.vertex.IVertexBuilder)Proxy.newProxyInstance(SculptureEditorGameProbe.class.getClassLoader(),new Class[]{com.mojang.blaze3d.vertex.IVertexBuilder.class},(o,m,a)->m.getReturnType()==void.class?null:sink[0]);
        EditorFadeBuffer fade=new EditorFadeBuffer(type->{selected[0]=type;return sink[0];},.5f);
        fade.getBuffer(RenderType.func_228638_b_(new ResourceLocation("minecraft:textures/entity/steve.png")));
        net.minecraft.client.shader.Framebuffer frame=new net.minecraft.client.shader.Framebuffer(32,32,true,false);
        int matrixMode=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL11.GL_MATRIX_MODE);
        int program=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL20.GL_CURRENT_PROGRAM);
        org.lwjgl.opengl.GL11.glPushAttrib(org.lwjgl.opengl.GL11.GL_ALL_ATTRIB_BITS);
        org.lwjgl.opengl.GL11.glMatrixMode(org.lwjgl.opengl.GL11.GL_PROJECTION);org.lwjgl.opengl.GL11.glPushMatrix();org.lwjgl.opengl.GL11.glLoadIdentity();
        org.lwjgl.opengl.GL11.glMatrixMode(org.lwjgl.opengl.GL11.GL_MODELVIEW);org.lwjgl.opengl.GL11.glPushMatrix();org.lwjgl.opengl.GL11.glLoadIdentity();
        try {
            frame.func_147610_a(true);org.lwjgl.opengl.GL20.glUseProgram(0);
            org.lwjgl.opengl.GL11.glDepthMask(true);org.lwjgl.opengl.GL11.glClearDepth(1);org.lwjgl.opengl.GL11.glClear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT);
            selected[0].func_228547_a_();
            try {depthQuad(-.5);} finally {selected[0].func_228549_b_();}
            org.lwjgl.opengl.GL11.glDepthMask(true);depthQuad(.5);
            java.nio.FloatBuffer depths=org.lwjgl.BufferUtils.createFloatBuffer(32*32);
            org.lwjgl.opengl.GL11.glReadPixels(0,0,32,32,org.lwjgl.opengl.GL11.GL_DEPTH_COMPONENT,org.lwjgl.opengl.GL11.GL_FLOAT,depths);
            int near=0;for(int i=0;i<32*32;i++) if(depths.get(i)<.5) near++;
            require(near>256&&near<768,"Faded player lost depth ordering: visible foreground samples="+near);
            org.lwjgl.opengl.GL11.glClear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT);
            org.lwjgl.opengl.GL11.glDepthMask(true);depthQuad(-.8);
            selected[0].func_228547_a_();
            try {depthQuad(-.5);} finally {selected[0].func_228549_b_();}
            depths.clear();org.lwjgl.opengl.GL11.glReadPixels(0,0,32,32,org.lwjgl.opengl.GL11.GL_DEPTH_COMPONENT,org.lwjgl.opengl.GL11.GL_FLOAT,depths);
            for(int i=0;i<32*32;i++) require(depths.get(i)<.15,"Faded player appeared through foreground geometry");
            require(!org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_POLYGON_STIPPLE),"Avatar fade leaked into subsequent world draws");
        } finally {
            org.lwjgl.opengl.GL11.glMatrixMode(org.lwjgl.opengl.GL11.GL_MODELVIEW);org.lwjgl.opengl.GL11.glPopMatrix();
            org.lwjgl.opengl.GL11.glMatrixMode(org.lwjgl.opengl.GL11.GL_PROJECTION);org.lwjgl.opengl.GL11.glPopMatrix();
            org.lwjgl.opengl.GL11.glMatrixMode(matrixMode);org.lwjgl.opengl.GL11.glPopAttrib();org.lwjgl.opengl.GL20.glUseProgram(program);
            frame.func_147608_a();game.func_147110_a().func_147610_a(true);
        }
    }
    private static void depthQuad(double z) {
        org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_DEPTH_TEST);org.lwjgl.opengl.GL11.glDepthFunc(org.lwjgl.opengl.GL11.GL_LEQUAL);
        org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_ALPHA_TEST);org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_CULL_FACE);
        org.lwjgl.opengl.GL11.glBegin(org.lwjgl.opengl.GL11.GL_QUADS);
        org.lwjgl.opengl.GL11.glVertex3d(-1,-1,z);org.lwjgl.opengl.GL11.glVertex3d(1,-1,z);org.lwjgl.opengl.GL11.glVertex3d(1,1,z);org.lwjgl.opengl.GL11.glVertex3d(-1,1,z);
        org.lwjgl.opengl.GL11.glEnd();
    }
    private static void checkFadeBatches() {
        RenderType[] sources={
            RenderType.func_228638_b_(new ResourceLocation("minecraft:textures/entity/steve.png")),
            RenderType.func_239272_l_(new ResourceLocation("minecraft:textures/misc/shadow.png")),
            RenderType.func_228638_b_(net.minecraft.client.renderer.texture.AtlasTexture.field_110575_b),
            SculptureAxisLayer.TYPE,
            RenderType.func_228658_l_(new ResourceLocation("minecraft:textures/font/ascii.png"))
        };
        java.util.Map<RenderType,net.minecraft.client.renderer.BufferBuilder> batches=new java.util.HashMap<>();
        final RenderType[] selected={null};
        EditorFadeBuffer collect=new EditorFadeBuffer(type->{selected[0]=type;return null;},.5f);
        for(RenderType source:sources) {
            collect.getBuffer(source);
            batches.put(selected[0],new net.minecraft.client.renderer.BufferBuilder(256));
        }
        class Buffers extends net.minecraft.client.renderer.IRenderTypeBuffer.Impl {
            Buffers() {super(new net.minecraft.client.renderer.BufferBuilder(256),batches);}
        }
        EditorFadeBuffer fade=new EditorFadeBuffer(new Buffers(),.5f);
        java.util.Set<com.mojang.blaze3d.vertex.IVertexBuilder> distinct=java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        try {
            for(RenderType source:sources) require(distinct.add(fade.getBuffer(source)),"Faded skin, shadow or held-item texture reused another material's batch");
            require(fade.getBuffer(sources[0])==fade.getBuffer(sources[0]),"Repeated material requests lost their shared batch");
        } finally {
            for(net.minecraft.client.renderer.BufferBuilder buffer:batches.values()) if(buffer.func_227834_j_()) buffer.func_178977_d();
        }
    }
    private static void checkFadeBuffer() {
        final int[] alpha={-1};final RenderType[] selected={null};
        final com.mojang.blaze3d.vertex.IVertexBuilder[] vertex={null};
        vertex[0]=(com.mojang.blaze3d.vertex.IVertexBuilder)Proxy.newProxyInstance(SculptureEditorGameProbe.class.getClassLoader(),new Class[]{com.mojang.blaze3d.vertex.IVertexBuilder.class},(o,m,a)->{
            if(m.getName().equals("func_225586_a_")) alpha[0]=(Integer)a[3];
            return m.getReturnType()==void.class?null:vertex[0];
        });
        EditorFadeBuffer fade=new EditorFadeBuffer(type->{selected[0]=type;return vertex[0];},.5f);
        for(String texture:new String[]{"minecraft:textures/entity/steve.png","minecraft:textures/models/armor/iron_layer_1.png","minecraft:textures/misc/shadow.png","minecraft:textures/atlas/blocks.png"}) {
            fade.getBuffer(RenderType.func_228638_b_(new ResourceLocation(texture))).func_225586_a_(255,255,255,255);
            require(alpha[0]==255,"Coverage fade changed the material alpha: "+alpha[0]);
            selected[0].func_228547_a_();
            try {
                com.mojang.blaze3d.systems.RenderSystem.activeTexture(org.lwjgl.opengl.GL13.GL_TEXTURE0);
                int bound=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL11.GL_TEXTURE_BINDING_2D);
                int expected=Minecraft.func_71410_x().func_110434_K().func_229267_b_(new ResourceLocation(texture)).func_110552_b();
                require(bound==expected,"Faded material bound another texture: "+texture);
                require(org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_POLYGON_STIPPLE),"Avatar render state did not enable coverage fading");
                require(org.lwjgl.opengl.GL11.glGetBoolean(org.lwjgl.opengl.GL11.GL_DEPTH_WRITEMASK),"Coverage fade removed the material depth mask");
            } finally {selected[0].func_228549_b_();}
        }
        fade.getBuffer(SculptureAxisLayer.TYPE);
        selected[0].func_228547_a_();
        try {require(!org.lwjgl.opengl.GL11.glIsEnabled(2896),"Player fade re-enabled shading on the item axes");}
        finally {selected[0].func_228549_b_();}
    }
    private static void checkFontFade() {
        net.minecraft.client.renderer.BufferBuilder geometry=new net.minecraft.client.renderer.BufferBuilder(256);
        EditorFadeBuffer fade=new EditorFadeBuffer(type->{geometry.func_181668_a(type.func_228664_q_(),type.func_228663_p_());return geometry;},.5f);
        com.mojang.blaze3d.vertex.IVertexBuilder vertex=fade.getBuffer(RenderType.func_228658_l_(new ResourceLocation("minecraft:textures/font/ascii.png")));
        for(int i=0;i<4;i++) vertex.func_225582_a_(i%2,i/2,0).func_225586_a_(255,255,255,255).func_225583_a_(0,0).func_225587_b_(240,240).func_181675_d();
        geometry.func_178977_d();
    }
    private static void snapshot(Minecraft game,String name)throws Exception {
        net.minecraft.client.shader.Framebuffer frame=game.func_147110_a();
        try(net.minecraft.client.renderer.texture.NativeImage image=net.minecraft.util.ScreenShotHelper.func_198052_a(frame.field_147621_c,frame.field_147618_d,frame)) {image.func_209270_a(Paths.get(name));}
    }
    private static void require(boolean ok,String why){if(!ok)throw new AssertionError(why);}
}
