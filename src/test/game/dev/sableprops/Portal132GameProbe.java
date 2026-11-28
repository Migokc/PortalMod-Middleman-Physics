package dev.sableprops;
import com.mojang.authlib.GameProfile;
import java.lang.reflect.*;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.RemoteClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.vector.Vector3d;
import net.portalmod.common.sorted.gel.CRepulsionGelBouncePacket;
public final class Portal132GameProbe {
 private static boolean capturing;
 private static int packets;
 private static void checkSolidShader(Minecraft mc)throws Exception{
  net.minecraft.client.shader.Framebuffer frame=new net.minecraft.client.shader.Framebuffer(32,32,true,false);
  net.portalmod.core.util.PositionTextureVertexRenderer mesh=new net.portalmod.core.util.PositionTextureVertexRenderer(org.lwjgl.opengl.GL11.GL_QUADS);
  boolean depth=org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_DEPTH_TEST),cull=org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_CULL_FACE),stencil=org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_STENCIL_TEST);
  int program=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL20.GL_CURRENT_PROGRAM);
  try{
   frame.func_147604_a(0,0,0,1);frame.func_216493_b(false);frame.func_147610_a(true);
   com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();com.mojang.blaze3d.systems.RenderSystem.disableCull();org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_STENCIL_TEST);
   mesh.reset();mesh.data(out->{
    for(float[] p:new float[][]{{-.75f,-.75f},{.75f,-.75f},{.75f,.75f},{-.75f,.75f}})out.func_225582_a_(p[0],p[1],0).func_225583_a_(0,0).func_181675_d();
   });
   net.minecraft.util.math.vector.Matrix4f identity=net.portalmod.core.math.Mat4.identity().to4f();
   net.portalmod.client.render.Shader shader=net.portalmod.core.init.ShaderInit.PORTAL_SOLID.get();
   shader.bind().setMatrix("model",identity).setMatrix("view",identity).setMatrix("projection",identity).setInt("clipPlaneEnabled",0).setFloat("color",1f,0f,0f,1f);
   mesh.render(shader);
   try(net.minecraft.client.renderer.texture.NativeImage pixels=net.minecraft.util.ScreenShotHelper.func_198052_a(32,32,frame)){
    int color=pixels.func_195709_a(16,16);
    if((color&255)<220||(color>>8&255)>20||(color>>16&255)>20)throw new AssertionError("New solid portal shader/VBO did not draw: "+Integer.toHexString(color));
   }
   System.out.println("PORTAL_132_GPU_PASS modern vertex attributes and solid portal shader");
  }finally{
   org.lwjgl.opengl.GL20.glUseProgram(program);
   if(depth)com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();else com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
   if(cull)com.mojang.blaze3d.systems.RenderSystem.enableCull();else com.mojang.blaze3d.systems.RenderSystem.disableCull();
   if(stencil)org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_STENCIL_TEST);
   java.lang.reflect.Field buffer=mesh.getClass().getDeclaredField("vb");buffer.setAccessible(true);Object value=buffer.get(mesh);if(value!=null)((AutoCloseable)value).close();
   mc.func_147110_a().func_147610_a(true);frame.func_147608_a();
  }
 }
 public static boolean intercept(Object packet){if(capturing&&(packet instanceof CRepulsionGelBouncePacket||packet instanceof net.portalmod.common.sorted.gel.CPropulsionGelBoostTickPacket)){packets++;return true;}return false;}
 static void check(Minecraft mc)throws Exception{
  String version=net.minecraftforge.fml.ModList.get().getModContainerById("portalmod").get().getModInfo().getVersion().toString();
  if(!version.equals("1.3.2"))throw new AssertionError("Wrong core loaded: "+version);
  for(String type:new String[]{"net.portalmod.common.sorted.portal.PortalRenderer","net.portalmod.common.sorted.portalgun.PortalGunClient","net.portalmod.common.sorted.portalgun.PortalGunCrosshairRenderer","net.portalmod.common.sorted.portalgun.skins.ColorPickerWidget","net.portalmod.common.sorted.portalgun.skins.SkinSelectorScreen"})Class.forName(type);
  checkSolidShader(mc);
  Class<?> contact=Class.forName("dev.sableprops.PanelMotion$GelContact");
  Constructor<?> make=contact.getDeclaredConstructor(Vector3d.class,Vector3d.class);make.setAccessible(true);
  Method bounce=PanelMotion.class.getDeclaredMethod("bounceUp",Entity.class,net.portalmod.common.sorted.gel.IGelAffected.class,contact,double.class,Vector3d.class,boolean.class);bounce.setAccessible(true);
  Object surface=make.newInstance(new Vector3d(0,1,0),mc.field_71439_g.func_213303_ch());
  RemoteClientPlayerEntity remote=new RemoteClientPlayerEntity(mc.field_71441_e,new GameProfile(UUID.fromString("00000000-0000-0000-0000-000000000077"),"RemoteGelProbe"));
  Vector3d original=mc.field_71439_g.func_213322_ci();
  net.portalmod.common.sorted.gel.IGelAffected local=(net.portalmod.common.sorted.gel.IGelAffected)mc.field_71439_g;
  boolean bounced=local.getBounced(),grounded=mc.field_71439_g.func_233570_aj_();float neutral=local.getLastNeutralHeight(),fall=mc.field_71439_g.field_70143_R;
  try{
   capturing=true;packets=0;
   bounce.invoke(null,remote,(net.portalmod.common.sorted.gel.IGelAffected)remote,surface,0d,Vector3d.field_186680_a,true);
   int remotePackets=packets;packets=0;
   // A remote replica with synced positive gel ticks must keep its speed attributes.
   ((net.portalmod.common.sorted.gel.IGelAffected)remote).setPropulsionTicks(8);
   net.portalmod.common.sorted.gel.PropulsionGelBlock.onPreTick(remote);
   if(packets!=0)throw new AssertionError("Native propulsion sent a remote player's gel packet");
   if(remote.func_110148_a(net.minecraftforge.registries.ForgeRegistries.ATTRIBUTES.getValue(new net.minecraft.util.ResourceLocation("minecraft:generic.movement_speed"))).func_111127_a(UUID.fromString("46ea8b5a-6e03-44d0-b9b3-ed94341b0c51"))==null)
       throw new AssertionError("Remote synced propulsion speed attribute was not maintained");
   packets=0;
   bounce.invoke(null,mc.field_71439_g,(net.portalmod.common.sorted.gel.IGelAffected)mc.field_71439_g,surface,0d,Vector3d.field_186680_a,true);
   int localPackets=packets;
   if(localPackets!=1)throw new AssertionError("Local bounce must send once, actual="+localPackets);
   if(remotePackets!=0)throw new AssertionError("Remote player's Sculpture/panel bounce sent "+remotePackets+" packet(s) as the local player");
   System.out.println("PORTAL_132_PASS core version, new shader/GUI classes, local bounce=1 remote bounce=0");
  }finally{capturing=false;mc.field_71439_g.func_213317_d(original);mc.field_71439_g.func_230245_c_(grounded);mc.field_71439_g.field_70143_R=fall;local.setBounced(bounced);local.setLastNeurtalHeight(neutral);}
 }
}
