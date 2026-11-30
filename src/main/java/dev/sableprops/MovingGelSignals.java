package dev.sableprops;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;
import net.portalmod.common.sorted.antline.AntlineActivator;
import net.portalmod.common.sorted.gel.AbstractGelBlock;

/** Pressure signals from transformed Reaction Gel. No cells or proxy entities are occupied. */
public final class MovingGelSignals {
    private static final Map<World,Map<BlockPos,Source>> WORLDS=new WeakHashMap<>();
    private MovingGelSignals() {}
    @SubscribeEvent public static void tick(TickEvent.WorldTickEvent event) {
        if(event.phase==TickEvent.Phase.END&&!event.world.field_72995_K) update(event.world);
    }
    @SubscribeEvent public static void unload(WorldEvent.Unload event) {WORLDS.remove(event.getWorld());}

    static void update(World world) {
        if(!AddonSupport.loaded("moregels")) return;
        long now=world.func_82737_E();
        Map<BlockPos,Source> old=WORLDS.getOrDefault(world,Collections.emptyMap()),next=new HashMap<>();
        // Refresh effective coatings before taking the sweep snapshot: changing
        // a reactive choice rebuilds that owner's cached material contacts.
        for(BlockPos owner:new java.util.ArrayList<>(PanelMotion.sweeps(world).keySet())) {
            Sculpture.Tile sculpture=Sculpture.at(world,owner);
            if(sculpture!=null) {
                if(sculpture.hasReactive()&&sculpture.reactive.update(world,owner,sculpture)) sculpture.changed();
            } else {
                net.minecraft.tileentity.TileEntity tile=world.func_175625_s(owner);
                if(tile instanceof PanelGel.Carrier) {
                    PanelGel gel=PanelGel.of(tile);
                    if(gel.hasReactive()&&gel.reactive.update(world,owner,tile)) {
                        gel.revision++;tile.func_70296_d();LeaningPanels.track(world,owner,gel);
                        world.func_184138_a(owner,tile.func_195044_w(),tile.func_195044_w(),3);
                    }
                }
            }
        }
        PanelMotion.sweeps(world).forEach((owner,group)-> {
            for(PanelMotion.Sweep part:group.attachments) {
                if(part.gelBlock==null||!"moregels:reaction_gel".equals(String.valueOf(part.gelBlock.getRegistryName()))||part.outward==null) continue;
                Vector3d normal=PropGeometry.rotate(part.after.rotation,part.outward);
                boolean pressed=false;
                for(Entity entity:world.func_175674_a(null,part.bounds.func_186662_g(.125),e->e instanceof LivingEntity&&e.func_70089_S()&&!e.func_175149_v()&&!e.func_184218_aH())) {
                    AxisAlignedBB body=entity.func_174813_aQ();
                    if(PhysicsProps.active(entity)) {
                        PropPose pose=((PropAccess)entity).sableprops$renderPose(1);
                        if(pose!=null) body=PropGeometry.worldBounds(PropGeometry.localBox(entity),pose.feet.func_72441_c(0,entity.func_213302_cg()*.5,0),pose.rotation);
                    }
                    double gap=part.after.faceGap(body,normal);
                    if(gap>=-.13&&gap<=.125&&part.after.overlaps(body.func_186662_g(.125))) {pressed=true;break;}
                }
                Direction backing=Direction.func_210769_a(-normal.field_72450_a,-normal.field_72448_b,-normal.field_72449_c);
                add(next,old,owner,backing,pressed,now,false);
                add(next,old,new BlockPos(part.after.center),backing,pressed,now,true);
            }
        });
        WORLDS.put(world,next);
        java.util.Set<BlockPos> changed=new java.util.HashSet<>(old.keySet());changed.addAll(next.keySet());
        for(BlockPos pos:changed) {
            Source before=old.get(pos),after=next.get(pos);
            if((before==null)!=(after==null)||active(before,now)!=active(after,now)||before!=null&&after!=null&&before.active!=after.active) {
                BlockState actual=world.func_180495_p(pos);
                world.func_195593_d(pos,actual.func_177230_c());
                Source source=after==null?before:after;
                world.func_195593_d(pos.func_177972_a(source.backing),actual.func_177230_c());
                if(source.audible&&(active(before,now)!=active(after,now)||before!=null&&after!=null&&before.active!=after.active))
                    world.func_184133_a(null,pos,(net.minecraft.util.SoundEvent)(active(after,now)?net.portalmod.core.init.SoundInit.SUPER_BUTTON_PRESS.get():net.portalmod.core.init.SoundInit.SUPER_BUTTON_RELEASE.get()),net.minecraft.util.SoundCategory.BLOCKS,.6f,1.1f);
            }
        }
    }
    private static void add(Map<BlockPos,Source> next,Map<BlockPos,Source> old,BlockPos pos,Direction backing,boolean pressed,long now,boolean audible) {
        Source previous=next.get(pos);audible|=previous!=null&&previous.audible;
        if(previous==null) previous=old.get(pos);
        long until=pressed?now+10:previous==null?Long.MIN_VALUE:previous.until;
        next.put(pos.func_185334_h(),new Source(backing,until,until>=now,audible));
    }
    private static boolean active(Source source,long now) {return source!=null&&source.until>=now;}
    private static Source source(IBlockReader world,BlockPos pos) {return world instanceof World?WORLDS.getOrDefault(world,Collections.emptyMap()).get(pos):null;}
    public static boolean present(IBlockReader world,BlockPos pos) {return source(world,pos)!=null;}
    public static int power(World world,BlockPos pos) {return active(source(world,pos),world.func_82737_E())?15:0;}
    public static BlockState antlineState(World world,BlockPos pos,BlockState actual) {
        Source source=source(world,pos);
        if(source==null||actual.func_177230_c() instanceof net.portalmod.common.sorted.antline.AntlineBlock
            ||actual.func_177230_c() instanceof AntlineActivator&&((AntlineActivator)actual.func_177230_c()).isAntlineActive(actual)) return actual;
        net.minecraft.block.Block gel=ForgeRegistries.BLOCKS.getValue(new ResourceLocation("moregels:reaction_gel"));
        if(gel==null) return actual;
        BlockState state=gel.func_176223_P();
        for(Direction side:Direction.values()) state=state.func_206870_a(AbstractGelBlock.STATES.get(side),side==source.backing);
        return state.func_206870_a(net.minecraft.state.properties.BlockStateProperties.field_208194_u,active(source,world.func_82737_E()));
    }
    private static final class Source {
        final Direction backing;final long until;final boolean active,audible;
        Source(Direction backing,long until,boolean active,boolean audible){this.backing=backing;this.until=until;this.active=active;this.audible=audible;}
    }
}
