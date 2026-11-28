package dev.sableprops;

import com.mojang.authlib.GameProfile;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Deque;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.Pose;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.registries.ForgeRegistries;

final class OrbitPoseGameProbe {
    static void check(Minecraft mc) throws Exception {
        checkPlayer(mc.field_71439_g, "client");
        CompletableFuture<Void> done = new CompletableFuture<>();
        mc.func_71401_C().execute(() -> {
            try {
                PlayerEntity player = FakePlayerFactory.get(mc.func_71401_C().func_241755_D_(),
                    new GameProfile(UUID.fromString("00000000-0000-0000-0000-000000000045"), "PoseScopeTest"));
                player.func_70107_b(mc.field_71439_g.func_226277_ct_(),100,mc.field_71439_g.func_226281_cx_());
                checkPlayer(player,"server");
                done.complete(null);
            } catch (Throwable error) { done.completeExceptionally(error); }
        });
        done.get(30,TimeUnit.SECONDS);
    }

    private static void checkPlayer(PlayerEntity player,String side) throws Exception {
        Field field = Class.forName("net.glacier.common.OrbitRiderPoseCollisionContext").getDeclaredField("ACTIVE");
        field.setAccessible(true);
        ThreadLocal<?> scopes = (ThreadLocal<?>) field.get(null);
        Method pose = Entity.class.getDeclaredMethod("func_213298_c",Pose.class); pose.setAccessible(true);
        player.func_70107_b(player.func_226277_ct_(),100,player.func_226281_cx_());
        int before = size(scopes);
        long started = System.nanoTime();
        for (int i=0;i<20000;i++) {
            if(!Boolean.TRUE.equals(pose.invoke(player,(i&1)==0?Pose.STANDING:Pose.CROUCHING)))
                throw new AssertionError("Unobstructed pose must remain allowed");
        }
        int after = size(scopes);
        System.out.println("ORBIT_POSE_SCOPES side="+side+" before="+before+" after="+after+" queries=20000 elapsedMs="+(System.nanoTime()-started)/1_000_000.0);
        if (before!=after) throw new AssertionError("Pose queries leaked Glacier collision contexts on "+side+": "+before+" -> "+after);

        Class<?> api=Class.forName("net.glacier.common.OrbitRiderPoseCollisionContext");
        Method enter=api.getMethod("enter",PlayerEntity.class,Entity.class,Pose.class);
        Method exit=api.getMethod("exit",PlayerEntity.class,Pose.class);
        Method suppressed=api.getMethod("getSuppressedPlatform",Entity.class);
        Entity first=ForgeRegistries.ENTITIES.getValue(new ResourceLocation("glacier:orbit_cube")).func_200721_a(player.field_70170_p);
        Entity second=ForgeRegistries.ENTITIES.getValue(new ResourceLocation("glacier:orbit_cube")).func_200721_a(player.field_70170_p);
        enter.invoke(null,player,first,Pose.CROUCHING);
        enter.invoke(null,player,second,Pose.STANDING);
        try {
            if(suppressed.invoke(null,player)!=second) throw new AssertionError("Native platform context fixture is invalid");
            for(int i=0;i<100;i++) pose.invoke(player,(i&1)==0?Pose.STANDING:Pose.CROUCHING);
            if(size(scopes)!=before+2 || suppressed.invoke(null,player)!=second)
                throw new AssertionError("Pose cleanup removed a valid outer platform context");
            ((net.minecraftforge.common.extensions.IForgeEntity)player).getPersistentData().func_74757_a("SableScopeThrow",true);
            try {
                pose.invoke(player,Pose.STANDING);
                throw new AssertionError("Injected pose exception was not reached");
            } catch(java.lang.reflect.InvocationTargetException expected) {
                if(!"OrbitPoseTestException".equals(expected.getCause().getMessage())) throw expected;
            } finally { ((net.minecraftforge.common.extensions.IForgeEntity)player).getPersistentData().func_82580_o("SableScopeThrow"); }
            if(size(scopes)!=before+2 || suppressed.invoke(null,player)!=second)
                throw new AssertionError("Exceptional pose return leaked or removed outer contexts");
        } finally {
            exit.invoke(null,player,Pose.STANDING);
            if(suppressed.invoke(null,player)!=first) throw new AssertionError("Nested platform context order changed");
            exit.invoke(null,player,Pose.CROUCHING);
        }
        if(size(scopes)!=before) throw new AssertionError("Nested context cleanup was not balanced");

        BlockPos body=new BlockPos(player.func_226277_ct_(),100,player.func_226281_cx_());
        BlockState old=player.field_70170_p.func_180495_p(body);
        player.field_70170_p.func_180501_a(body,Blocks.field_150348_b.func_176223_P(),2);
        try {
            if(!Boolean.FALSE.equals(pose.invoke(player,Pose.STANDING))) throw new AssertionError("Obstructed standing must remain blocked");
            if(size(scopes)!=before) throw new AssertionError("Blocked pose leaked contexts");
        } finally { player.field_70170_p.func_180501_a(body,old,2); }

        Block sculpture=ForgeRegistries.BLOCKS.getValue(new ResourceLocation("sableprops:sculpture"));
        if(sculpture!=null && sculpture!=Blocks.field_150350_a) {
            for(int x=0;x<8;x++) for(int z=0;z<8;z++)
                player.field_70170_p.func_180501_a(body.func_177982_a(x*2-8,-5,z*2-8),sculpture.func_176223_P(),2);
            for(int i=0;i<2000;i++) pose.invoke(player,(i&1)==0?Pose.STANDING:Pose.CROUCHING);
            if(size(scopes)!=before) throw new AssertionError("Nearby Sculptures reintroduced pose-context growth");
        }
        System.out.println("ORBIT_POSE_PASS side="+side+" nested=true exception=true blocked=true sculptures="+(sculpture!=null && sculpture!=Blocks.field_150350_a));
    }

    private static int size(ThreadLocal<?> scopes) {
        Object value=scopes.get();
        return value instanceof Deque?((Deque<?>)value).size():0;
    }
}
