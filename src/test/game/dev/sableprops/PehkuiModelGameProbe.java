package dev.sableprops;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;
import net.minecraftforge.registries.ForgeRegistries;
import net.portalmod.core.init.EntityInit;

/** Capture the real dispatcher/Pehkui/model path, not a simulated parent matrix. */
final class PehkuiModelGameProbe {
    private static List<Vector3d> lastNormals;
    /** The same real renderer capture, with no Pehkui API lookup or optional entities. */
    static void checkCore(Minecraft game) {
        game.func_175598_ae().func_178633_a(false);
        try {
            for(String id:new String[]{"portalmod:storage_cube","portalmod:turret"}) {
                Entity prop=ForgeRegistries.ENTITIES.getValue(new ResourceLocation(id)).func_200721_a(game.field_71441_e);
                prop.func_70107_b(0,100,0);
                for(boolean coated:new boolean[]{false,true}) {
                    ((PropAccess)prop).sableprops$setCoating(coated?new GelCoating(GelType.PROPULSION,GelType.PROPULSION.rgb(),17):GelCoating.EMPTY);
                    List<Vector3d> flat=capture(game,prop,new Quaternion(0,0,0,1),1);
                    List<Vector3d> tilted=capture(game,prop,new Quaternion(25,40,10,true),1);
                    boolean moved=false;
                    for(int i=0;i<Math.min(flat.size(),tilted.size());i++) if(flat.get(i).func_72436_e(tilted.get(i))>1e-6) {moved=true;break;}
                    if(!moved) throw new AssertionError("Core prop renderer ignored physics orientation: "+id+" coated="+coated);
                }
            }
            System.out.println("CORE_RENDER_PASS actual cube/turret renderer vertices, physics rotation, plain/coated textures, no optional mods");
        } finally {game.func_175598_ae().func_178633_a(true);}
    }
    static void check(Minecraft game) throws Exception {
        List<String> failures=new ArrayList<>();
        game.func_175598_ae().func_178633_a(false);
        boolean debug=game.func_175598_ae().func_178634_b(); game.func_175598_ae().func_178629_b(false);
        try {
            for(String id:new String[]{"portalmod:storage_cube","glacier:resize_cube","glacier:big_cube","glacier:small_cube"}) {
                Entity cube=ForgeRegistries.ENTITIES.getValue(new ResourceLocation(id)).func_200721_a(game.field_71441_e);
                cube.func_70107_b(0,100,0);cube.field_70142_S=cube.field_70169_q=0;cube.field_70137_T=cube.field_70167_r=100;cube.field_70136_U=cube.field_70166_s=0;
                for(float scale:new float[]{.25f,.5f,2,3}) for(boolean transition:new boolean[]{false,true}) {
                    cube=ForgeRegistries.ENTITIES.getValue(new ResourceLocation(id)).func_200721_a(game.field_71441_e);
                    cube.func_70107_b(0,100,0);cube.field_70142_S=cube.field_70169_q=0;cube.field_70137_T=cube.field_70167_r=100;cube.field_70136_U=cube.field_70166_s=0;
                    scale(cube,scale);
                    if(transition) {
                        Object data=data(cube,"BASE");
                        data.getClass().getMethod("setScaleTickDelay",int.class).invoke(data,1);
                        data.getClass().getMethod("setTargetScale",float.class).invoke(data,scale*1.5f);
                    }
                    for(float partial:new float[]{0,.5f,1}) {
                        List<Vector3d> flat=capture(game,cube,new Quaternion(0,0,0,1),partial);
                        List<Vector3d> flatNormals=lastNormals;
                        double h=cube.func_213302_cg()/2;
                        PropPose current=((PropAccess)cube).sableprops$renderPose(partial);
                        Vector3d offset=dev.sableprops.client.PropRendering.feet(cube,current,partial).func_178788_d(PropPose.vanillaFeet(cube,partial));
                        for(Quaternion turn:new Quaternion[]{Vector3f.field_229179_b_.func_229187_a_(90),Vector3f.field_229183_f_.func_229187_a_(70),new Quaternion(30,45,20,true)}) {
                            List<Vector3d> tilted=capture(game,cube,turn,partial);
                            if(tilted.size()!=flat.size()) throw new AssertionError("Renderer changed vertex count with rotation");
                            double error=0;
                            Vector3d pivot=offset.func_72441_c(0,h,0);
                            for(int i=0;i<flat.size();i++) error=Math.max(error,tilted.get(i).func_72438_d(pivot.func_178787_e(PropGeometry.rotate(turn,flat.get(i).func_178788_d(pivot)))));
                            if(lastNormals.size()!=flatNormals.size() || lastNormals.isEmpty()) throw new AssertionError("Model normals were not captured");
                            for(int i=0;i<flatNormals.size();i++) error=Math.max(error,lastNormals.get(i).func_72438_d(PropGeometry.rotate(turn,flatNormals.get(i))));
                            if(error>.002) { failures.add(id+" scale="+scale+" changing="+transition+" partial="+partial+" model/physics rotation error="+error); break; }
                        }
                    }
                }
            }
        } finally {game.func_175598_ae().func_178633_a(true);game.func_175598_ae().func_178629_b(debug);}
        if(!failures.isEmpty()) throw new AssertionError(failures);
        System.out.println("PEHKUI_MODEL_PASS actual dispatcher vertices, storage/resize/big/small cubes, four sizes, settled/changing scales, three partial ticks and three rotations");
    }
    private static void scale(Entity entity,float value) throws Exception {
        Object data=data(entity,"BASE");
        data.getClass().getMethod("setScaleTickDelay",int.class).invoke(data,0);
        data.getClass().getMethod("setScale",float.class).invoke(data,value);
    }
    private static Object data(Entity entity,String name) throws Exception {
        Class<?> type=Class.forName("virtuoel.pehkui.api.ScaleType");
        Object base=Class.forName("virtuoel.pehkui.api.ScaleTypes").getField(name).get(null);
        return type.getMethod("getScaleData",Entity.class).invoke(base,entity);
    }
    private static List<Vector3d> capture(Minecraft game,Entity cube,Quaternion turn,float partial) {
        ((PropAccess)cube).sableprops$publish(new PropPose(cube.func_213303_ch(),turn,Vector3d.field_186680_a,1,false));
        Capture vertices=new Capture();
        game.func_175598_ae().func_229084_a_(cube,0,0,0,0,partial,new MatrixStack(),type->vertices,15728880);
        if(vertices.points.isEmpty()) throw new AssertionError("Actual prop renderer produced no vertices");
        lastNormals=vertices.normals;
        return vertices.points;
    }
    private static final class Capture implements IVertexBuilder {
        final List<Vector3d> points=new ArrayList<>();
        final List<Vector3d> normals=new ArrayList<>();
        public IVertexBuilder func_225582_a_(double x,double y,double z) {points.add(new Vector3d(x,y,z));return this;}
        public IVertexBuilder func_225586_a_(int r,int g,int b,int a) {return this;}
        public IVertexBuilder func_225583_a_(float u,float v) {return this;}
        public IVertexBuilder func_225585_a_(int u,int v) {return this;}
        public IVertexBuilder func_225587_b_(int u,int v) {return this;}
        public IVertexBuilder func_225584_a_(float x,float y,float z) {normals.add(new Vector3d(x,y,z));return this;}
        public void func_181675_d() {}
    }
}
