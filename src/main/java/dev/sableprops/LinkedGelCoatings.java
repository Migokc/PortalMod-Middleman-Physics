package dev.sableprops;

import dev.sableprops.mixin.SchrodingerLinkAccessor;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.entity.Entity;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.world.storage.WorldSavedData;
import org.lex.apertureprops.entity.SchrodingerCubeEntity;

final class LinkedGelCoatings extends WorldSavedData {
    private static final String NAME = "sableprops_linked_gel";
    private final Map<String, CompoundNBT> pending = new HashMap<>();

    private LinkedGelCoatings() {
        super(NAME);
    }

    static void share(Entity entity, GelCoating coating) {
        if (!(entity instanceof SchrodingerCubeEntity)) {
            return;
        }
        SchrodingerCubeEntity cube = (SchrodingerCubeEntity) entity;
        UUID partnerId = ((SchrodingerLinkAccessor) cube).sableprops$linkedCubeId();
        if (partnerId == null) {
            return;
        }
        SchrodingerCubeEntity partner = cube.getLinkedCube();
        if (partner != null) {
            ((PropAccess) partner).sableprops$setCoating(coating);
        } else {
            LinkedGelCoatings data = of((ServerWorld) cube.field_70170_p);
            CompoundNBT entry = coating.encode();
            entry.func_186854_a("Partner", cube.func_110124_au());
            data.pending.put(partnerId.toString(), entry);
            data.func_76185_a();
        }
    }

    static void onJoin(Entity entity, ServerWorld world) {
        if (!(entity instanceof SchrodingerCubeEntity)) {
            return;
        }
        SchrodingerCubeEntity cube = (SchrodingerCubeEntity) entity;
        LinkedGelCoatings data = of(world);
        CompoundNBT entry = data.pending.remove(cube.func_110124_au().toString());
        if (entry != null) {
            if (entry.func_186855_b("Partner")
                && entry.func_186857_a("Partner").equals(((SchrodingerLinkAccessor) cube).sableprops$linkedCubeId())) {
                ((PropAccess) cube).sableprops$setCoating(GelCoating.decode(entry));
            }
            data.func_76185_a();
        }
    }

    private static LinkedGelCoatings of(ServerWorld world) {
        return world.func_217481_x().func_215752_a(LinkedGelCoatings::new, NAME);
    }

    @Override
    public void func_76184_a(CompoundNBT nbt) {
        for (String id : nbt.func_150296_c()) {
            pending.put(id, nbt.func_74775_l(id));
        }
    }

    @Override
    public CompoundNBT func_189551_b(CompoundNBT nbt) {
        pending.forEach(nbt::func_218657_a);
        return nbt;
    }
}
