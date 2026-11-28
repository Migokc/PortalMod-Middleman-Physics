package dev.sableprops;
import java.lang.reflect.*;
import net.minecraft.client.Minecraft;
import net.minecraft.block.Blocks;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.*;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraftforge.registries.ForgeRegistries;
import net.mcreator.portalmodmod.block.*;
import dev.sableprops.client.DecorationBeamMask;
/** Exercise native light classes with live mixins, away from the world origin. */
final class DecorationLightGameProbe {
 static void check(Minecraft mc)throws Exception{
  net.minecraft.world.World world=mc.field_71441_e;
  BlockPos pos=mc.field_71439_g.func_233580_cy_().func_177982_a(12,25,0);
  for(int x=-2;x<=2;x++)for(int y=-2;y<=9;y++)for(int z=-2;z<=2;z++)world.func_180501_a(pos.func_177982_a(x,y,z),Blocks.field_150350_a.func_176223_P(),2);
  world.func_180501_a(pos,ForgeRegistries.BLOCKS.getValue(new ResourceLocation("sableprops:sculpture")).func_176223_P(),2);
  Sculpture.Tile tile=(Sculpture.Tile)world.func_175625_s(pos);
  SculptureTransform transform=SculptureTransform.DEFAULT.with(SculptureTransform.SIZE,1,1).with(SculptureTransform.ROTATION,2,27);
  tile.setAnimation(transform,null);tile.lights(true);DecorationLights.flush(null);
  try{
   Vector3d center=tile.frame().hull().center,from=center.func_72441_c(0,6,0),to=center.func_72441_c(0,-2,0);
   BeamGeometry.Hit exact=DecorationLights.trace(world,from,to);
   require(exact!=null,"Thin rotated face missing");
   BlockPos emitter=pos.func_177982_a(0,8,0);Vector3d offset=Vector3d.func_237491_b_(emitter);
   BlockRayTraceResult hit=LightConeGeometry.firstStop(world,emitter,from.func_178788_d(offset),to.func_178788_d(offset));
   require(hit!=null&&hit.func_216347_e().func_72438_d(exact.point)<1e-6,"Native cone lost true face intersection");
   require(DecorationLights.scene(mc.func_71401_C().func_241755_D_(),tile.getRenderBoundingBox().func_186662_g(2)).empty(),"Client geometry leaked into server world");
   LightShaftSettings settings=new LightShaftSettings();settings.width=settings.depth=20;settings.reachFloor=false;settings.length=16;
   LightShaftGeometry geometry=new LightShaftGeometry(Direction.DOWN,settings);
   LightShaftGeometry.Reach reach=geometry.reach(world,emitter,settings);
   Class<?> maskClass=Class.forName("net.mcreator.portalmodmod.client.renderer.LightShaftFrameShadow");
   Method make=maskClass.getDeclaredMethod("of",net.minecraft.world.IBlockReader.class,BlockPos.class,LightShaftSettings.class,LightShaftGeometry.class,LightShaftGeometry.Reach.class);make.setAccessible(true);
   Object nativeMask=make.invoke(null,world,emitter,settings,geometry,reach);
   require(nativeMask instanceof DecorationBeamMask.Mask,"Native fine mask hook missing");
   DecorationBeamMask.Mask mask=(DecorationBeamMask.Mask)nativeMask;Method normal=maskClass.getDeclaredMethod("hitNormal",int.class);normal.setAccessible(true);
   int hits=0,misses=0;Vector3d origin=offset.func_178787_e(geometry.origin);
   for(int a=0;a<mask.sableprops$columnsA();a++)for(int b=0;b<mask.sableprops$columnsB();b++){
    double u=(mask.sableprops$edgeA(a)+mask.sableprops$edgeA(a+1))*.5,v=(mask.sableprops$edgeB(b)+mask.sableprops$edgeB(b+1))*.5;
    Vector3d start=origin.func_178787_e(geometry.across.func_186678_a(u)).func_178787_e(geometry.along.func_186678_a(v));
    BeamGeometry.Hit expected=DecorationLights.trace(world,start,start.func_178787_e(geometry.axis.func_186678_a(16)));
    int index=a*mask.sableprops$columnsB()+b;float depth=mask.sableprops$depth(index);
    if(expected==null){misses++;}
    else{require(Math.abs(depth-16*expected.fraction)<1e-5,"Shadow depth not on true face");require(((Vector3d)normal.invoke(nativeMask,index)).func_72430_b(expected.normal)>.999999,"Shadow normal snapped to block grid");hits++;}
   }require(hits>0&&misses>0,"Incomplete fine mask fixture");
   // Native render meshes must clip volume rays too; instantiation validates all renderer mixin shadows.
   Class<?> meshClass=Class.forName("net.mcreator.portalmodmod.client.renderer.LightShaftRenderer$Mesh");
   require(java.util.Arrays.stream(meshClass.getDeclaredMethods()).anyMatch(m->m.getName().contains("exactDepth")),"Volume clipping hook missing");
   world.func_180501_a(emitter,ForgeRegistries.BLOCKS.getValue(new ResourceLocation("portalmod_mod:light_shaft")).func_176223_P(),2);
   LightShaftTileEntity source=(LightShaftTileEntity)world.func_175625_s(emitter);source.preview(settings);
   Method makeMesh=meshClass.getDeclaredMethod("of",LightShaftTileEntity.class,float.class);makeMesh.setAccessible(true);
   Object rendered=makeMesh.invoke(null,source,0f);
   Field pools=meshClass.getDeclaredField("pools");pools.setAccessible(true);
   require(pools.getInt(rendered)>0,"Native renderer rejected the sloped projected light patch");
   java.util.List<String> lightingFailures=new java.util.ArrayList<>();
   require(makeMesh.invoke(null,source,0f)==rendered,"Static light rebuilt its cached native mesh");
   DecorationLights.sync(tile);DecorationLights.flush(null);
   require(source.renderCache==rendered,"Unchanged receiver invalidated cached native light mesh");
   dev.sableprops.client.BeamReceiverGameProbe.measure(tile,8);
   dev.sableprops.client.BeamReceiverGameProbe.Stats enabled=dev.sableprops.client.BeamReceiverGameProbe.measure(tile,144);
   tile.lights(false);DecorationLights.flush(null);
   dev.sableprops.client.BeamReceiverGameProbe.measure(tile,8);
   dev.sableprops.client.BeamReceiverGameProbe.Stats disabled=dev.sableprops.client.BeamReceiverGameProbe.measure(tile,144);
   System.out.println("BEAM_BASE_RENDER sculpture repeats=144 onVertices="+enabled.vertices+" offVertices="+disabled.vertices+" onMs="+enabled.nanos/1e6+" offMs="+disabled.nanos/1e6);
   if(enabled.vertices!=disabled.vertices)lightingFailures.add("Raycast duplicates base Sculpture geometry each frame: on="+enabled.vertices+" off="+disabled.vertices);
   tile.lights(true);DecorationLights.flush(null);
   Field points=meshClass.getDeclaredField("poolPoints");points.setAccessible(true);float[] vertices=(float[])points.get(rendered);int outside=0;
   for(int i=0;i<pools.getInt(rendered)*12;i+=3){
    Vector3d delta=offset.func_72441_c(vertices[i],vertices[i+1],vertices[i+2]).func_178788_d(tile.frame().center);
    Vector3d local=new Vector3d(delta.func_72430_b(tile.frame().hull().axes[3]),delta.func_72430_b(tile.frame().hull().axes[4]),delta.func_72430_b(tile.frame().hull().axes[5]));
    if(!tile.frame().localBox.func_186662_g(.0001).func_72318_a(local))outside++;
   }
   if(outside>0)lightingFailures.add("Shaft light spills beyond rotated geometry: vertices="+outside);
   double topArea=0;
   for(int q=0;q<pools.getInt(rendered);q++){
    Vector3d[] local=new Vector3d[4];boolean top=true;
    for(int c=0;c<4;c++){int i=q*12+c*3;Vector3d d=offset.func_72441_c(vertices[i],vertices[i+1],vertices[i+2]).func_178788_d(tile.frame().center);
     local[c]=new Vector3d(d.func_72430_b(tile.frame().hull().axes[3]),d.func_72430_b(tile.frame().hull().axes[4]),d.func_72430_b(tile.frame().hull().axes[5]));
     top&=Math.abs(local[c].field_72448_b-tile.frame().localBox.field_72337_e)<.0001;}
    if(top)topArea+=area(local[0],local[1],local[2])+area(local[0],local[2],local[3]);
   }
   if(Math.abs(topArea-1)>.001)lightingFailures.add("Rotated face has gaps/overlap at pixel boundaries: area="+topArea);
   tile.lights(false);DecorationLights.flush(null);
   long disabledWithBeam=dev.sableprops.client.BeamReceiverGameProbe.capture(tile);
   world.func_180501_a(emitter,Blocks.field_150350_a.func_176223_P(),2);
   long disabledWithoutBeam=dev.sableprops.client.BeamReceiverGameProbe.capture(tile);
   if(disabledWithBeam!=disabledWithoutBeam)lightingFailures.add("Raycast Off still receives shaft illumination/tessellation");
   tile.lights(true);DecorationLights.flush(null);
   LightConeGeometry cone=new LightConeGeometry(new Vector3d(.5,.5,.5),new Vector3d(0,-1,0),60,16);
   Class<?> coneMesh=Class.forName("net.mcreator.portalmodmod.client.renderer.LightConeRenderer$Mesh");
   Method buildCone=coneMesh.getDeclaredMethod("build",net.minecraft.world.World.class,BlockPos.class,LightConeGeometry.class,int.class);buildCone.setAccessible(true);
   Object coneRendered=buildCone.invoke(null,world,emitter,cone,123);
   Field coneQuads=coneMesh.getDeclaredField("quads");coneQuads.setAccessible(true);
   if(coneQuads.getInt(coneRendered)==0)lightingFailures.add("Cone emits no light patches on rotated Sculpture");
   Field late=coneMesh.getDeclaredField("quadLate");late.setAccessible(true);boolean[] phases=(boolean[])late.get(coneRendered);
   for(int q=0;q<coneQuads.getInt(coneRendered);q++)if(!phases[q]){lightingFailures.add("Sculpture cone patch is in the terrain phase");break;}
   require(lightingFailures.isEmpty(),lightingFailures.toString());
   world.func_180501_a(emitter,ForgeRegistries.BLOCKS.getValue(new ResourceLocation("portalmod_mod:light_shaft")).func_176223_P(),2);
   source=(LightShaftTileEntity)world.func_175625_s(emitter);source.preview(settings);
   Method depthAt=meshClass.getDeclaredMethod("shadowAt",double.class,double.class);depthAt.setAccessible(true);
   Vector3d rayStart=offset.func_178787_e(source.geometry().origin);
   BeamGeometry.Hit clip=DecorationLights.trace(world,rayStart,rayStart.func_178787_e(source.geometry().axis.func_186678_a(64)));
   require(clip!=null&&Math.abs((Double)depthAt.invoke(rendered,0d,0d)-clip.fraction*64-.002)<1e-5,"Volume not clipped at exact surface");
   source.renderCache=rendered;tile.setAnimation(transform.with(SculptureTransform.POSITION,1,1),null);DecorationLights.flush(null);
   require(source.renderCache==null,"Moving surface retained stale native mesh");
   world.func_180501_a(emitter,Blocks.field_150350_a.func_176223_P(),2);
   tile.lights(false);DecorationLights.flush(null);require(DecorationLights.trace(world,from,to)==null,"Disabling Lights left occlusion behind");
   tile.lights(true);DecorationLights.flush(null);tile.ghost(true);DecorationLights.flush(null);require(DecorationLights.trace(world,from,to)==null,"Ghost still blocks beam");
   tile.ghost(false);tile.setAnimation(transform.with(SculptureTransform.POSITION,0,32),null);DecorationLights.flush(null);
   require(DecorationLights.trace(world,from,to)==null,"Animation left stale geometry");
   // Isolate this receiver: the earlier Sculpture is still inside the wide cone.
   tile.lights(false);DecorationLights.flush(null);
   require(DecorationLights.scene(world,cone.region(emitter)).empty(),"Earlier Sculpture fixture still intercepts the piston cone");
   // Real piston renderer: both receiving and occlusion obey its own saved toggle.
   BlockPos pistonPos=pos.func_177982_a(0,2,0);
   world.func_180501_a(pistonPos,ForgeRegistries.BLOCKS.getValue(new ResourceLocation("sableprops:hydraulic_piston")).func_176223_P(),2);
   HydraulicPiston.Tile piston=(HydraulicPiston.Tile)world.func_175625_s(pistonPos);
   try{
    Method mount=HydraulicPiston.Tile.class.getDeclaredMethod("mount",PistonAnchor.class,PistonAnchor.class);mount.setAccessible(true);
    mount.invoke(piston,new PistonAnchor(pistonPos,Direction.UP,new Vector3d(.5,0,.5),false),new PistonAnchor(pistonPos,Direction.DOWN,new Vector3d(1.5,2,.5),false));
    world.func_180501_a(emitter,ForgeRegistries.BLOCKS.getValue(new ResourceLocation("portalmod_mod:light_shaft")).func_176223_P(),2);
    LightShaftTileEntity shaft=(LightShaftTileEntity)world.func_175625_s(emitter);shaft.preview(settings);
    piston.lights(false);DecorationLights.flush(null);
    long off=dev.sableprops.client.BeamReceiverGameProbe.capture(piston);
    dev.sableprops.client.BeamReceiverGameProbe.Stats pistonOff=dev.sableprops.client.BeamReceiverGameProbe.measure(piston,1);
    piston.lights(true);DecorationLights.flush(null);
    dev.sableprops.client.BeamReceiverGameProbe.Stats pistonOn=dev.sableprops.client.BeamReceiverGameProbe.measure(piston,1);
    Object staticPistonLight=makeMesh.invoke(null,shaft,0f);
    piston.func_73660_a();DecorationLights.flush(null);
    require(shaft.renderCache==staticPistonLight,"Stationary piston invalidates native lighting cache every tick");
    require(pistonOff.vertices==pistonOn.vertices,"Raycast duplicates base piston geometry each frame: on="+pistonOn.vertices+" off="+pistonOff.vertices);
    System.out.println("BEAM_BASE_RENDER piston onVertices="+pistonOn.vertices+" offVertices="+pistonOff.vertices);
    piston.lights(false);DecorationLights.flush(null);
    world.func_180501_a(emitter,Blocks.field_150350_a.func_176223_P(),2);
    require(off==dev.sableprops.client.BeamReceiverGameProbe.capture(piston),"Piston Raycast Off still receives beam lighting");
    require(DecorationLights.scene(world,piston.getRenderBoundingBox()).empty(),"Piston Off left raycast geometry behind");
    piston.lights(true);DecorationLights.flush(null);
    Object pistonCone=buildCone.invoke(null,world,emitter,cone,124);
    require(coneQuads.getInt(pistonCone)>0,"Cone emits no light on diagonal piston");
    phases=(boolean[])late.get(pistonCone);for(int q=0;q<coneQuads.getInt(pistonCone);q++)require(phases[q],"Piston cone patch is in the terrain phase");
    piston.lights(false);DecorationLights.flush(null);
    require(coneQuads.getInt(buildCone.invoke(null,world,emitter,cone,125))==0,"Disabled piston still receives native cone patches");
   }finally{DecorationLights.unregister(piston);world.func_180501_a(pistonPos,Blocks.field_150350_a.func_176223_P(),2);world.func_180501_a(emitter,Blocks.field_150350_a.func_176223_P(),2);}
   System.out.println("BEAM_GAME_PASS exactDepths="+hits+" emptyPixels="+misses+" faceArea="+topArea);
  }finally{DecorationLights.unregister(tile);world.func_180501_a(pos,Blocks.field_150350_a.func_176223_P(),2);}
 }
 private static double area(Vector3d a,Vector3d b,Vector3d c){return Math.abs((b.field_72450_a-a.field_72450_a)*(c.field_72449_c-a.field_72449_c)-(c.field_72450_a-a.field_72450_a)*(b.field_72449_c-a.field_72449_c))*.5;}
 private static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
