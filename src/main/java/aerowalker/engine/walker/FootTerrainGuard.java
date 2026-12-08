package aerowalker.engine.walker;

import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.legs.GroundProbe;
import aerowalker.legs.MotionProfile;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

public final class FootTerrainGuard {
    private FootTerrainGuard() {}
    private static boolean active(WalkerCoreBlockEntity c) {
        return c.upright() && !c.climbing && !c.flying && !c.folded;
    }
    private static ServerSubLevel foot(WalkerCoreBlockEntity c,LegRuntime l) {
        if (!(c.getLevel() instanceof ServerLevel level) || l.built.segments.isEmpty()) return null;
        var container=SubLevelContainer.getContainer(level);
        return container!=null && container.getSubLevel(l.built.segments.getLast()) instanceof ServerSubLevel s && !s.isRemoved()?s:null;
    }
    private static Quaterniond orientation(LegRuntime l,double[] angles,Pose3dc frame) {
        var q=new Quaterniond(frame.orientation());
        for(int i=0;i<angles.length;i++) { double[] a=l.built.restAxes[i]; q.mul(new Quaterniond().fromAxisAngleRad(a[0],a[1],a[2],angles[i])); }
        return q;
    }
    private static Vec3 centre(WalkerCoreBlockEntity c,LegRuntime l,Pose3dc frame,double[] angles) {
        double[][] points=l.built.chain.forward(angles,null); double[] end=points[points.length-1];
        return frame.transformPosition(Vec3.atLowerCornerOf(c.getBlockPos()).add(end[0],end[1],end[2]));
    }
    private static Vec3 sample(Quaterniond q,Vec3 offset) {
        var v=q.transform(new Vector3d(offset.x,offset.y,offset.z));return new Vec3(v.x,v.y,v.z);
    }

    private static double exitDepth(WalkerCoreBlockEntity c,ServerSubLevel hull,LegRuntime l,Vec3 point,java.util.Set<java.util.UUID> own) {
        if(!GroundProbe.insideTerrain(c,hull,point,own,l))return 0;
        for(int i=1;i<=80;i++)if(!GroundProbe.insideTerrain(c,hull,point.add(0,i*.05,0),own,l))return i*.05;
        return Double.POSITIVE_INFINITY;
    }
    static double solePenetration(WalkerCoreBlockEntity c,ServerSubLevel hull,LegRuntime l) {
        if(!FootContactDrive.standaloneGround(c)||!c.groundPoseValid(hull)||l.arm||l.damaged||l.heldElsewhere())return 0;
        var part=foot(c,l);if(part==null)return 0;
        var own=GroundProbe.ownIds(c,hull);double depth=0;
        for(Vec3 offset:GroundProbe.supportOffsets(c,l)) {
            Vec3 sample=WalkerFrame.intoFrame(c.toSurface,c.frameScale,part.logicalPose().transformPosition(l.built.footPlot.add(offset))).add(0,.035,0);
            depth=Math.max(depth,exitDepth(c,hull,l,sample,own));
        }
        return depth;
    }
    private static boolean clearSample(WalkerCoreBlockEntity c,ServerSubLevel hull,LegRuntime l,Vec3 from,Vec3 to,java.util.Set<java.util.UUID> own,boolean sole) {
        if(!FootContactDrive.standaloneGround(c)||!GroundProbe.insideTerrain(c,hull,from,own,l))
            return (!sole||!GroundProbe.insideTerrain(c,hull,to,own,l))&&!GroundProbe.crossesSolid(c,hull,from,to,own,l);

        if(from.distanceToSqr(to)<1e-8)return true;
        if(to.y<from.y-.002||Math.hypot(to.x-from.x,to.z-from.z)>.40)return false;
        double before=exitDepth(c,hull,l,from,own),after=exitDepth(c,hull,l,to,own);
        if(!Double.isFinite(before))return false;
        if(after>0 && (to.y<=from.y+.002||after>before+.001))return false;
        boolean exited=false;
        int count=Math.max(2,(int)Math.ceil(from.distanceTo(to)/.05));
        for(int i=1;i<=count;i++) {
            boolean inside=GroundProbe.insideTerrain(c,hull,from.lerp(to,(double)i/count),own,l);
            if(inside&&exited)return false;
            if(!inside)exited=true;
        }
        return true;
    }
    public static boolean clearSole(WalkerCoreBlockEntity c,ServerSubLevel hull,LegRuntime l,double[] angles) {
        if(!active(c)||!FootContactDrive.standaloneGround(c)&&!c.groundPoseValid(hull))return true;
        var foot=foot(c,l); if(foot==null)return true;
        var frame=WalkerFrame.pose(hull.logicalPose(),c.toSurface,c.frameScale);
        Vec3 end=centre(c,l,frame,angles); var q=orientation(l,angles,frame);
        var own=GroundProbe.ownIds(c,hull);
        var offsets=GroundProbe.collisionOffsets(c,l);
        if(offsets.isEmpty()&&FootContactDrive.standaloneGround(c))offsets=java.util.List.of(Vec3.ZERO);
        for(Vec3 offset:offsets) {
            Vec3 old=WalkerFrame.intoFrame(c.toSurface,c.frameScale,foot.logicalPose().transformPosition(l.built.footPlot.add(offset)));
            Vec3 next=end.add(sample(q,offset));

            Vec3 from=old.add(0,.008,0),to=next.add(0,.008,0);
            if(!clearSample(c,hull,l,from,to,own,true))return false;
        }
        return true;
    }
    public static boolean clear(WalkerCoreBlockEntity c,ServerSubLevel hull,LegRuntime l,double[] angles) {
        if(!active(c))return true;
        if(!clearSole(c,hull,l,angles))return false;
        var frame=WalkerFrame.pose(hull.logicalPose(),c.toSurface,c.frameScale);
        var own=GroundProbe.ownIds(c,hull);

        if(c.getLevel() instanceof ServerLevel level){
            var container=SubLevelContainer.getContainer(level);
            double[][] points=l.built.chain.forward(angles,null);
            Vec3 core=Vec3.atLowerCornerOf(c.getBlockPos());
            for(int i=0;container!=null && i+1<l.built.joints.size() && i<l.built.segments.size();i++){
                if(!(container.getSubLevel(l.built.segments.get(i)) instanceof ServerSubLevel part)||part.isRemoved())continue;
                Vec3 a=l.built.joints.get(i).childPlot,b=l.built.joints.get(i+1).parentPlot;
                Vec3 na=frame.transformPosition(core.add(points[i][0],points[i][1],points[i][2]));
                Vec3 nb=frame.transformPosition(core.add(points[i+1][0],points[i+1][1],points[i+1][2]));
                int count=Math.max(3,Math.min(24,(int)Math.ceil(a.distanceTo(b)*2)));
                for(int k=1;k<count;k++){
                    double t=(double)k/count;
                    Vec3 old=WalkerFrame.intoFrame(c.toSurface,c.frameScale,part.logicalPose().transformPosition(a.lerp(b,t)));
                    if(!clearSample(c,hull,l,old,na.lerp(nb,t),own,false))return false;
                }
            }
        }
        return true;
    }
     

