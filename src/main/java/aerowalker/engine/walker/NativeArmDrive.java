package aerowalker.engine.walker;

import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.legs.LegSettings;
import aerowalker.legs.OffsetterSettings;
import aerowalker.legs.SupportLaw;
import dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.*;

public final class NativeArmDrive {
    private NativeArmDrive() {}
    private static final Set<ConstraintJointAxis> LOCKED = EnumSet.of(
            ConstraintJointAxis.LINEAR_X, ConstraintJointAxis.LINEAR_Y, ConstraintJointAxis.LINEAR_Z,
            ConstraintJointAxis.ANGULAR_Y, ConstraintJointAxis.ANGULAR_Z);
    private static final Map<WalkerCoreBlockEntity, Map<BuiltLeg, Arm>> LIVE = new WeakHashMap<>();
    private static final class Motor {
        final ServerSubLevel parent, child;
        final GenericConstraintHandle handle;
        final Vector3d axis;
        double target;
        SupportLaw.Gains gains;
        Motor(ServerSubLevel parent, ServerSubLevel child, GenericConstraintHandle handle, Vector3d axis) {
            this.parent=parent; this.child=child; this.handle=handle; this.axis=axis;
            target=measured(this);
        }
    }
    private record Arm(List<Motor> motors) {}

    private static Vector3d vec(Vec3 v) { return new Vector3d(v.x,v.y,v.z); }
    private static ServerSubLevel body(ServerSubLevelContainer c, UUID id) {
        return c.getSubLevel(id) instanceof ServerSubLevel s && !ConstraintGuard.empty(s) ? s : null;
    }
    private static double measured(Motor m) {
        Quaterniond q=new Quaterniond(m.parent.logicalPose().orientation()).conjugate().mul(m.child.logicalPose().orientation());
        double along=q.x*m.axis.x+q.y*m.axis.y+q.z*m.axis.z;
        return aerowalker.legs.ArmMotorPolicy.twist(along,q.w);
    }
    private static boolean valid(Arm arm, BuiltLeg b) {
        if(arm==null||arm.motors.size()!=b.joints.size())return false;
        for(int i=0;i<arm.motors.size();i++) {
            Motor m=arm.motors.get(i); double[] a=b.restAxes[i];
            if(!m.handle.isValid()||m.parent.isRemoved()||m.child.isRemoved()||
               !m.parent.getUniqueId().equals(b.joints.get(i).parent)||!m.child.getUniqueId().equals(b.joints.get(i).child)||
               m.axis.distanceSquared(new Vector3d(a[0],a[1],a[2]).normalize())>1e-10)return false;
        }
        return true;
    }
    private static void remove(Arm a) {
        if(a!=null)for(Motor m:a.motors)if(m.handle.isValid())m.handle.remove();
    }
    public static void release(WalkerCoreBlockEntity c) {
        var arms=LIVE.remove(c); if(arms!=null)arms.values().forEach(NativeArmDrive::remove);
    }
    public static boolean active(WalkerCoreBlockEntity c, BuiltLeg b) {
        var arms=LIVE.get(c); return arms!=null&&valid(arms.get(b),b);
    }
    public static Set<UUID> bodies(WalkerCoreBlockEntity c) {
        Set<UUID> result=new HashSet<>();
        for(var l:c.legs)if(l.arm&&active(c,l.built))result.addAll(l.built.segments);
        return result;
    }
    public static double actualAngle(WalkerCoreBlockEntity c,BuiltLeg b,int i) {
        var arms=LIVE.get(c); var a=arms==null?null:arms.get(b);
        if(a==null||!valid(a,b)||i<0||i>=a.motors.size())return b.angles[i];
        var m=a.motors.get(i);double value=measured(m);return Double.isFinite(value)?value:b.angles[i];
    }


