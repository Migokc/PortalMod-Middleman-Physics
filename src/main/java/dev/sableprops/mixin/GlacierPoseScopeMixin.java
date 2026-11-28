package dev.sableprops.mixin;

import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

/** Marker for the final pose-query wrapper installed by SableMixinPlugin. */
@Mixin(value = Entity.class, remap = false)
abstract class GlacierPoseScopeMixin {}
