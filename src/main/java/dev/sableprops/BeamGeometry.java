package dev.sableprops;
import java.util.*;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;
/** Exact immutable surfaces; UV repeat seams are not occlusion cells. */
public final class BeamGeometry {
 private BeamGeometry(){}
 // Reuse local mesh surfaces while endpoints rotate/translate. Bound animation history.
 private static final Map<String,LocalMesh> MESHES=new LinkedHashMap<String,LocalMesh>(64,.75f,true){
  protected boolean removeEldestEntry(Map.Entry<String,LocalMesh> e){return size()>64;}
 };
 private static final class LocalMesh {final AxisAlignedBB bounds;final List<Face> faces;LocalMesh(AxisAlignedBB b,List<Face> f){bounds=b;faces=f;}}
 public static final class Hit {
  public final double fraction; public final Vector3d point,normal;
  Hit(double t,Vector3d p,Vector3d n){fraction=t;point=p;normal=n;}
 }
 public static final class Part {
  final PanelFrame frame;final SculptureHull hull;final List<Face> faces;public final AxisAlignedBB bounds;private List<Surface> surfaces;
  Part(PanelFrame f,List<Face> fs){frame=f;hull=f.hull();bounds=hull.bounds;faces=fs;}
  Hit trace(Vector3d from,Vector3d to,double limit){
   if(!intersects(bounds,from,to,limit))return null;
   Vector3d p=from.func_178788_d(frame.center),d=to.func_178788_d(from);
   double[] local=new double[3],move=new double[3];
   for(int a=0;a<3;a++){local[a]=p.func_72430_b(hull.axes[a+3]);move[a]=d.func_72430_b(hull.axes[a+3]);}
   Direction side=null;double nearest=limit;
   for(Face face:faces){int a=face.side.func_176740_k().ordinal();if(Math.abs(move[a])<1e-12)continue;
    double t=(face.plane-local[a])/move[a];if(t<1e-8||t>nearest+1e-10)continue;
    boolean inside=true;for(int k=0;k<3;k++)if(k!=a){double v=local[k]+move[k]*t;if(v<face.lo[k]-1e-9||v>face.hi[k]+1e-9){inside=false;break;}}
    if(inside){nearest=t;side=face.side;}
   }
   if(side==null)return null;
   Vector3d n=hull.axes[side.func_176740_k().ordinal()+3].func_186678_a(side.func_176743_c()==Direction.AxisDirection.POSITIVE?1:-1);
   return new Hit(nearest,from.func_178787_e(d.func_186678_a(nearest)),n);
  }
 }
 /** A real rectangular face, independent of beam pixels and block-grid cells. */
 public static final class Surface {
  public final Vector3d[] corners=new Vector3d[4];
  public final Vector3d normal;
  private final Vector3d across,along;
  private final double lowU,highU,lowV,highV;
  Surface(Part part,Face face){
   int axis=face.side.func_176740_k().ordinal(),u=(axis+1)%3,v=(axis+2)%3;
   across=part.hull.axes[u+3];along=part.hull.axes[v+3];
   normal=part.hull.axes[axis+3].func_186678_a(face.side.func_176743_c()==Direction.AxisDirection.POSITIVE?1:-1);
   lowU=part.frame.center.func_72430_b(across)+face.lo[u];highU=part.frame.center.func_72430_b(across)+face.hi[u];
   lowV=part.frame.center.func_72430_b(along)+face.lo[v];highV=part.frame.center.func_72430_b(along)+face.hi[v];
   for(int c=0;c<4;c++){
    double[] p=face.lo.clone();p[axis]=face.plane;p[u]=c==1||c==2?face.hi[u]:face.lo[u];p[v]=c>=2?face.hi[v]:face.lo[v];
    Vector3d point=part.frame.center;for(int a=0;a<3;a++)point=point.func_178787_e(part.hull.axes[a+3].func_186678_a(p[a]));corners[c]=point;
   }
  }
  public double[] clip(double[] polygon,int stride,Vector3d offset){
   double[] p=cutPlane(polygon,stride,across,lowU,true,offset);p=cutPlane(p,stride,across,highU,false,offset);
   p=cutPlane(p,stride,along,lowV,true,offset);return cutPlane(p,stride,along,highV,false,offset);
  }
 }
 /** Clip xyz plus any interpolated attributes against a world-space plane. */
 private static double[] cutPlane(double[] p,int stride,Vector3d axis,double at,boolean above,Vector3d offset){
  double[] distances=new double[p.length/stride];for(int i=0;i<distances.length;i++)distances[i]=(p[i*stride]*axis.field_72450_a+p[i*stride+1]*axis.field_72448_b+p[i*stride+2]*axis.field_72449_c+offset.func_72430_b(axis)-at)*(above?1:-1);
  return cut(p,stride,distances);
 }
 public static double[] clipAxis(double[] p,int stride,int component,double at,boolean above){
  double[] distances=new double[p.length/stride];for(int i=0;i<distances.length;i++)distances[i]=(p[i*stride+component]-at)*(above?1:-1);return cut(p,stride,distances);
 }
 private static double[] cut(double[] p,int stride,double[] distance){
  int n=distance.length;if(n<3)return new double[0];double[] out=new double[(n+2)*stride];int made=0;
  for(int i=0;i<n;i++){int next=(i+1)%n;double a=distance[i],b=distance[next];
   if(a>=-1e-10){System.arraycopy(p,i*stride,out,made*stride,stride);made++;}
   if(a>=-1e-10!=b>=-1e-10){double t=a/(a-b);for(int k=0;k<stride;k++)out[made*stride+k]=p[i*stride+k]+t*(p[next*stride+k]-p[i*stride+k]);made++;}
  }return Arrays.copyOf(out,made*stride);
 }
 private static final class Face {
  final Direction side;final double plane;final double[] lo,hi;
  Face(Direction s,double[] l,double[] h){side=s;lo=l;hi=h;int a=s.func_176740_k().ordinal();plane=s.func_176743_c()==Direction.AxisDirection.POSITIVE?h[a]:l[a];}
 }
 static Part box(PanelFrame f){AxisAlignedBB b=f.localBox;double[] l={b.field_72340_a,b.field_72338_b,b.field_72339_c},h={b.field_72336_d,b.field_72337_e,b.field_72334_f};List<Face> faces=new ArrayList<>();for(Direction s:Direction.values())faces.add(new Face(s,l.clone(),h.clone()));return new Part(f,faces);}
 static synchronized Part mesh(Vector3d origin,net.minecraft.util.math.vector.Quaternion rotation,String name,double width,double length){
  String key=name+":"+width+":"+length;LocalMesh cached=MESHES.get(key);
  if(cached!=null)return new Part(new PanelFrame(origin,rotation,cached.bounds),cached.faces);
  List<Face> faces=new ArrayList<>();AxisAlignedBB box=null;
  for(PistonMesh.Quad quad:PistonMesh.build(name,width,length)){
   double[] l={Double.POSITIVE_INFINITY,Double.POSITIVE_INFINITY,Double.POSITIVE_INFINITY},h={Double.NEGATIVE_INFINITY,Double.NEGATIVE_INFINITY,Double.NEGATIVE_INFINITY};
   for(double[] v:quad.vertices)for(int k=0;k<3;k++){l[k]=Math.min(l[k],v[k]);h[k]=Math.max(h[k],v[k]);}
   faces.add(new Face(quad.side,l,h));AxisAlignedBB b=new AxisAlignedBB(l[0],l[1],l[2],h[0],h[1],h[2]);box=box==null?b:box.func_111270_a(b);
  }
  boolean merged=true;
  while(merged){merged=false;outer:for(int i=0;i<faces.size();i++)for(int j=i+1;j<faces.size();j++){
   Face a=faces.get(i),b=faces.get(j);if(a.side!=b.side||Math.abs(a.plane-b.plane)>1e-9)continue;int axis=a.side.func_176740_k().ordinal();
   for(int k=0;k<3;k++)if(k!=axis){int o=3-axis-k;
    if(Math.abs(a.lo[o]-b.lo[o])>1e-9||Math.abs(a.hi[o]-b.hi[o])>1e-9||a.hi[k]<b.lo[k]-1e-9||b.hi[k]<a.lo[k]-1e-9)continue;
    double[] l=a.lo.clone(),h=a.hi.clone();l[k]=Math.min(l[k],b.lo[k]);h[k]=Math.max(h[k],b.hi[k]);faces.set(i,new Face(a.side,l,h));faces.remove(j);merged=true;break outer;
   }
  }}
  if(box==null)return null;
  MESHES.put(key,new LocalMesh(box,Collections.unmodifiableList(faces)));
  return new Part(new PanelFrame(origin,rotation,box),faces);
 }
 static List<Part> piston(PistonPose p){List<Part> out=new ArrayList<>();double w=p.widthScale();add(out,mesh(p.footJoint,p.footRotation,p.footIsHead?"head":"foot",w,1));
  if(p.headJoint!=null){if(p.outerLength>1e-8)add(out,mesh(p.lowerRodStart,p.lowerRodRotation,p.lowerRod,w,p.outerLength));if(p.innerLength>1e-8)add(out,mesh(p.upperRodStart,p.upperRodRotation,p.upperRod,w,p.innerLength));if(p.bridgeLength>1e-8)add(out,mesh(p.rodStart.func_178787_e(p.axis.func_186678_a(p.bridgeOffset)),p.rodRotation,"r2",w,p.bridgeLength));add(out,mesh(p.headJoint,p.headRotation,p.headIsHead?"head":"foot",w,1));}return out;
 }
 private static void add(List<Part> list,Part p){if(p!=null)list.add(p);}
 public static final class Scene {
  public final List<Part> parts;
  public Scene(List<Part> p){parts=Collections.unmodifiableList(new ArrayList<>(p));}
  public boolean empty(){return parts.isEmpty();}
  public List<Surface> surfaces(){List<Surface> result=new ArrayList<>();for(Part part:parts){if(part.surfaces==null){List<Surface> faces=new ArrayList<>();for(Face face:part.faces)faces.add(new Surface(part,face));part.surfaces=Collections.unmodifiableList(faces);}result.addAll(part.surfaces);}return result;}
  public List<double[]> clipSurface(double[] polygon,int stride,Vector3d offset,Vector3d normal){
   List<double[]> out=new ArrayList<>();if(polygon.length<stride*3)return out;
   Vector3d first=offset.func_72441_c(polygon[0],polygon[1],polygon[2]);
   for(Surface face:surfaces())if(face.normal.func_72430_b(normal)>.99999&&Math.abs(first.func_178788_d(face.corners[0]).func_72430_b(face.normal))<.0001){double[] clipped=face.clip(polygon,stride,offset);if(clipped.length>=stride*3)out.add(clipped);}return out;
  }
  public Hit trace(Vector3d from,Vector3d to){Hit nearest=null;double limit=1;for(Part part:parts){Hit h=part.trace(from,to,limit);if(h!=null){nearest=h;limit=h.fraction;}}return nearest;}
 }
 private static boolean intersects(AxisAlignedBB b,Vector3d p,Vector3d q,double end){double low=0,high=end;double[] o={p.field_72450_a,p.field_72448_b,p.field_72449_c},d={q.field_72450_a-p.field_72450_a,q.field_72448_b-p.field_72448_b,q.field_72449_c-p.field_72449_c},min={b.field_72340_a,b.field_72338_b,b.field_72339_c},max={b.field_72336_d,b.field_72337_e,b.field_72334_f};for(int a=0;a<3;a++){if(Math.abs(d[a])<1e-12){if(o[a]<min[a]||o[a]>max[a])return false;}else{double x=(min[a]-o[a])/d[a],y=(max[a]-o[a])/d[a];low=Math.max(low,Math.min(x,y));high=Math.min(high,Math.max(x,y));if(low>high)return false;}}return true;}
}
