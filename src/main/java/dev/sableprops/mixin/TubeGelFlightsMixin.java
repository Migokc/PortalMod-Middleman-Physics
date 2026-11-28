package dev.sableprops.mixin;

import dev.sableprops.TubeGelWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.block.TubeGelFlights", remap = false)
abstract class TubeGelFlightsMixin implements TubeGelWorld {
    @Shadow @Final private World world;

    @Override
    public World sableprops$world() {
        return world;
    }
}
