package dev.sableprops.mixin;

import java.util.UUID;
import org.lex.apertureprops.entity.SchrodingerCubeEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = "org.lex.apertureprops.entity.SchrodingerCubeEntity", remap = false)
public interface SchrodingerLinkAccessor {
    @Accessor("linkedCubeId")
    UUID sableprops$linkedCubeId();
}