    public static void prepare(WalkerCoreBlockEntity c, ServerSubLevel hull) {
        if(!(c.getLevel() instanceof ServerLevel level))return;
        var container=SubLevelContainer.getContainer(level);if(container==null)return;
        var arms=LIVE.computeIfAbsent(c,k->new IdentityHashMap<>());
        var iterator=arms.entrySet().iterator();
        while(iterator.hasNext()) {
            var e=iterator.next(); BuiltLeg b=e.getKey();
            boolean keep=c.legs.stream().anyMatch(l->l.arm&&!l.damaged&&l.built==b);
            if(!keep||!valid(e.getValue(),b)) {
                if(!keep&&c.legs.stream().anyMatch(l->l.built==b)) {
                    for(int i=0;i<b.angles.length&&i<e.getValue().motors.size();i++) {
                        double q=measured(e.getValue().motors.get(i));if(Double.isFinite(q))b.angles[i]=q;
                    }
                    b.prevDesired=null;b.prevDesiredRot=null;
                    aerowalker.legs.RigidPoseBlend.reset(b);
                }
                remove(e.getValue());iterator.remove();
            }
        }
        double gravity=DimensionPhysicsData.getGravity(level).length();
        for(var leg:c.legs) {
            if(!leg.arm||leg.damaged)continue;
            BuiltLeg b=leg.built;
            Arm a=arms.get(b);
            if(a==null) {
                a=create(container,b);
                if(a==null)continue;
                arms.put(b,a);
                b.prevDesired=null;b.prevDesiredRot=null;
            }
            double downstream=0, reach=0;
            for(int i=a.motors.size()-1;i>=0;i--) {
                Motor m=a.motors.get(i);
                var mass=m.child.getSelfMassTracker();
                double own=mass==null||mass.isInvalid()?1:mass.getMass();
                if(!Double.isFinite(own)||own<=0)own=1;
                downstream+=own;
                double inertia=mass==null||mass.isInvalid()?own:mass.getInertiaTensor().transform(m.axis,new Vector3d()).dot(m.axis);
                if(!Double.isFinite(inertia)||inertia<=0)inertia=own;
                double[] p=b.restPivots[i], end=i+1<b.restPivots.length?b.restPivots[i+1]:b.restFoot;
                reach+=Math.sqrt(Math.pow(end[0]-p[0],2)+Math.pow(end[1]-p[1],2)+Math.pow(end[2]-p[2],2));
                m.gains=SupportLaw.nativeGains(64,gravity,0,downstream,inertia,Math.max(reach,Math.sqrt(inertia/own)),false);
            }
        }
    }

    private static Arm create(ServerSubLevelContainer container,BuiltLeg b) {
        if(b.joints.isEmpty()||b.joints.size()!=b.segments.size()||b.joints.size()!=b.angles.length)return null;
        List<Motor> motors=new ArrayList<>();
        boolean complete=false;
        try {
            for(int i=0;i<b.joints.size();i++) {
                var j=b.joints.get(i);var parent=body(container,j.parent);var child=body(container,j.child);
                double[] a=b.restAxes[i];var axis=new Vector3d(a[0],a[1],a[2]);
                if(parent==null||child==null||parent==child||!axis.isFinite()||axis.lengthSquared()<1e-9)return null;
                axis.normalize();var frame=new Quaterniond().rotationTo(new Vector3d(1,0,0),axis);
                GenericConstraintHandle h=container.physicsSystem().getPipeline().addConstraint(parent,child,
                        new GenericConstraintConfiguration(vec(j.parentPlot),vec(j.childPlot),frame,new Quaterniond(frame),LOCKED));
                if(h==null||!h.isValid())return null;
                motors.add(new Motor(parent,child,h,axis));
                h.setContactsEnabled(false);
            }
            complete=true;return new Arm(motors);
        } catch(RuntimeException ex) {return null;}
        finally {if(!complete)remove(new Arm(motors));}
    }


    public static boolean drive(WalkerCoreBlockEntity c,LegRuntime l,double dt) {
        if(!l.arm||l.damaged)return false;
        var b=l.built;var arms=LIVE.get(c);var arm=arms==null?null:arms.get(b);
        if(arm==null)return false;
        if(!valid(arm,b))return true;
        for(int i=0;i<arm.motors.size();i++) {
            Motor m=arm.motors.get(i);var gains=m.gains;if(gains==null)continue;
            var joint=c.getLevel().getBlockEntity(BlockPos.containing(b.joints.get(i).parentPlot));
            var limits=LegSettings.limits(joint);double lo=limits.min(),hi=limits.max(),want=b.angles[i];
            if(OffsetterSettings.fixed(b,i)){lo=hi=want=b.restOffsets[i];}
            else if(b.dynamicFoot()&&i==b.angles.length-1){lo=hi=want=0;}
            double angle=measured(m);
            if(!Double.isFinite(angle))continue;
            m.target=aerowalker.legs.ArmMotorPolicy.target(m.target,angle,want,lo,hi,dt,LegSettings.jointSpeed(joint));
            double margin=hi-lo<.001?.0005:0;
            m.handle.setLimit(ConstraintJointAxis.ANGULAR_X,lo-margin,hi+margin);
            m.handle.setMotor(ConstraintJointAxis.ANGULAR_X,m.target,gains.stiffness(),gains.damping(),true,gains.torque());
        }
        return true;
    }
}
