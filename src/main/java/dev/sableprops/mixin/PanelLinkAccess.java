package dev.sableprops.mixin;

import net.mcreator.portalmodmod.block.PanelLinkedBlocks.Link;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.block.PanelLinkedBlocks$Link", remap = false)
public interface PanelLinkAccess {
    @Accessor("id")
    int sableprops$id();

    @Invoker("<init>")
    static Link sableprops$create(int id, BlockState state, double[] local) {
        throw new AssertionError();
    }

    @Accessor("realOffset")
    BlockPos sableprops$realOffset();

    @Accessor("realOffset")
    void sableprops$realOffset(BlockPos offset);

    @Accessor("state")
    void sableprops$state(BlockState state);
}
