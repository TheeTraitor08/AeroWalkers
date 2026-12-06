package aerowalker.legs;

import java.util.List;

public final class ContactSuspension {
    private ContactSuspension() {}
    public record Tuning(int stiffness, int damping, int transfer, int landing, boolean contactDrive) {
        public Tuning(int stiffness,int damping,int transfer,int landing){this(stiffness,damping,transfer,landing,true);}
        public static Tuning defaults() { return new Tuning(100,100,100,100); }
        public boolean valid() { return stiffness>=50&&stiffness<=150&&damping>=50&&damping<=150&&transfer>=0&&transfer<=150&&landing>=0&&landing<=150; }
    }

    public record Contact(double x,double y,double z,double confidence,double friction,double verticalSpeed) {}

    public record Wrench(double x,double y,double z,double tx,double ty,double tz,double support) {
        public static Wrench zero() { return new Wrench(0,0,0,0,0,0,0); }
    }
    private static double clamp(double v,double lo,double hi) { return Math.max(lo,Math.min(hi,v)); }
    private static boolean finite4(double a, double b, double c, double d) {
        return Double.isFinite(a) && Double.isFinite(b) && Double.isFinite(c) && Double.isFinite(d);
    }

    private static boolean finiteContact(Contact foot) {
        return finite4(foot.x, foot.y, foot.z, foot.confidence)
                && Double.isFinite(foot.friction) && Double.isFinite(foot.verticalSpeed);
    }
    public static double confidence(double gap) {
        if(!Double.isFinite(gap)||gap<-.12||gap>=.14)return 0;
        return gap<=.025?1:clamp((.14-gap)/.115,0,1);
    }
    public static double gain(double dt,double rate) { return dt>0&&Double.isFinite(dt)?-Math.expm1(-rate*Math.min(dt,.05)):0; }
    public static double gyro(double power,boolean supported) {
        if(!Double.isFinite(power))power=0;
        return clamp((supported?.65:0)+Math.max(0,power),0,2);
    }

    public static double rollPitchScale(Tuning tuning) {
        if (tuning == null || !tuning.valid()) tuning = Tuning.defaults();
        return .18 + .22 * tuning.transfer / 100.0;
    }

    public static Wrench solve(List<Contact> feet,int legCount,double mass,double gravity,double dt,
                               double heightError,double verticalSpeed,double slope,double supportScale,
                               double plannedSupport,double requestedX,double requestedZ,Tuning tuning) {
        if(feet.isEmpty()||legCount<1||mass<=0||gravity<0||dt<=0||(!finite4(mass, gravity, dt, heightError) || !finite4(verticalSpeed, slope, supportScale, plannedSupport) || !Double.isFinite(requestedX) || !Double.isFinite(requestedZ)))return Wrench.zero();
        if(tuning==null||!tuning.valid())tuning=Tuning.defaults();
        dt=Math.min(dt,.05);
        int n=feet.size();double[] weights=new double[n],base=new double[n];
        double quality=0,load=0,radius2=.25;
        for(int i=0;i<n;i++) {
            Contact f=feet.get(i);
            if(!finiteContact(f))continue;
            double q=clamp(f.confidence,0,1);quality+=q;

            base[i]=q*clamp(1-.20*(f.verticalSpeed-verticalSpeed),.4,1.6);load+=base[i];
            radius2=Math.max(radius2,f.x*f.x+f.z*f.z);
        }
        if(load<=1e-9)return Wrench.zero();
        double support=clamp(quality/Math.max(1,Math.ceil(legCount/2.0)),0,1)*clamp(supportScale,0,1);

        for(int i=0;i<n;i++)weights[i]=base[i]/load;
        for(int iter=0;iter<16;iter++) {
            double cx=0,cz=0;
            for(int i=0;i<n;i++)if(base[i]>0){cx+=weights[i]*feet.get(i).x;cz+=weights[i]*feet.get(i).z;}
            double sum=0;
            for(int i=0;i<n;i++)if(base[i]>0){Contact f=feet.get(i);weights[i]=Math.max(0,weights[i]-.30*(cx*f.x+cz*f.z)/(radius2*n));sum+=weights[i];}
            if(sum<1e-9){for(int i=0;i<n;i++)weights[i]=base[i]/load;break;}
            for(int i=0;i<n;i++)weights[i]/=sum;
        }
        double transfer=.35*tuning.transfer/100.0;
        double spring=18*tuning.stiffness/100.0,damper=8.5*tuning.damping/100.0;
        double desiredVy=clamp(spring/damper*clamp(heightError,-1.5,1.5)+4*clamp(slope,-2,2)/damper,-1.5,3.0);
        double accel=clamp(gravity+damper*(desiredVy-verticalSpeed),0,Math.max(18,3*gravity));

        double verticalSupport=clamp(quality,0,1);
        double normal=mass*dt*verticalSupport*accel;
        double ratio=clamp(support/Math.max(1e-6,plannedSupport),0,1);
        double hx=requestedX*ratio,hz=requestedZ*ratio;
        double ix=0,iy=0,iz=0,tx=0,ty=0,tz=0;
        for(int i=0;i<n;i++)if(base[i]>0){
            Contact f=feet.get(i);double w=weights[i]*(1-transfer)+base[i]/load*transfer;
            double fy=normal*w,fx=hx*w,fz=hz*w;
            double h=Math.hypot(fx,fz),max=clamp(f.friction,0,2)*fy;
            if(h>max&&h>1e-9){fx*=max/h;fz*=max/h;}
            ix+=fx;iy+=fy;iz+=fz;
            tx+=f.y*fz-f.z*fy;ty+=f.z*fx-f.x*fz;tz+=f.x*fy-f.y*fx;
        }
        return new Wrench(ix,iy,iz,tx,ty,tz,verticalSupport);
    }

    public static double landing(double prior,double impact,double height,int absorption,double dt) {
        if(!finite4(prior, impact, height, dt)||height<=0)return 0;
        double target=MotionProfile.landingCompression(impact,height)*clamp(absorption,0,150)/100.0;
        return Math.max(target,Math.max(0,prior)*Math.exp(-Math.max(0,dt)*5));
    }
}
