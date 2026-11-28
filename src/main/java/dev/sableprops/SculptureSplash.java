package dev.sableprops;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.mcreator.portalmodmod.block.TubeGelSplat;
import net.minecraft.block.Block;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;

final class SculptureSplash {
    private SculptureSplash() {}

    static boolean coat(Sculpture.Tile tile, SculptureSquare start, Block gel) {
        AxisAlignedBB body = tile.transform().box();
        boolean changed = false;
        for (SculptureSquare square : footprint(body, start)) {
            changed |= tile.setCoat(square, gel);
        }
        if (changed) {
            tile.changed();
        }
        return changed;
    }

    static List<SculptureSquare> footprint(AxisAlignedBB body, SculptureSquare start) {
        if (!start.exists(body)) {
            return Collections.emptyList();
        }
        BlockPos origin = start.backing(body);
        List<SculptureSquare> squares = new ArrayList<>();
        for (int[] coat : TubeGelSplat.coats(origin.func_177958_n(), origin.func_177956_o(), origin.func_177952_p(),
            start.side.func_176745_a(), new TubeGelSplat.Cells() {
                @Override
                public boolean solid(int x, int y, int z) {
                    return SculptureSquare.contains(body, new BlockPos(x, y, z));
                }

                @Override
                public boolean holdsGel(int x, int y, int z) {
                    return !solid(x, y, z);
                }

                @Override
                public boolean fullFace(int x, int y, int z, int face) {
                    return SculptureSquare.exterior(body, new BlockPos(x, y, z), Direction.func_82600_a(face)) != null;
                }

                @Override
                public boolean portalled(int x, int y, int z, int face) {
                    return false;
                }
            })) {
            Direction inward = Direction.func_82600_a(coat[3]);
            BlockPos backing = new BlockPos(coat[0], coat[1], coat[2]).func_177972_a(inward);
            SculptureSquare square = SculptureSquare.exterior(body, backing, inward.func_176734_d());
            if (square != null) {
                squares.add(square);
            }
        }
        return squares;
    }
}
