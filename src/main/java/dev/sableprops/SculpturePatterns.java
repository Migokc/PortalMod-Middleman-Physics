package dev.sableprops;

import java.util.function.Predicate;
import net.minecraft.block.BlockState;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.portalmod.common.sorted.panel.PanelBlock;
import net.portalmod.common.sorted.panel.PanelState;

final class SculpturePatterns {
    // IDs 1 and 2 are kept for the existing format. ID 1 was already the four-tile pattern.
    enum Layout {
        SINGLE(1, 1), SQUARE(2, 2), VERTICAL_PAIR(1, 2), HORIZONTAL_PAIR(2, 1);

        final int width, height;

        Layout(int width, int height) {
            this.width = width;
            this.height = height;
        }

        static Layout of(int id) {
            return id == 1 ? SQUARE : id == 2 ? VERTICAL_PAIR : id == 3 ? HORIZONTAL_PAIR : SINGLE;
        }

        int width(Direction side) {
            return side.func_176740_k() == Direction.Axis.X ? height : width;
        }

        int height(Direction side) {
            return side.func_176740_k() == Direction.Axis.X ? width : height;
        }

        Layout next() {
            switch (this) {
                case SINGLE: return VERTICAL_PAIR;
                case VERTICAL_PAIR: return HORIZONTAL_PAIR;
                case HORIZONTAL_PAIR: return SQUARE;
                default: return SINGLE;
            }
        }
    }

    private SculpturePatterns() {}

    static boolean supports(BlockState donor) {
        return donor != null && donor.func_235901_b_(PanelBlock.STATE) && donor.func_235901_b_(PanelBlock.AXIS);
    }

    static BlockState appearance(BlockState donor, Layout layout, Direction side, int u, int v) {
        PanelState state = state(layout, side, u, v);
        return state.isSingle() || !supports(donor) ? null
            : donor.func_206870_a(PanelBlock.STATE, state).func_206870_a(PanelBlock.AXIS, axis(side));
    }

    static PanelState state(Layout layout, Direction side, int u, int v) {
        Direction.Axis normal = side.func_176740_k();
        if (layout == Layout.SINGLE) {
            return PanelState.SINGLE;
        }
        int column = normal == Direction.Axis.X ? v : u;
        int row = normal == Direction.Axis.X ? u : v;
        if (layout == Layout.VERTICAL_PAIR) {
            return PanelState.doubleState(row == 0);
        }
        if (layout == Layout.HORIZONTAL_PAIR) {
            return PanelState.doubleState(column == 0);
        }
        if (normal == Direction.Axis.Y) {
            // PortalMod's floor panels connect east from the left tile and north from the bottom tile.
            return PanelState.floorState(v == 1, u == 0);
        }
        // A wall panel's axis is along the row, perpendicular to the visible side.
        return PanelState.wallState(row == 0, normal == Direction.Axis.Z ? column == 0 : column == 1);
    }

    static Direction.Axis axis(Direction side) {
        return side.func_176740_k() == Direction.Axis.Z ? Direction.Axis.X : Direction.Axis.Z;
    }

    static Direction source(Layout layout, Direction side) {
        return (layout == Layout.VERTICAL_PAIR || layout == Layout.HORIZONTAL_PAIR) && side.func_176740_k() == Direction.Axis.Y
            ? Direction.NORTH : side;
    }

    static int turns(Layout layout, Direction side) {
        return layout != Layout.HORIZONTAL_PAIR ? 0 : side.func_176740_k() == Direction.Axis.X ? 3 : 1;
    }

    static SculptureSquare fit(Layout layout, SculptureSquare clicked, int earlierRow, AxisAlignedBB box,
        Predicate<SculptureSquare> available) {
        int width = layout.width(clicked.side);
        int height = layout.height(clicked.side);
        int maxU = clicked.width(box) - width;
        int maxV = clicked.height(box) - height;
        for (int row : new int[] {earlierRow, clicked.v, clicked.v - 1}) {
            if (row < 0 || row > maxV || clicked.v < row || clicked.v >= row + height) {
                continue;
            }
            for (int column : new int[] {clicked.u, clicked.u - 1}) {
                if (column >= 0 && column <= maxU && clicked.u < column + width
                    && fits(clicked.side, column, row, width, height, available)) {
                    return new SculptureSquare(clicked.side, column, row);
                }
            }
        }
        return null;
    }

    private static boolean fits(Direction side, int startU, int startV, int width, int height, Predicate<SculptureSquare> available) {
        for (int v = startV; v < startV + height; v++) {
            for (int u = startU; u < startU + width; u++) {
                if (!available.test(new SculptureSquare(side, u, v))) {
                    return false;
                }
            }
        }
        return true;
    }
}
