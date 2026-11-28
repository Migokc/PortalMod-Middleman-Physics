package dev.sableprops;

import java.awt.geom.Area;
import java.util.List;

final class PortalCoatingFit {
    static final double CLEARANCE = .005;
    static final double PLANE_TOLERANCE = .004;

    private PortalCoatingFit() {}

    static double offset(List<Layer> layers) {
        if (layers.isEmpty()) {
            return 0;
        }
        double exposed = Double.NEGATIVE_INFINITY;
        for (Layer layer : layers) {
            exposed = Math.max(exposed, layer.depth);
        }
        Area unsupported = new Area(LinkedPortalFit.aperture(0, 0));
        for (Layer layer : layers) {
            if (samePlane(layer.depth, exposed)) {
                unsupported.subtract(layer.footprint);
            }
        }
        return unsupported.isEmpty() ? exposed + CLEARANCE : Double.NaN;
    }

    static boolean samePlane(double a, double b) {
        return Math.abs(a - b) <= PLANE_TOLERANCE;
    }

    static final class Layer {
        final Area footprint;
        final double depth;

        Layer(Area footprint, double depth) {
            this.footprint = footprint;
            this.depth = depth;
        }
    }
}
