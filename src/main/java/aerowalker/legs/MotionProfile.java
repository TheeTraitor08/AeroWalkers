package aerowalker.legs;

public final class MotionProfile {
    private MotionProfile() {}
    private static double unit(double t) { return Double.isFinite(t) ? Math.max(0, Math.min(1, t)) : 0; }
    public static double swingTravel(double t) { t=unit(t); return t*t*t*(10+t*(-15+6*t)); }
    public static double swingLift(double t) {
        t=unit(t);

        return t < .38 ? swingTravel(t/.38) : 1-swingTravel((t-.38)/.62);
    }
    public static double stairTravel(double t) { return swingTravel((unit(t)-.30)/.44); }
    public static double stairY(double t,double from,double to,double lift) {
        t=unit(t); double top=Math.max(from,to)+Math.max(0,lift);
        if(t<.30)return from+(top-from)*swingTravel(t/.30);
        if(t<=.74)return top;
        return top+(to-top)*swingTravel((t-.74)/.26);
    }
    public static double safeFallSpeed(double gap,double gravity,double dt) {
        if(!Double.isFinite(gap+gravity+dt)||dt<=0)return 0;
        return Math.max(0,gap-.004)/dt-Math.max(0,gravity)*dt;
    }
    public static boolean soleContact(double gap,double error) {
        return Double.isFinite(gap)&&Double.isFinite(error)&&gap>=-.08&&gap<=.09&&error<=.35;
    }
    public static boolean landingContact(double gap, double error) {
        return Double.isFinite(gap) && Double.isFinite(error) && gap >= -.22 && gap <= .30 && error <= .45;
    }


    public static final double HUMAN_LEG_LENGTH = .80;
    public static final double HUMAN_JUMP_HEIGHT = .35;
    public static final double WALKER_JUMP_MULTIPLIER = 1.4;
    public static double jumpHeight(double legLength,double charge,boolean powered) {
        if (!Double.isFinite(legLength) || legLength <= 0) return 0;
        double full = legLength * (HUMAN_JUMP_HEIGHT / HUMAN_LEG_LENGTH) * WALKER_JUMP_MULTIPLIER;

        return full * (.20 + .80 * unit(charge)) * (powered ? 1.8 : 1);
    }
    public static double landingCompression(double speed, double height) {
        if (!Double.isFinite(speed) || !Double.isFinite(height) || speed <= 1 || height <= 0) return 0;
        return Math.min(.15*height, (speed-1)*.045);
    }
    public static double blendAngle(double prior, double target, double dt, double rate) {
        if (!Double.isFinite(target)) return Double.isFinite(prior)?prior:0;
        if (!Double.isFinite(prior)) return target;
        if (!Double.isFinite(dt) || dt<=0) return prior;
        double error=target-prior;
        double max=Math.max(0,rate)*dt;
        return prior+Math.max(-max, Math.min(max,error*(1-Math.exp(-60*dt))));
    }
}
