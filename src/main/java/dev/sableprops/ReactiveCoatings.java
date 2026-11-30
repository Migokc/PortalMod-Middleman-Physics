package dev.sableprops;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.registries.ForgeRegistries;
import net.portalmod.common.sorted.antline.indicator.IndicatorActivated;
import net.portalmod.common.sorted.antline.indicator.IndicatorInfo;
import net.portalmod.common.sorted.gel.AbstractGelBlock;

/** Per-tile off/on gel choices; native Reactive Gel defaults to blue/orange. */
final class ReactiveCoatings {
    private final Map<Integer,Block[]> pairs=new HashMap<>();
    private boolean powered;
    static boolean reactive(Block block) {return block!=null&&"moregels:reactive_gel".equals(String.valueOf(block.getRegistryName()));}
    Block effective(Block raw,int slot) {
        if(!reactive(raw)) return raw;
        Block[] pair=pairs.get(slot);
        return pair==null?ForgeRegistries.BLOCKS.getValue(new ResourceLocation(powered?"portalmod:propulsion_gel":"portalmod:repulsion_gel")):pair[powered?1:0];
    }
    boolean configure(Block raw,int slot,Block gel,boolean on) {
        if(!reactive(raw)||gel==null||reactive(gel)||!(gel instanceof AbstractGelBlock)) return false;
        Block[] pair=pairs.computeIfAbsent(slot,key->new Block[]{ForgeRegistries.BLOCKS.getValue(new ResourceLocation("portalmod:repulsion_gel")),ForgeRegistries.BLOCKS.getValue(new ResourceLocation("portalmod:propulsion_gel"))});
        pair[on?1:0]=gel;return true;
    }
    void clear(int slot) {pairs.remove(slot);}
    boolean update(World world,BlockPos pos,TileEntity tile) {
        boolean input=world.func_175640_z(pos);
        if(tile instanceof IndicatorActivated) {
            IndicatorInfo info=((IndicatorActivated)tile).checkIndicators(tile.func_195044_w(),world,pos);
            input|=info.hasIndicators&&info.allIndicatorsActivated;
        }
        boolean changed=input!=powered;powered=input;return changed;
    }
    void write(CompoundNBT data) {
        data.func_74757_a("SablePropsReactivePower",powered);
        CompoundNBT all=new CompoundNBT();
        pairs.forEach((slot,pair)->{CompoundNBT value=new CompoundNBT();value.func_74778_a("Off",pair[0].getRegistryName().toString());value.func_74778_a("On",pair[1].getRegistryName().toString());all.func_218657_a(Integer.toString(slot),value);});
        if(!pairs.isEmpty()) data.func_218657_a("SablePropsReactive",all);
    }
    void read(CompoundNBT data) {
        powered=data.func_74767_n("SablePropsReactivePower");pairs.clear();
        CompoundNBT all=data.func_74775_l("SablePropsReactive");
        for(String key:all.func_150296_c()) try {
            CompoundNBT value=all.func_74775_l(key);
            Block off=block(value.func_74779_i("Off")),on=block(value.func_74779_i("On"));
            if(off instanceof AbstractGelBlock&&on instanceof AbstractGelBlock&&!reactive(off)&&!reactive(on)) pairs.put(Integer.parseInt(key),new Block[]{off,on});
        } catch(NumberFormatException ignored) {}
    }
    private static Block block(String name) {ResourceLocation id=ResourceLocation.func_208304_a(name);return id==null?null:ForgeRegistries.BLOCKS.getValue(id);}
}
