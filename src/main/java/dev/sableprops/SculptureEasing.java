package dev.sableprops;

import java.util.function.DoubleUnaryOperator;

public final class SculptureEasing {
    public static final SculptureEasing LINEAR = new SculptureEasing(Curve.LINEAR, Mode.IN_OUT);
    static final SculptureEasing SMOOTHSTEP = new SculptureEasing(Curve.SMOOTHSTEP, Mode.IN_OUT);
    private static final double BACK_OVERSHOOT = 1.70158;

    public enum Curve {
        LINEAR(t -> t),
        SINE(t -> 1 - Math.cos(t * Math.PI / 2)),
        QUAD(t -> t * t),
        CUBIC(t -> t * t * t),
        QUART(t -> Math.pow(t, 4)),
        QUINT(t -> Math.pow(t, 5)),
        EXPO(t -> Math.pow(2, 10 * t - 10)),
        CIRC(t -> 1 - Math.sqrt(1 - t * t)),
        BACK(t -> (BACK_OVERSHOOT + 1) * t * t * t - BACK_OVERSHOOT * t * t),
        ELASTIC(t -> -Math.pow(2, 10 * t - 10) * Math.sin((10 * t - 10.75) * (2 * Math.PI / 3))),
        BOUNCE(t -> 1 - bounceOut(1 - t)),
        SMOOTHSTEP(t -> t * t * (3 - 2 * t));

        private final DoubleUnaryOperator in;

        Curve(DoubleUnaryOperator in) {
            this.in = in;
        }

        public boolean hasDirection() {
            return this != LINEAR && this != SMOOTHSTEP;
        }
    }

    public enum Mode {
        IN, OUT, IN_OUT
    }

    public final Curve curve;
    public final Mode mode;

    public SculptureEasing(Curve curve, Mode mode) {
        this.curve = curve;
        this.mode = curve.hasDirection() ? mode : Mode.IN_OUT;
    }

    double sample(double t) {
        if (t <= 0 || t >= 1) {
            return Math.max(0, Math.min(1, t));
        }
        if (!curve.hasDirection() || mode == Mode.IN) {
            return curve.in.applyAsDouble(t);
        }
        if (mode == Mode.OUT) {
            return 1 - curve.in.applyAsDouble(1 - t);
        }
        if (curve == Curve.BACK) {
            double overshoot = BACK_OVERSHOOT * 1.525;
            double half = t < .5 ? 2 * t : 2 * (1 - t);
            double ease = half * half * ((overshoot + 1) * half - overshoot) / 2;
            return t < .5 ? ease : 1 - ease;
        }
        if (curve == Curve.ELASTIC) {
            double wave = Math.sin((20 * t - 11.125) * (2 * Math.PI / 4.5));
            return t < .5 ? -Math.pow(2, 20 * t - 10) * wave / 2 : Math.pow(2, -20 * t + 10) * wave / 2 + 1;
        }
        return t < .5 ? curve.in.applyAsDouble(2 * t) / 2 : 1 - curve.in.applyAsDouble(2 * (1 - t)) / 2;
    }

    static SculptureEasing read(String curve, String mode) {
        Curve selected;
        try {
            selected = Curve.valueOf(curve);
        } catch (IllegalArgumentException ignored) {
            return LINEAR;
        }
        Mode direction;
        try {
            direction = Mode.valueOf(mode);
        } catch (IllegalArgumentException ignored) {
            direction = Mode.IN_OUT;
        }
        return new SculptureEasing(selected, direction);
    }

    private static double bounceOut(double t) {
        double divisor = 2.75;
        double offset = 0;
        if (t >= 2.5 / divisor) {
            t -= 2.625 / divisor;
            offset = .984375;
        } else if (t >= 2 / divisor) {
            t -= 2.25 / divisor;
            offset = .9375;
        } else if (t >= 1 / divisor) {
            t -= 1.5 / divisor;
            offset = .75;
        }
        return 7.5625 * t * t + offset;
    }
}
