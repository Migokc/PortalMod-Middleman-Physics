package dev.sableprops;

import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.util.math.vector.Vector3d;

final class LinkedPortalFit {
    static final double HALF_WIDTH = .5;
    static final double HALF_HEIGHT = 1;
    private static final double INSET = .001;
    static final double SEAM_TOLERANCE = .001;

    private LinkedPortalFit() {}

    static List<Vector3d> candidates(List<Rectangle2D.Double> support, double x, double y) {
        Set<Double> across = new LinkedHashSet<>();
        Set<Double> up = new LinkedHashSet<>();
        across.add(x);
        up.add(y);
        for (Rectangle2D.Double face : support) {
            across.add(face.getMinX() + HALF_WIDTH);
            across.add(face.getMaxX() - HALF_WIDTH);
            up.add(face.getMinY() + HALF_HEIGHT);
            up.add(face.getMaxY() - HALF_HEIGHT);
        }
        List<Vector3d> result = new ArrayList<>();
        for (double u : across) {
            for (double v : up) {
                if (Math.abs(u - x) <= 1.5 && Math.abs(v - y) <= 1.5) {
                    result.add(new Vector3d(u, v, 0));
                }
            }
        }
        result.sort(Comparator.comparingDouble(point -> point.func_186679_c(x, y, 0)));
        return result;
    }

    static boolean covered(List<Rectangle2D.Double> support, double x, double y) {
        Area missing = new Area(aperture(x, y));
        for (Rectangle2D.Double face : support) {
            Rectangle2D.Double expanded = new Rectangle2D.Double(face.x - SEAM_TOLERANCE, face.y - SEAM_TOLERANCE,
                face.width + 2 * SEAM_TOLERANCE, face.height + 2 * SEAM_TOLERANCE);
            if (missing.intersects(expanded)) {
                missing.subtract(new Area(expanded));
            }
        }
        return missing.isEmpty();
    }

    static Rectangle2D.Double aperture(double x, double y) {
        return new Rectangle2D.Double(x - HALF_WIDTH + INSET, y - HALF_HEIGHT + INSET,
            2 * (HALF_WIDTH - INSET), 2 * (HALF_HEIGHT - INSET));
    }
}
