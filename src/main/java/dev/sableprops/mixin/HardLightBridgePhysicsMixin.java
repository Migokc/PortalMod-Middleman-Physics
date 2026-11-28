package dev.sableprops.mixin;

import dev.sableprops.PhysicsProps;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "ua.axolotl.portalmodadditions.sorted.hardlightbridge.Hard_lightent", remap = false)
abstract class HardLightBridgePhysicsMixin {
    @Redirect(method = {"func_70071_h_", "collideOriented"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/World;func_72839_b(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/AxisAlignedBB;)Ljava/util/List;"))
    private List<Entity> sableprops$nativeBridgeContacts(World world, Entity excluded, AxisAlignedBB region) {
        List<Entity> entities = world.func_72839_b(excluded, region);
        entities.removeIf(PhysicsProps::active);
        return entities;
    }
}
