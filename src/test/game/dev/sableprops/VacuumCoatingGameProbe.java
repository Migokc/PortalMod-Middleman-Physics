package dev.sableprops;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.mcreator.portalmodmod.block.TubeGel;
import net.mcreator.portalmodmod.block.TubeGelFlight;
import net.mcreator.portalmodmod.block.TubeGelFlights;

final class VacuumCoatingGameProbe {
    static void check(Entity prop) throws Exception {
        for(TubeGel.Colour colour:new TubeGel.Colour[]{TubeGel.Colour.REPULSION,TubeGel.Colour.WATER}) {
            TubeGelFlight.Style style=null;
            for(TubeGel.Shape shape:TubeGel.Shape.values()) {
                TubeGelFlight.Style candidate=new TubeGelFlight.Style(colour,colour.rgb,shape,TubeGel.Look.FACETED,100,1L);
                if(TubeGelFlight.gelAt(candidate,0,prop.field_70170_p.func_82737_E()*.05)) {style=candidate;break;}
            }
            if(style==null) throw new AssertionError("No nonempty vacuum parcel style");
            Constructor<TubeGelFlight.Parcel> make=TubeGelFlight.Parcel.class.getDeclaredConstructor(double.class,TubeGelFlight.Style.class);make.setAccessible(true);
            TubeGelFlight.Parcel parcel=make.newInstance(0d,style);
            Vector3d center=prop.func_174813_aQ().func_189972_c();
            set(parcel,"x",center.field_72450_a-2);set(parcel,"y",center.field_72448_b);set(parcel,"z",center.field_72449_c);set(parcel,"vx",3d);
            TubeGelFlight.Run run=new TubeGelFlight.Run(17);run.set(style,true,1);
            Field flying=TubeGelFlight.Run.class.getDeclaredField("flying");flying.setAccessible(true);
            ((List)flying.get(run)).add(parcel);
            Method fly=TubeGelFlight.class.getDeclaredMethod("fly",TubeGelFlight.Run.class,TubeGelFlight.Surroundings.class);fly.setAccessible(true);
            fly.invoke(null,run,TubeGelFlights.of(prop.field_70170_p));
            GelType expected=colour.water()?GelType.NONE:GelType.REPULSION;
            if(((PropAccess)prop).sableprops$coating().gel!=expected) throw new AssertionError("Vacuum parcel did not coat/wash vanilla prop: "+colour);
        }
        System.out.println("VACUUM_COATING_PASS actual airborne gel and water parcel impacts, physics off");
    }
    private static void set(Object target,String field,double value)throws Exception {Field f=target.getClass().getDeclaredField(field);f.setAccessible(true);f.setDouble(target,value);}
}
