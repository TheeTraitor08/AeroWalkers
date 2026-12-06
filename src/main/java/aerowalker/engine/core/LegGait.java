package aerowalker.engine.core;

public record LegGait(boolean planar, double reach, double standHeight, double stride, double stepHeight, double speed) {
    public static final double PLANAR_TOLERANCE = .25;
    public static final double PLANTED_PLANAR_TOLERANCE = .6;
}
