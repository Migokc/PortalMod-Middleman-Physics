package dev.sableprops;

import java.util.List;
import net.minecraft.util.Direction;

final class PistonMeshProbe {
    static void check() {
        for (double length : new double[]{.1, 1, 3.5, 8, 16, 17.25, 32, 161}) {
            List<PistonMesh.Span> spans = PistonMesh.slices(length, 16, 0, 8, 2, true);
            double end = 0;
            for (PistonMesh.Span span : spans) {
                exact(end, span.from, "No UV repeat gaps");
                exact(span.to - span.from, Math.abs(span.uvTo - span.uvFrom), "UVs must retain pixel density");
                if (span.uvTo >= span.uvFrom || span.uvFrom > 16 || span.uvTo < 0) throw new AssertionError("Mirrored rod UVs must stay inside beam sprite");
                end = span.to;
            }
            exact(length, end, "UV spans must cover geometry");
            exact(16, spans.get(0).uvFrom, "Green rod cap pinned to geometry top");
            exact(0, spans.get(spans.size() - 1).uvTo, "Dark green rod cap pinned to geometry bottom");
        }
        List<PistonMesh.Span> partial = PistonMesh.slices(19.5, 16, 0, 8, 2, true);
        PistonMesh.Span lastBody = partial.get(partial.size() - 2);
        exact(2, lastBody.uvTo, "Rod repetition phase stays anchored at bottom");
        for (String name : new String[]{"r1", "r2"}) {
            boolean cap = false;
            for (PistonMesh.Quad quad : PistonMesh.build(name, 1, 2)) {
                if (quad.side != Direction.NORTH) continue;
                double minY = Double.POSITIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
                double minV = Double.POSITIVE_INFINITY, maxV = Double.NEGATIVE_INFINITY;
                for (double[] vertex : quad.vertices) {
                    minY = Math.min(minY, vertex[1] * 16); maxY = Math.max(maxY, vertex[1] * 16);
                    minV = Math.min(minV, vertex[4]); maxV = Math.max(maxV, vertex[4]);
                }
                cap |= Math.abs(minY - 24) < 1e-7 && Math.abs(maxY - 32) < 1e-7
                    && Math.abs(minV - 8) < 1e-7 && Math.abs(maxV - 16) < 1e-7;
            }
            if (!cap) throw new AssertionError(name + " must preserve the updated eight-pixel top section");
        }
        for (String name : new String[]{"foot", "head", "r1", "r2"}) {
            for (double width : new double[]{.1, .4, 1, 2}) {
                for (PistonMesh.Quad quad : PistonMesh.build(name, width, name.startsWith("r") ? 3.31 : 1)) {
                    double[] a = quad.vertices[0], b = quad.vertices[1], c = quad.vertices[2];
                    double nx = (b[1]-a[1])*(c[2]-a[2])-(b[2]-a[2])*(c[1]-a[1]);
                    double ny = (b[2]-a[2])*(c[0]-a[0])-(b[0]-a[0])*(c[2]-a[2]);
                    double nz = (b[0]-a[0])*(c[1]-a[1])-(b[1]-a[1])*(c[0]-a[0]);
                    if (nx*quad.side.func_82601_c()+ny*quad.side.func_96559_d()+nz*quad.side.func_82599_e() <= 0)
                        throw new AssertionError("Piston face winding must point outward");
                    for (int i = 0; i < 4; i++) {
                        double[] v = quad.vertices[i], w = quad.vertices[(i + 1) % 4];
                        double geometry = Math.sqrt(Math.pow(v[0]-w[0],2)+Math.pow(v[1]-w[1],2)+Math.pow(v[2]-w[2],2))*16;
                        double texture = Math.abs(v[3]-w[3])+Math.abs(v[4]-w[4]);
                        exact(geometry, texture, "Every emitted patch must retain pixel density");
                        if (v[3] < 0 || v[3] > 16 || v[4] < 0 || v[4] > 16) throw new AssertionError("UVs escaped atlas sprite");
                    }
                }
            }
        }
    }
    private static void exact(double expected, double actual, String reason) {
        if (Math.abs(expected-actual) > 1e-7) throw new AssertionError(reason + ": " + expected + " vs " + actual);
    }
}
