package dev.sableprops.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import dev.sableprops.Sculpture;
import dev.sableprops.SculptureSquare;
import dev.sableprops.SculptureTransform;
import dev.sableprops.ShadowGeometry;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderState;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.RenderTypeLookup;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;

/** One depth-tested pass after opaque geometry, independent of model visibility. */
public final class SculptureShadows {
    private static final Map<Sculpture.Tile, Cache> CACHE = new WeakHashMap<>();
    private static final IRenderTypeBuffer.Impl BUFFER = IRenderTypeBuffer.func_228455_a_(new BufferBuilder(4096));
    private static Prepared prepared;
    private static long geometryEpoch;
    public static long scenePreparations;
    private SculptureShadows() {}
    public static void newRenderFrame() { prepared=null; }

    public static void invalidate(World world, BlockPos pos) {
        geometryEpoch++;
        AxisAlignedBB reach=new AxisAlignedBB(pos).func_186662_g(17);
        CACHE.forEach((tile,cache)-> {
            if(tile.func_145831_w()==world && tile.getRenderBoundingBox().func_72326_a(reach)) {
                cache.tick=Long.MIN_VALUE;
            }
        });
    }

    public static void renderScene(World world, float partial, Vector3d eye, MatrixStack matrix) {
        if (world == null || !Sculpture.present(world)) return;
        List<Sculpture.Tile> tiles = new ArrayList<>();
        Sculpture.visit(world,tile->{if(!tile.ghost()&&!tile.oldShading()) tiles.add(tile);});
        boolean optimize=dev.sableprops.ModSettings.optimizedPortals();
        Prepared preparedView=optimize && prepared!=null && prepared.matches(world,partial,tiles)?prepared:new Prepared(world,partial,tiles);
        if(optimize) prepared=preparedView;
        List<Surface> surfaces = new ArrayList<>();
        AxisAlignedBB nearby = new AxisAlignedBB(eye, eye).func_186662_g(64);
        for(Surface surface:preparedView.surfaces) if(nearby.func_72326_a(influence(surface.bounds))) surfaces.add(surface);
        if (surfaces.isEmpty()) return;
        IVertexBuilder vertices = BUFFER.getBuffer(ShadowType.TYPE);
        long tick = world.func_82737_E() / 10;
        Palette palette=new Palette(world);
        for (Surface source : surfaces) {
            if (!RenderViewCulling.visible(influence(source.bounds))) continue;
            Cache cache = CACHE.computeIfAbsent(source.tile, ignored -> new Cache());
            long scene = 1;
            AxisAlignedBB reach = influence(source.bounds);
            for (Surface receiver : surfaces) if (receiver != source && receiver.bounds.func_72326_a(reach))
                scene = (scene * 31 + System.identityHashCode(receiver.pose))*31+receiver.tile.visualRevision();
            if (cache.pose != source.pose || cache.tick != tick || cache.scene != scene || cache.revision!=source.tile.visualRevision()) {
                cache.pose = source.pose; cache.tick = tick; cache.scene = scene; cache.revision=source.tile.visualRevision();
                cache.mesh = new ArrayList<>();
                cache.ambient = new ArrayList<>();
                Kernel caster = new Kernel(source.corners);
                for (Face face : blockFaces(world, reach)) add(caster, face, cache.mesh);
                for (Surface receiver : surfaces) if (receiver != source && receiver.bounds.func_72326_a(reach))
                    for (Face face : receiver.faces()) if(face.normal.field_72448_b>.01) add(caster, face, cache.mesh);
                AxisAlignedBB contact=source.bounds.func_186662_g(.5);
                for(Face face:contactFaces(world,contact)) addAmbient(source.corners,face,cache.ambient);
                for(Surface receiver:surfaces) if(receiver!=source && receiver.bounds.func_72326_a(contact))
                    for(Face face:receiver.contactFaces()) addAmbient(source.corners,face,cache.ambient);
            }
            emit(cache.mesh, eye, matrix, vertices,palette);
            if(net.minecraft.client.Minecraft.func_71379_u()) emit(cache.ambient,eye,matrix,vertices,palette);
        }
        // Ordinary blocks already contribute through the native light grid and AO.
        // Painting a second geometric shadow here would count their occlusion twice.
        BUFFER.func_228462_a_(ShadowType.TYPE);
    }