    public static void arrestProjectedPenetration(WalkerCoreBlockEntity c,ServerSubLevel hull,RigidBodyHandle h,double dt) {
        if(!FootContactDrive.standaloneGround(c)||!c.groundPoseValid(hull)||!h.isValid()||!Double.isFinite(dt)||dt<=0||dt>.1)return;
        boolean overloaded=PlatformSupport.overloaded(c);
        double scale=WalkerFrame.scaleOf(hull.logicalPose());
        var v=c.toSurface.transform(h.getLinearVelocity(new Vector3d())).div(scale);
        if(!v.isFinite())return;
        double gravity=Math.max(0,-c.toSurface.transform(new Vector3d(DimensionPhysicsData.getGravity(hull.getLevel()))).y/scale);
         
         
        boolean falling=Math.min(v.y,c.projectedPreStepY) < -1.4;
        if(!overloaded&&!falling&&c.projectedLandingState!=1){
            if(v.y>.35)c.projectedLandingState=0;
            return;
        }
        double distance=Math.max(.08,Math.max(0,-v.y)*dt+gravity*dt*dt+.03);
        if(falling||c.projectedLandingState==1)distance=Math.max(.40,distance);
        double gap=Double.POSITIVE_INFINITY;
        var own=GroundProbe.ownIds(c,hull);
        for(var l:c.walking()){
            if(l.damaged||l.heldElsewhere()||l.built.footPlot==null)continue;
            if(l.jumpReleased&&!falling&&c.projectedLandingState!=1)continue;
            var part=foot(c,l);if(part==null)continue;
            for(Vec3 offset:GroundProbe.supportOffsets(c,l)){
                Vec3 p=WalkerFrame.intoFrame(c.toSurface,scale,part.logicalPose().transformPosition(l.built.footPlot.add(offset)));
                 
                int last=l.built.segments.size()-1;
                if(l.built.prevDesired!=null&&l.built.prevDesiredRot!=null&&last<l.built.prevDesired.length&&last<l.built.prevDesiredRot.length&&l.built.prevDesired[last]!=null&&l.built.prevDesiredRot[last]!=null){
                    var origin=part.logicalPose().rotationPoint();
                    Vec3 plot=l.built.footPlot.add(offset);
                    var local=new Vector3d(plot.x-origin.x(),plot.y-origin.y(),plot.z-origin.z()).mul(part.logicalPose().scale());
                    var rotated=l.built.prevDesiredRot[last].transform(local);
                    p=WalkerFrame.intoFrame(c.toSurface,scale,l.built.prevDesired[last].add(rotated.x,rotated.y,rotated.z));
                }
                 
                boolean inside=GroundProbe.insideTerrain(c,hull,p.add(0,.008,0),own,l);
                var hit=GroundProbe.down(c,hull,p,inside?.35:.05,distance,own);
                if(hit!=null){gap=Math.min(gap,p.y-hit.point().y);continue;}
                if(inside){double depth=exitDepth(c,hull,l,p.add(0,.008,0),own);gap=Math.min(gap,Double.isFinite(depth)?-.008-depth:-.25);}
            }
        }
        if(falling&&((c.projectedLandingState==0&&(c.stanceCount==0||c.airTicks>0||gap>.20))||(c.projectedLandingState==2&&gap>.35)))c.projectedLandingState=1;
        if(!Double.isFinite(gap))return;
        double allowed=Double.NEGATIVE_INFINITY;
        if(overloaded)allowed=aerowalker.engine.core.PlatformLoad.penetrationVelocity(gap,gravity,dt);
        if(c.projectedLandingState==1) {
             
             
            double landing=aerowalker.engine.core.PlatformLoad.landingVelocity(gap,gravity,dt);
            allowed=Math.max(allowed,landing);
            if(gap<=.04&&Math.max(v.y,landing)>=-.15) {
                c.projectedLandingState=2;
                c.motionFallSpeed=Math.max(c.motionFallSpeed,Math.max(0,-Math.min(v.y,c.projectedPreStepY)));
            }
        }
        if(v.y<allowed)h.addLinearAndAngularVelocity(c.toSurface.transformInverse(new Vector3d(0,(allowed-v.y)*scale,0)),new Vector3d());
    }
    public static void arrestFall(WalkerCoreBlockEntity c,ServerSubLevel hull,RigidBodyHandle h,double dt) {
        if(FootContactDrive.standaloneGround(c)||!active(c)||!c.groundPoseValid(hull)||c.swimming||!Double.isFinite(dt)||dt<=0||dt>.1)return;
        double scale=WalkerFrame.scaleOf(hull.logicalPose());
        var v=c.toSurface.transform(h.getLinearVelocity(new Vector3d())).div(scale);
        if(v.y>.001)return;
        double gravity=Math.max(0,-c.toSurface.transform(new Vector3d(DimensionPhysicsData.getGravity(hull.getLevel()))).y/scale);
        double distance=-v.y*dt+gravity*dt*dt+.04, gap=Double.POSITIVE_INFINITY;
        var own=GroundProbe.ownIds(c,hull);
        for(var l:c.walking()) {
            if(l.heldElsewhere()||l.jumpReleased||l.state==LegRuntime.State.SWING)continue;
            var foot=foot(c,l);if(foot==null)continue;
            for(Vec3 offset:GroundProbe.supportOffsets(c,l)) {
                Vec3 p=WalkerFrame.intoFrame(c.toSurface,scale,foot.logicalPose().transformPosition(l.built.footPlot.add(offset)));
                var hit=GroundProbe.down(c,hull,p,Math.min(2,Math.max(.65,l.gait().stepHeight())),distance,own);
                if(hit!=null){double clearance=p.y-hit.point().y;if(l.state!=LegRuntime.State.SWING||clearance<-.06)gap=Math.min(gap,clearance);}
            }
        }
        if(!Double.isFinite(gap))return;
        double allowed=Math.max(0,MotionProfile.safeFallSpeed(gap,gravity,dt));
        if(gap<-.06){
            double lift=Math.min(1.6,(-gap)*3);
            h.addLinearAndAngularVelocity(c.toSurface.transformInverse(new Vector3d(0,(lift-v.y)*scale,0)),new Vector3d());return;
        }
        if(c.stanceCount==0&&-v.y>allowed){
            c.motionFallSpeed=Math.max(c.motionFallSpeed,-v.y);
            h.addLinearAndAngularVelocity(c.toSurface.transformInverse(new Vector3d(0,(-allowed-v.y)*scale,0)),new Vector3d());
        }
    }
}
