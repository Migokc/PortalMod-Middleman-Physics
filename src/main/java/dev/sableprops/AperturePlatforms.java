package dev.sableprops;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.EntityLeaveWorldEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Native deck/cabin shells, indexed by entity rather than scanning all loaded chunks. */
public final class AperturePlatforms {
    private static final Set<Entity> LIVE=Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    private static final Map<Class<?>,Method> SHELLS=new IdentityHashMap<>();
    private AperturePlatforms() {}
    static boolean supports(Entity entity) {
        String name=entity.getClass().getName();
        return name.equals("org.lex.apertureprops.entity.PistonPanelEntity")||name.equals("org.lex.apertureprops.entity.HeavyDutyPlatformEntity")||name.equals("org.lex.apertureprops.entity.ElevatorPlatformEntity");
    }
    @SubscribeEvent public static void join(EntityJoinWorldEvent event) {if(supports(event.getEntity())) LIVE.add(event.getEntity());}
    @SubscribeEvent public static void leave(EntityLeaveWorldEvent event) {LIVE.remove(event.getEntity());}
    static Map<Entity,List<PanelFrame>> near(World world,List<AxisAlignedBB> searches) {
        Map<Entity,List<PanelFrame>> result=new IdentityHashMap<>();
        List<Entity> snapshot; synchronized(LIVE) {snapshot=new ArrayList<>(LIVE);}
        for(Entity entity:snapshot) {
            if(entity.field_70170_p!=world||!entity.func_70089_S()) continue;
            try {
                Method method=SHELLS.get(entity.getClass());
                if(method==null) {method=entity.getClass().getMethod("getCollisionShellBoxes");SHELLS.put(entity.getClass(),method);}
                List<?> boxes=(List<?>)method.invoke(entity);
                List<PanelFrame> frames=new ArrayList<>();boolean relevant=false;
                for(Object value:boxes) {
                    AxisAlignedBB box=(AxisAlignedBB)value;
                    if(box.func_216364_b()<1e-6||box.func_216360_c()<1e-6||box.func_216362_d()<1e-6) continue;
                    for(AxisAlignedBB search:searches) relevant|=box.func_186662_g(1).func_72326_a(search);
                    frames.add(new PanelFrame(box.func_189972_c(),new Quaternion(0,0,0,1),box.func_191194_a(box.func_189972_c().func_216371_e())));
                }
                if(relevant&&!frames.isEmpty()) result.put(entity,frames);
            } catch(ReflectiveOperationException failure) {throw new IllegalStateException("Cannot read ApertureProps platform shell",failure);}
        }
        return result;
    }
}
