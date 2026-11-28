package dev.sableprops.mixin;

import java.util.List;
import net.mcreator.portalmodmod.block.PanelLinkedBlocks.Link;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = "net.mcreator.portalmodmod.block.PanelLinkedBlocks", remap = false)
public interface PanelLinksAccess {
    @Accessor("links")
    List<Link> sableprops$links();

    @Accessor("nextId")
    int sableprops$nextId();

    @Accessor("nextId")
    void sableprops$nextId(int id);
}
