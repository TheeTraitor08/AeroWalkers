package aerowalker.engine.walker;

 
final class ProjectedBodyMotion {
    private ProjectedBodyMotion() {}
    record Target(double roll,double pitch,double bob) {}
    static double clamp(double x,double lo,double hi){return Math.max(lo,Math.min(hi,x));}
    static double smooth(double x){x=clamp(x,0,1);return x*x*(3-2*x);}
     
    static double swingLoad(double phase){
        return 1-smooth(phase/.23)*smooth((1-phase)/.28);
    }
    static double planarLimit(double limit,double height,double offPlane){
        double factor=Math.abs(offPlane);
        return factor<.001?limit:Math.min(limit,.32/(Math.max(1,height)*factor));
    }
    static Target target(double lateral,double longitudinal,double unloaded,double stand,double transfer,
                         double activity,double rollLimit,double pitchLimit){
        double gain=1.10+.35*clamp(transfer,0,1.5);
        return new Target(clamp(.19*lateral*gain*activity,-rollLimit,rollLimit),
            clamp(-.15*longitudinal*gain*activity,-pitchLimit,pitchLimit),
            -Math.min(.27,.052*stand)*clamp(unloaded,0,1)*activity);
    }
    static double follow(double current,double target,double blend,double maxStep){
        return current+clamp((target-current)*blend,-maxStep,maxStep);
    }
     
    static double terrainPace(double rise,double run,double stand){
        if(!Double.isFinite(rise)||!Double.isFinite(run)||rise<=.08)return 1;
        double grade=rise/Math.max(Math.max(.35,.12*stand),run);
        return 1-.48*smooth((grade-.12)/.95);
    }
}
