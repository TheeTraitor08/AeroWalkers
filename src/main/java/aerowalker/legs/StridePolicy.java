package aerowalker.legs;

public final class StridePolicy {
    private StridePolicy() {}
    public static double minimumTravel(double stride, double halfStride) {
        return Math.max(.12, Math.min(.48 * Math.max(.25, stride), .8 * Math.max(.15, halfStride)));
    }
    public static boolean meaningful(double dx, double dy, double dz, double minimum) {
        return Math.hypot(dx, dz) >= minimum || Math.abs(dy) >= .22;
    }
    public static boolean retainPlanted(boolean groundWalking, boolean idle, boolean grounded, boolean parked) {
        return groundWalking && idle && grounded && !parked;
    }
    public static boolean walkingProgress(double dx, double dy, double dz, double minimum,
                                          double headingX, double headingZ) {
        double horizontal = Math.hypot(dx, dz);
        if (!Double.isFinite(horizontal) || !Double.isFinite(dy)) return false;
        double required = Math.abs(dy) > .25 ? Math.max(.18, minimum * .65) : minimum;
        if (horizontal < required) return false;
        double heading = Math.hypot(headingX, headingZ);
        return heading < 1e-6 || (dx * headingX + dz * headingZ) / heading >= required * .35;
    }
    public static double downhillAllowance(double standingHeight, double drop) {
        return Math.max(0, Math.min(Math.max(0, drop), .55 * Math.max(0, standingHeight)));
    }
    public static boolean retryTarget(long tick, long retryAt, double horizontalDistance, double verticalDistance) {
        return tick >= retryAt || horizontalDistance >= .45 || Math.abs(verticalDistance) >= .35;
    }
    public static int duration(double distance, double speed, double paced, double size) {
        double seconds = Math.max(distance / Math.max(.1, speed), paced);
        return (int)Math.max(5, Math.min(Math.max(5, Math.round(18 * size)), Math.round(seconds * 20)));
    }
    public static double sampleTime(long tick, double previous, double dt) {
        double base = Double.isFinite(previous) ? Math.max(tick, previous) : tick;
        double seconds = Double.isFinite(dt) && dt > 0 ? Math.min(dt,.05) : 0;
        return Math.min(tick+1.0,base+seconds*20);
    }

    public static double travelBudget(double x, double y, double z, double dx, double dz, double reach) {
        double length = Math.hypot(dx, dz);
        if (length < 1e-8) return Double.POSITIVE_INFINITY;
        dx /= length; dz /= length;
        double along = x * dx + z * dz;
        double across2 = Math.max(0, x*x + z*z - along*along);
        double remaining = reach*reach - y*y - across2;
        if (remaining < 0) return along < 0 ? Math.max(0,-along) : 0;
        return Math.max(0, Math.sqrt(remaining) - along);
    }
    public static double supportedHeight(double planned, double reachCap, double compressionFloor) {
        if (!Double.isFinite(planned)) return 0;
        return Math.max(compressionFloor, Math.min(planned, reachCap));
    }
    public static double walkingHeight(double reach,double horizontal,double requested,double stride) {
        if(!Double.isFinite(reach)||reach<=0)return .5;
        double reserve=Math.min(.30*reach,Math.max(.12, .55*Math.max(0,stride)));
        double limit=extensionHeight(reach,horizontal,reserve);
        return Math.min(requested,Math.max(0,limit));
    }
    public static double extensionHeight(double reach, double horizontal, double reserve) {
        double r = Math.max(0, reach * .985);
        double h = Math.max(0, horizontal) + Math.max(0, reserve);
        return Math.sqrt(Math.max(0, r*r-h*h));
    }
    public static double reachableHeight(double planned, double reachCap, double compressionFloor) {
        return Math.min(reachCap, supportedHeight(planned, reachCap, compressionFloor));
    }
    public static double resumeSpeed(double prior, double desired, double cap) {
        if (!Double.isFinite(prior)) prior=0;
        double target=Math.max(0, Math.min(desired,cap));
        return Math.min(cap, target <= prior ? target : Math.min(target,prior+.16));
    }
    public static double compressionAllowance(double standingHeight) {
        return Math.max(.12, Math.min(.45, .12 * Math.max(.5, standingHeight)));
    }
    public static double predictedGround(double planted, double ahead, double height, boolean groundWalking) {
        if (!groundWalking) return .5 * planted + .5 * ahead;
        return planted + Math.max(-.55*height,Math.min(.25*height,.65*(ahead-planted)));
    }
    public static boolean recoveryDue(int blocked, double drift, boolean reachable) {
        return blocked >= 4 || drift > .35 || !reachable;
    }
    public static double speedLimit(double budget) {

        return Math.max(0, (budget - .04) / .18);
    }
}
