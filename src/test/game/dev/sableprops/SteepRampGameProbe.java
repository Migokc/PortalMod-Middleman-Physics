package dev.sableprops;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.registries.ForgeRegistries;

final class SteepRampGameProbe {
    static void check(net.minecraft.entity.player.PlayerEntity player,BlockPos pos) {
        net.minecraft.world.World world=player.field_70170_p;
        Vector3d original=player.func_213303_ch(),originalVelocity=player.func_213322_ci();
        boolean flying=player.field_71075_bZ.field_75100_b,grounded=player.func_233570_aj_();
        try {
        for(double angle:new double[]{-15,15,45,60,70}) {
            world.func_180501_a(pos,ForgeRegistries.BLOCKS.getValue(new ResourceLocation("sableprops:sculpture")).func_176223_P(),2);
            Sculpture.Tile tile=(Sculpture.Tile)world.func_175625_s(pos);
            tile.setAnimation(new SculptureTransform(192,8,64,0,0,0,0,0,angle,96,4,32),null);
            for(int u=0;u<12;u++)for(int v=0;v<4;v++)tile.setCoat(new SculptureSquare(Direction.UP,u,v),ForgeRegistries.BLOCKS.getValue(new ResourceLocation("portalmod:propulsion_gel")));
            tile.changed();
            PanelFrame frame=tile.frame();
            player.field_71075_bZ.field_75100_b=false;player.field_70145_X=false;
            Vector3d start=frame.center.func_178787_e(PropGeometry.rotate(frame.rotation,new Vector3d(angle<0?7:5,.5,2)));
            player.func_70107_b(start.field_72450_a,start.field_72448_b+3,start.field_72449_c);
            double support=frame.hull().support(player.func_174813_aQ(),start.field_72448_b-3,start.field_72448_b+6,.25);
            if(!Double.isFinite(support))throw new AssertionError("Missing ramp support");
            player.func_70107_b(start.field_72450_a,support+SculptureCollision.SKIN,start.field_72449_c);player.func_230245_c_(true);
            if(!PanelMotion.onPropulsion(player))throw new AssertionError("Missing propulsion coating contact at "+angle);
            boolean launched=false;
            for(int tick=0;tick<25;tick++) {
                Vector3d before=player.func_213303_ch();
                player.func_213317_d(new Vector3d(Math.copySign(.6,angle),-.0784,0));
                player.func_213352_e(Vector3d.field_186680_a);
                if(!player.func_233570_aj_()) {
                    double forward=player.func_226277_ct_()-before.field_72450_a;
                    double expected=forward*Math.tan(Math.toRadians(angle));
                    double actual=player.func_213322_ci().field_72448_b;
                    if(expected<.1||Math.abs(actual-expected)>.05)throw new AssertionError("Ramp lip lost upward momentum angle="+angle+" expected="+expected+" actual="+actual);
                    launched=true;break;
                }
            }
            if(!launched)throw new AssertionError("Player did not leave ramp at "+angle);
            world.func_180501_a(pos,net.minecraft.block.Blocks.field_150350_a.func_176223_P(),2);
        }
        } finally {
            world.func_180501_a(pos,net.minecraft.block.Blocks.field_150350_a.func_176223_P(),2);
            player.func_70107_b(original.field_72450_a,original.field_72448_b,original.field_72449_c);
            player.func_213317_d(originalVelocity);player.func_230245_c_(grounded);player.field_71075_bZ.field_75100_b=flying;
        }
    }
}
