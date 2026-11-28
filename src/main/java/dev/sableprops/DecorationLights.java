package dev.sableprops;
import java.util.*;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.*;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
/** World-scoped exact decoration geometry. No synthetic blocks or voxelized surface cells. */
public final class DecorationLights {
 private static final Map<World,Map<TileEntity,Entry>> WORLDS=new IdentityHashMap<>();
 private static final Set<TileEntity> PENDING=Collections.newSetFromMap(new IdentityHashMap<TileEntity,Boolean>());
 private DecorationLights(){}
 static boolean lit(TileEntity t){return t instanceof Sculpture.Tile?((Sculpture.Tile)t).lights()&&!((Sculpture.Tile)t).ghost():t instanceof HydraulicPiston.Tile&&((HydraulicPiston.Tile)t).lights();}
 public static void sync(Sculpture.Tile t){queue(t);}public static void sync(HydraulicPiston.Tile t){queue(t);}public static void sync(HydraulicPiston.Tile t,List<PanelFrame> ignored){queue(t);}
 private static synchronized void queue(TileEntity t){PENDING.add(t);}
 @SubscribeEvent public static void tick(TickEvent.WorldTickEvent e){if(e.phase==TickEvent.Phase.END)flush(e.world);}
 @SubscribeEvent public static void clientTick(TickEvent.ClientTickEvent e){if(e.phase==TickEvent.Phase.END)flush(null);}
 @SubscribeEvent public static synchronized void unload(WorldEvent.Unload e){WORLDS.remove(e.getWorld());PENDING.removeIf(t->t.func_145831_w()==e.getWorld());}
 public static synchronized void flush(World world){Iterator<TileEntity> it=PENDING.iterator();List<TileEntity> work=new ArrayList<>();while(it.hasNext()){TileEntity t=it.next();World w=t.func_145831_w();if(w==null||t.func_145837_r()){it.remove();continue;}if(w==world||world==null&&w.field_72995_K){work.add(t);it.remove();}}for(TileEntity t:work)register(t);}
 private static void register(TileEntity t){World w=t.func_145831_w();Map<TileEntity,Entry> entries=WORLDS.computeIfAbsent(w,k->new IdentityHashMap<>());Entry old=entries.get(t);List<PanelFrame> frames=Collections.emptyList();PistonPose pose=null;
  if(lit(t)){if(t instanceof Sculpture.Tile)frames=Collections.singletonList(((Sculpture.Tile)t).frame());else{pose=((HydraulicPiston.Tile)t).pose();if(pose!=null)frames=pose.frames();}}
  if(old!=null&&same(old.frames,frames))return;
  List<BeamGeometry.Part> parts=new ArrayList<>();if(!frames.isEmpty()){if(pose!=null)parts=BeamGeometry.piston(pose);else parts.add(BeamGeometry.box(frames.get(0)));}
  Entry next=parts.isEmpty()?null:new Entry(frames,parts);if(next==null)entries.remove(t);else entries.put(t,next);changed(w,old==null?null:old.bounds,next==null?null:next.bounds);
 }
 private static boolean same(List<PanelFrame>a,List<PanelFrame>b){if(a.size()!=b.size())return false;for(int i=0;i<a.size();i++)if(!a.get(i).center.equals(b.get(i).center)||!a.get(i).rotation.equals(b.get(i).rotation)||!a.get(i).localBox.equals(b.get(i).localBox))return false;return true;}
 public static synchronized void unregister(TileEntity t){PENDING.remove(t);World w=t.func_145831_w();Map<TileEntity,Entry> entries=WORLDS.get(w);Entry old=entries==null?null:entries.remove(t);if(old!=null)changed(w,old.bounds,null);}
 public static synchronized BeamGeometry.Scene scene(IBlockReader world,AxisAlignedBB region){Map<TileEntity,Entry> entries=WORLDS.get(world);List<BeamGeometry.Part> parts=new ArrayList<>();if(entries!=null)for(Entry e:entries.values())if(e.bounds.func_72326_a(region))for(BeamGeometry.Part p:e.parts)if(p.bounds.func_72326_a(region))parts.add(p);return new BeamGeometry.Scene(parts);}
 public static BeamGeometry.Hit trace(IBlockReader w,Vector3d from,Vector3d to){return scene(w,new AxisAlignedBB(from,to).func_186662_g(.0001)).trace(from,to);}
 public static BlockRayTraceResult merge(IBlockReader w,Vector3d from,Vector3d to,BlockRayTraceResult nativeHit){BeamGeometry.Hit h=trace(w,from,to);if(h==null||nativeHit!=null&&from.func_72436_e(nativeHit.func_216347_e())<=from.func_72436_e(h.point)+1e-9)return nativeHit;return new BlockRayTraceResult(h.point,net.minecraft.util.Direction.func_210769_a(h.normal.field_72450_a,h.normal.field_72448_b,h.normal.field_72449_c),new BlockPos(h.point),false);}
 private static void changed(World w,AxisAlignedBB before,AxisAlignedBB after){if(w==null||!AddonSupport.portalModMod())return;AxisAlignedBB b=before==null?after:after==null?before:before.func_111270_a(after);if(b==null)return;for(TileEntity t:new ArrayList<>(w.field_147482_g))if(t instanceof DecorationLightInvalidation)((DecorationLightInvalidation)t).sableprops$lightChanged(b);}
 public static void watch(World w,AxisAlignedBB b){changed(w,b,b);}
 private static final class Entry{final List<PanelFrame> frames;final List<BeamGeometry.Part> parts;final AxisAlignedBB bounds;Entry(List<PanelFrame> f,List<BeamGeometry.Part> p){frames=new ArrayList<>(f);parts=p;AxisAlignedBB b=p.get(0).bounds;for(BeamGeometry.Part part:p)b=b.func_111270_a(part.bounds);bounds=b;}}
}
