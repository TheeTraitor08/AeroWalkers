package aerowalker.legs;

public final class ArmMotorPolicy {
    private ArmMotorPolicy() {}
    public static double twist(double along,double w) {
        if(!Double.isFinite(along)||!Double.isFinite(w)||Math.abs(along)+Math.abs(w)<1e-12)return Double.NaN;
        return Math.atan2(2*along*w,w*w-along*along);
    }
    public static double target(double previous,double measured,double desired,double lo,double hi,double dt,double speed) {
        if(!Double.isFinite(measured))return 0;
        if(!Double.isFinite(lo)||!Double.isFinite(hi)||lo>hi)return measured;
        if(lo==hi)return lo;
        if(!Double.isFinite(previous))previous=measured;
        if(!Double.isFinite(desired))desired=measured;
        if(!Double.isFinite(dt)||dt<=0)return GaitLaw.clamp(previous,lo,hi);
        double rate=5.5*GaitLaw.clamp(Double.isFinite(speed)?speed:1,.5,1.5);
        double step=rate*Math.min(dt,.05);
        double next=previous+GaitLaw.clamp(GaitLaw.clamp(desired,lo,hi)-previous,-step,step);
        return GaitLaw.clamp(measured+GaitLaw.clamp(next-measured,-.35,.35),lo,hi);
    }
}