    private static void addAmbient(Vector3d[] source,Face face,List<Quad> mesh) {
        for(ShadowGeometry.Vertex[] triangle:dev.sableprops.AmbientGeometry.contact(source,face.origin,face.u,face.v,face.normal)) {
            Vector3d[] points=new Vector3d[4]; float[] alpha=new float[4];
            for(int i=0;i<4;i++) {
                ShadowGeometry.Vertex p=triangle[Math.min(i,2)];
                points[i]=p.point.func_178787_e(face.normal.func_186678_a(.0015)); alpha[i]=(float)p.alpha;
            }
            mesh.add(new Quad(points,alpha,0,face.normal));
        }
    }
    private static List<Face> contactFaces(World world,AxisAlignedBB reach) {
        List<Face> faces=new ArrayList<>();
        for(int x=(int)Math.floor(reach.field_72340_a);x<Math.ceil(reach.field_72336_d);x++)
            for(int y=Math.max(0,(int)Math.floor(reach.field_72338_b));y<Math.min(256,Math.ceil(reach.field_72337_e));y++)
                for(int z=(int)Math.floor(reach.field_72339_c);z<Math.ceil(reach.field_72334_f);z++) {
                    BlockPos pos=new BlockPos(x,y,z); if(!world.isAreaLoaded(pos,0)) continue;
                    BlockState state=world.func_180495_p(pos); if(!opaque(state)||state.func_185906_d()>0) continue;
                    for(AxisAlignedBB box:state.func_215700_a(world,pos,net.minecraft.util.math.shapes.ISelectionContext.func_216377_a()).func_197756_d())
                        for(Direction side:Direction.values()) {
                            BlockPos beside=pos.func_177972_a(side); BlockState neighbor=world.func_180495_p(beside);
                            if(opaque(neighbor)&&neighbor.func_215686_e(world,beside)) continue;
                            Face face=face(SculptureTransform.DEFAULT,Vector3d.func_237491_b_(pos),box,side);
                            faces.add(face);
                        }
                }
        return faces;
    }

