package aerowalker.legs;

import aerowalker.engine.walker.BuiltLeg;
import java.util.Map;
import java.util.WeakHashMap;

public final class RigidPoseBlend {
    private RigidPoseBlend() {}
    private static final Map<BuiltLeg,double[]> POSES = new WeakHashMap<>();
    public static void reset(BuiltLeg leg) { POSES.remove(leg); leg.lastAppliedAngles=null; }
    public static double[] sample(BuiltLeg leg, double dt, boolean planted) {
        double[] q=POSES.get(leg);
        if(q==null || q.length!=leg.angles.length || leg.prevDesired==null) {
            q=leg.angles.clone(); POSES.put(leg,q);
        }
        var fixed=OffsetterSettings.mask(leg);
        for(int i=0;i<q.length;i++) {
            if(leg.dynamicFoot()&&i==q.length-1)q[i]=leg.angles[i];
            else if(fixed.get(i)) q[i]=leg.restOffsets[i];
            else if(planted) q[i]=leg.angles[i];
            else q[i]=MotionProfile.blendAngle(q[i],leg.angles[i],dt,16);
        }
        return q;
    }
}
