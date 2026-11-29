package dev.sableprops;

import java.lang.reflect.Method;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;

/** Presents More Gels prop coats through the prop-skin recolor pipeline. */
public final class MoreGelsCoat {
    private static final Method COAT = MoreGelsApi.method("coatOf", "net.moregels.common.coat.GelCoats", "get", Entity.class);
    private static final Method WASH = MoreGelsApi.method("wash", "net.moregels.common.coat.GelCoats", "wash", Entity.class);
    private static final Method MIX_OF = MoreGelsApi.method("mixOf", "net.moregels.common.coat.GelCoats", "mixOf", Entity.class);
    private static final Method MIX_PLAIN = method("net.moregels.common.mix.GelMix", "plain");
    private static final Method MIX_COLOUR = method("net.moregels.common.mix.GelMix", "colour");
    private static final Method COLOUR_OF = MoreGelsApi.method("gelColour", "net.moregels.common.mix.GelMix", "colourOf", Block.class);

    private MoreGelsCoat() {
    }

    /** Physical properties must read native gun coats, not the render-only tint adapter. */
    public static GelType physics(Entity entity,GelType own) {
        if(own!=GelType.NONE) return own;
        if(AddonSupport.loaded("moregels")) {
            Object gel=call(COAT,entity);
            if(gel instanceof Block&&gel!=Blocks.field_150350_a) return GelType.surface((Block)gel);
        }
        return AddonSupport.loaded("portalmodadditions")?Additions.physics(entity):GelType.NONE;
    }

    private static final class Additions {
        private static final Method TYPE=lookup("ua.axolotl.portalmodadditions.core.util.IPaintedCube","getGelType");
        private static final Method HITS=lookup("ua.axolotl.portalmodadditions.core.util.IPaintedCube","getGelHits");
        private static final Method GENERIC_TYPE=lookup("ua.axolotl.portalmodadditions.core.util.GelPaint","getType",Entity.class);
        private static final Method GENERIC_HITS=lookup("ua.axolotl.portalmodadditions.core.util.GelPaint","getHits",Entity.class);
        private static final Method BLOCK=lookup("ua.axolotl.portalmodadditions.core.util.GelTypes","blockOf",int.class);
        static GelType physics(Entity entity) {
            try {
                boolean cube=TYPE!=null&&TYPE.getDeclaringClass().isInstance(entity);
                if((cube?HITS:GENERIC_HITS)==null||BLOCK==null) return GelType.NONE;
                int hits=((Number)(cube?HITS.invoke(entity):GENERIC_HITS.invoke(null,entity))).intValue();
                if(hits<=0) return GelType.NONE;
                int type=((Number)(cube?TYPE.invoke(entity):GENERIC_TYPE.invoke(null,entity))).intValue();
                return GelType.surface((Block)BLOCK.invoke(null,type));
            } catch(ReflectiveOperationException|RuntimeException unavailable) {return GelType.NONE;}
        }
        private static Method lookup(String owner,String name,Class<?>... args) {
            try{return Class.forName(owner).getMethod(name,args);}catch(ReflectiveOperationException|LinkageError absent){return null;}
        }
    }

    /** Whether a prop carries a More Gels coat (its own coating aside). */
    public static boolean coated(Entity entity) {
        if (!AddonSupport.loaded("moregels")) {
            return false;
        }
        Object gel = call(COAT, entity);
        return gel instanceof Block && gel != Blocks.field_150350_a;
    }

    /** Strip the More Gels coat off a prop, mirroring sableprops$washGelFromTube. */
    public static void wash(Entity entity) {
        if (AddonSupport.loaded("moregels")) {
            call(WASH, entity);
        }
    }

    public static void washLegacyCleanser(Entity entity) {
        if(!AddonSupport.loaded("moregels")) return;
        Object gel=call(COAT,entity);
        if(gel instanceof Block&&GunGel.cleanser((Block)gel)) GunGel.wash(entity);
    }

    /** Gel types our own coating covers; a plain coat of one should render as ours. */
    public static GelType covered(Block gel) {
        GelType type = GelType.surface(gel);
        return type == GelType.PROPULSION || type == GelType.REPULSION ? type : GelType.NONE;
    }

    /** A coat mix counts as one of ours only when it is a single covered gel. */
    public static GelType coveredMix(Object mix) {
        return plain(mix) ? covered(firstOf(mix)) : GelType.NONE;
    }

    /** Whether a coat mix is a single cleansing gel asking to wash. */
    public static boolean cleanserMix(Object mix) {
        return plain(mix) && GunGel.cleanser(firstOf(mix));
    }

    private static boolean plain(Object mix) {
        return mix == null || !Boolean.FALSE.equals(callOn(MIX_PLAIN, mix));
    }

    private static Block firstOf(Object mix) {
        if (mix == null) {
            return null;
        }
        try {
            Object first = mix.getClass().getField("first").get(mix);
            return first instanceof Block ? (Block) first : null;
        } catch (ReflectiveOperationException | RuntimeException missing) {
            return null;
        }
    }

    public static GelCoating coating(Entity entity, GelCoating own) {
        if (own.gel != GelType.NONE || !AddonSupport.loaded("moregels")) {
            return own;
        }
        Object gel = call(COAT, entity);
        if (!(gel instanceof Block) || gel == Blocks.field_150350_a) {
            return own;
        }
        Block block = (Block) gel;
        Object mix = call(MIX_OF, entity);
        GelType type = plain(mix) ? covered(block) : GelType.NONE;
        int rgb = type == GelType.NONE ? tint(block, mix) : type.rgb();
        Object name = block.getRegistryName();
        long seed = entity.func_145782_y() * 0x9E3779B97F4A7C15L + (name == null ? block.hashCode() : name.hashCode());
        return new GelCoating(type == GelType.NONE ? GelType.PROPULSION : type, rgb, seed);
    }

    /** Canonical colour of a gel block without an applied mix. */
    static int colourOf(Block block) {
        return block == null ? 0xffffff : tint(block, null);
    }

    /** The coat's true tint: the applied mix colour, else the gel's canonical colour. */
    private static int tint(Block block, Object mix) {
        Object colour = callOn(MIX_COLOUR, mix);
        if (!(colour instanceof Number)) {
            colour = call(COLOUR_OF, block);
        }
        return colour instanceof Number ? ((Number) colour).intValue() & 0xffffff
            : block.func_176223_P().func_185909_g(null, null).field_76291_p;
    }

    private static Method method(String owner, String name, Class<?>... args) {
        try {
            Method method = Class.forName(owner).getMethod(name, args);
            method.setAccessible(true);
            return method;
        } catch (ReflectiveOperationException missing) {
            return null;
        }
    }

    private static Object call(Method method, Object... args) {
        try {
            return method == null ? null : method.invoke(null, args);
        } catch (ReflectiveOperationException failed) {
            return null;
        }
    }

    private static Object callOn(Method method, Object target) {
        try {
            return method == null || target == null ? null : method.invoke(target);
        } catch (ReflectiveOperationException | RuntimeException failed) {
            return null;
        }
    }
}