    private static AxisAlignedBB influence(AxisAlignedBB box) {
        return new AxisAlignedBB(box.field_72340_a - 1.25, box.field_72338_b - 16, box.field_72339_c - 1.25,
            box.field_72336_d + 1.25, box.field_72337_e + .5, box.field_72334_f + 1.25);
    }
    private static void add(Kernel caster, Face face, List<Quad> mesh) {
        List<ShadowGeometry.Vertex[]> triangles = ShadowGeometry.soft(caster.corners,face.origin,face.u,face.v,.6,1);
        Vector3d lift = face.normal.func_186678_a(.001);
        for (ShadowGeometry.Vertex[] triangle : triangles) {
            Vector3d[] points = new Vector3d[4]; float[] opacity = new float[4];
            for(int i=0;i<4;i++) {
                ShadowGeometry.Vertex vertex=triangle[Math.min(i,2)];
                double gap=Math.max(0,caster.bottom-vertex.point.field_72448_b);
                opacity[i]=(float)(vertex.alpha*Math.max(0,Math.min(1,(16-gap)/4)));
                points[i]=vertex.point.func_178787_e(lift);
            }
            mesh.add(new Quad(points,opacity,caster.lostSky,face.normal));
        }
    }
    private static void emit(List<Quad> mesh, Vector3d eye, MatrixStack matrix, IVertexBuilder out,Palette palette) {
        net.minecraft.util.math.vector.Matrix4f transform = matrix.func_227866_c_().func_227870_a_();
        for (Quad quad : mesh) for (int i = 0; i < 4; i++) {
            Vector3d p = quad.points[i];
            out.func_227888_a_(transform, (float)(p.field_72450_a-eye.field_72450_a),
                (float)(p.field_72448_b-eye.field_72448_b), (float)(p.field_72449_c-eye.field_72449_c))
                .func_227885_a_(0, 0, 0, quad.alpha[i]*palette.contrast(quad.lightCells[i],quad.lostSky)).func_181675_d();
        }
    }
    private static List<Face> blockFaces(World world, AxisAlignedBB reach) {
        List<Face> faces = new ArrayList<>();
        for (int x = (int)Math.floor(reach.field_72340_a); x < Math.ceil(reach.field_72336_d); x++)
            for (int z = (int)Math.floor(reach.field_72339_c); z < Math.ceil(reach.field_72334_f); z++) {
                for (int y = Math.min(255,(int)Math.ceil(reach.field_72337_e)); y >= Math.max(0,reach.field_72338_b); y--) {
                    BlockPos pos = new BlockPos(x,y,z);
                    if (!world.isAreaLoaded(pos,0)) continue;
                    BlockState state = world.func_180495_p(pos);
                    if (!opaque(state)) continue;
                    List<AxisAlignedBB> boxes = state.func_215700_a(world,pos,net.minecraft.util.math.shapes.ISelectionContext.func_216377_a()).func_197756_d();
                    BlockPos above = pos.func_177984_a();
                    BlockState covering = world.func_180495_p(above);
                    for (AxisAlignedBB box : boxes) if (state.func_185906_d() == 0) {
                        if (box.field_72337_e >= 1 && opaque(covering) && covering.func_215686_e(world,above)) continue;
                        faces.add(new Face(new Vector3d(x+box.field_72340_a,y+box.field_72337_e,z+box.field_72339_c),
                            new Vector3d(box.func_216364_b(),0,0),new Vector3d(0,0,box.func_216362_d()),new Vector3d(0,1,0)));
                    }
                    // Scan every shape level. A high, partially covering slab must not erase the floor below it.
                }
            }
        return faces;
    }
    private static boolean opaque(BlockState state) {
        return !state.func_196958_f() && !state.func_203425_a(Blocks.field_180401_cv)
            && state.func_177230_c().func_149645_b(state) != net.minecraft.block.BlockRenderType.INVISIBLE
            && !RenderTypeLookup.canRenderInLayer(state, RenderType.func_228645_f_());
    }
    private static Face face(SculptureTransform pose, Vector3d anchor, AxisAlignedBB box, Direction side) {
        Vector3d zero=pose.worldPoint(anchor,Vector3d.field_186680_a);
        Vector3d normal=pose.worldPoint(anchor,Vector3d.func_237491_b_(side.func_176730_m())).func_178788_d(zero);
        int axis=side.func_176740_k().ordinal(), u=axis==0?1:0, v=axis==2?1:2;
        double[] a={box.field_72340_a,box.field_72338_b,box.field_72339_c},b={box.field_72336_d,box.field_72337_e,box.field_72334_f};
        if(side.func_82599_e()+side.func_82601_c()+side.func_96559_d()>0) a[axis]=b[axis];
        Vector3d origin=pose.worldPoint(anchor,new Vector3d(a[0],a[1],a[2]));
        double[] along=a.clone(),across=a.clone();along[u]=b[u];across[v]=b[v];
        return new Face(origin,pose.worldPoint(anchor,new Vector3d(along[0],along[1],along[2])).func_178788_d(origin),
            pose.worldPoint(anchor,new Vector3d(across[0],across[1],across[2])).func_178788_d(origin),normal);
    }
    private static Vector3d[] corners(AxisAlignedBB box) {
        Vector3d[] points=new Vector3d[8];
        for(int i=0;i<8;i++) points[i]=new Vector3d((i&1)==0?box.field_72340_a:box.field_72336_d,
            (i&2)==0?box.field_72338_b:box.field_72337_e,(i&4)==0?box.field_72339_c:box.field_72334_f);
        return points;
    }
    private static AxisAlignedBB bounds(Vector3d[] points) {
        double x=Double.POSITIVE_INFINITY,y=x,z=x,X=Double.NEGATIVE_INFINITY,Y=X,Z=X;
        for(Vector3d p:points) { x=Math.min(x,p.field_72450_a);y=Math.min(y,p.field_72448_b);z=Math.min(z,p.field_72449_c);
            X=Math.max(X,p.field_72450_a);Y=Math.max(Y,p.field_72448_b);Z=Math.max(Z,p.field_72449_c); }
        return new AxisAlignedBB(x,y,z,X,Y,Z);
    }
    private static final class Surface {
        final Sculpture.Tile tile; final SculptureTransform pose; final Vector3d anchor; final Vector3d[] corners; final AxisAlignedBB bounds;
        Surface(Sculpture.Tile tile,float partial) {
            this.tile=tile;pose=tile.transform(partial);anchor=Vector3d.func_237491_b_(tile.func_174877_v());
            corners=SculptureShadows.corners(pose.box());
            for(int i=0;i<8;i++) corners[i]=pose.worldPoint(anchor,corners[i]);
            bounds=SculptureShadows.bounds(corners);
        }
        List<Face> faces() {
            List<Face> faces=new ArrayList<>();
            for(Direction side:Direction.values()) {
                SculptureSquare axes=new SculptureSquare(side,0,0);
                for(int v=0;v<axes.height(pose.box());v++) for(int u=0;u<axes.width(pose.box());u++) {
                    SculptureSquare square=new SculptureSquare(side,u,v);
                    BlockState material=tile.displayMaterial(square);
                    if(!opaque(material) || material.func_185906_d()>0) continue;
                    Face face=face(pose,anchor,square.bounds(pose.box(),tile.gel(square)==null?0:1.0/16),side);
                    if(face!=null) faces.add(face);
                }
            }
            return faces;
        }
        List<Face> contactFaces() { return faces(); }
    }
    private static final class Prepared {
        final World world; final float partial; final long epoch=geometryEpoch;
        final List<Surface> surfaces=new ArrayList<>(); final long[] revisions;
        Prepared(World world,float partial,List<Sculpture.Tile> tiles) {
            scenePreparations++; this.world=world; this.partial=partial; revisions=new long[tiles.size()];
            for(int i=0;i<tiles.size();i++) { Sculpture.Tile tile=tiles.get(i); revisions[i]=tile.visualRevision(); surfaces.add(new Surface(tile,partial)); }
        }
        boolean matches(World world,float partial,List<Sculpture.Tile> tiles) {
            if(this.world!=world || Float.floatToIntBits(this.partial)!=Float.floatToIntBits(partial)||epoch!=geometryEpoch||tiles.size()!=surfaces.size()) return false;
            for(int i=0;i<tiles.size();i++) if(tiles.get(i)!=surfaces.get(i).tile||tiles.get(i).visualRevision()!=revisions[i]) return false;
            return true;
        }
    }
    private static final class Kernel {
        final Vector3d[] corners; final double bottom; final int lostSky;
        Kernel(Vector3d[] corners) {
            this.corners=corners; AxisAlignedBB box=bounds(corners);bottom=box.field_72338_b;
            lostSky=Math.max(1,Math.min(4,(int)Math.ceil(.5*Math.min(box.func_216364_b(),box.func_216362_d()))));
        }
    }
    private static final class Cache {
        SculptureTransform pose; long tick=Long.MIN_VALUE,scene,revision;
        List<Quad> mesh=new ArrayList<>();
        List<Quad> ambient=new ArrayList<>();
    }
    private static final class Quad {
        final Vector3d[] points;final float[] alpha;final BlockPos[] lightCells=new BlockPos[4];final int lostSky;
        Quad(Vector3d[] points,float[] alpha,int lostSky,Vector3d normal) {
            this.points=points;this.alpha=alpha;this.lostSky=lostSky;
            for(int i=0;i<4;i++) lightCells[i]=new BlockPos(points[i].func_178787_e(normal.func_186678_a(.02)));
        }
    }
    private static final class Palette {
        final World world; final float[][] contrast=new float[5][256];
        final Map<BlockPos,Integer> cells=new java.util.HashMap<>();
        Palette(World world) {
            this.world=world;
            net.minecraft.client.renderer.texture.NativeImage image=((dev.sableprops.mixin.LightmapImageAccess)
                net.minecraft.client.Minecraft.func_71410_x().field_71460_t.func_228384_l_()).sableprops$lightmapImage();
            for(int loss=1;loss<=4;loss++) for(int sky=0;sky<16;sky++) for(int block=0;block<16;block++) {
                float before=luma(image.func_195709_a(block,sky));
                float after=luma(image.func_195709_a(block,Math.max(0,sky-loss)));
                contrast[loss][sky*16+block]=before<=.0001f?0:Math.max(0,1-after/before);
            }
        }
        float contrast(BlockPos pos,int loss) {
            if(loss==0) return 1;
            int packed=cells.computeIfAbsent(pos,p->net.minecraft.client.renderer.WorldRenderer.func_228421_a_(world,p));
            int block=Math.min(15,(packed&65535)/16),sky=Math.min(15,(packed>>>16)/16);
            return contrast[loss][sky*16+block];
        }
        private static float luma(int abgr) {
            return (.2126f*(abgr&255)+.7152f*(abgr>>>8&255)+.0722f*(abgr>>>16&255))/255;
        }
    }
    private static final class Face {
        final Vector3d origin,u,v,normal;
        Face(Vector3d origin,Vector3d u,Vector3d v,Vector3d normal) {this.origin=origin;this.u=u;this.v=v;this.normal=normal;}
    }
    private static final class ShadowType extends RenderState {
        static final RenderType TYPE=RenderType.func_228632_a_("sableprops_soft_shadow", DefaultVertexFormats.field_181706_f,7,4096,
            RenderType.State.func_228694_a_().func_228726_a_(field_228515_g_).func_228713_a_(field_228516_h_)
                .func_228723_a_(field_228520_l_).func_228714_a_(field_228491_A_).func_228715_a_(field_228494_D_)
                .func_228717_a_(field_228502_L_)
                .func_228727_a_(field_228496_F_).func_228728_a_(false));
        ShadowType() {super("sableprops_soft_shadow",()->{},()->{});}
    }
}
