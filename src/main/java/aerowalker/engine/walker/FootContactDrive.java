package aerowalker.engine.walker;

import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.legs.ContactSuspension;
import aerowalker.legs.GroundProbe;
import aerowalker.legs.LegSettings;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;
import org.joml.Vector3d;
import java.util.ArrayList;

public final class FootContactDrive {
    private FootContactDrive() {}
    public record Result(Vector3d force,Vector3d moment,boolean supported) {}
    public static boolean standaloneGround(WalkerCoreBlockEntity c) {
        return c.upright() && !c.flying && !c.swimming && !c.climbing && !c.folded
            && !aerowalker.linkage.ConvoyFuelBalance.linked(c)
            && !aerowalker.legs.FootModes.amphibious(c,c.walking());
    }
    public static boolean active(WalkerCoreBlockEntity c) {
        return c.upright()&&!c.flying&&!c.swimming&&!c.climbing&&!c.folded&&LegSettings.suspension(c).contactDrive();
    }
    public static boolean arrestUnsupported(WalkerCoreBlockEntity c,ServerSubLevel hull,RigidBodyHandle body,double dt) {
        if(!active(c)||c.airTicks>0||c.stanceCount!=0)return false;
        var v=c.toSurface.transform(body.getLinearVelocity(new Vector3d()));
        if(v.y>=0)return false;
        var result=apply(c,hull,body,new Vector3d(),false,dt);
        if(!result.supported())return false;
        body.applyLinearAndAngularImpulse(result.force(),result.moment(),false);
        return true;
    }
    public static Result apply(WalkerCoreBlockEntity c,ServerSubLevel hull,RigidBodyHandle body,Vector3d force,boolean local,double dt) {
        Result none=new Result(new Vector3d(),new Vector3d(),false);
        if(!c.groundPoseValid(hull)||c.airTicks>0||!(c.getLevel() instanceof ServerLevel level)||dt<=0||!Double.isFinite(dt))return none;
        var mass=hull.getMassTracker();var container=SubLevelContainer.getContainer(level);
        if(mass==null||mass.isInvalid()||container==null||mass.getMass()<=0)return none;
        var q=hull.logicalPose().orientation();var frame=c.toSurface;double scale=WalkerFrame.scaleOf(hull.logicalPose());
        var center=mass.getCenterOfMass();
        Vec3 comWorld=hull.logicalPose().transformPosition(center==null?Vec3.atCenterOf(c.getBlockPos()):new Vec3(center.x(),center.y(),center.z()));
        Vec3 com=WalkerFrame.intoFrame(frame,scale,comWorld);
        var v=frame.transform(body.getLinearVelocity(new Vector3d())).div(scale);
        var w=frame.transform(body.getAngularVelocity(new Vector3d()));
        var legs=c.walking();var own=GroundProbe.ownIds(c,hull);var contacts=new ArrayList<ContactSuspension.Contact>(legs.size());
        boolean impactBrace=standaloneGround(c)&&c.airTicks==0&&!c.jumpCharging&&(v.y< -1.4||c.urgency>.65||c.stanceCount==0&&v.y<-.05);
        for(var leg:legs) {
            boolean arriving=leg.state==LegRuntime.State.SWING && c.gaitSampleTime>=leg.swingStart+leg.swingTicks*.85;
            if((!leg.grounded||leg.state!=LegRuntime.State.STANCE)&&!arriving&&!leg.groundSeek&&!impactBrace)continue;
            if(leg.jumpReleased||leg.heldElsewhere()||leg.built.footPlot==null||leg.built.segments.isEmpty())continue;
            if(!(container.getSubLevel(leg.built.segments.getLast()) instanceof ServerSubLevel foot)||foot.isRemoved())continue;
            var footBlock=leg.built.footBlockPlot();
            if(!leg.built.dynamicFoot()&&(!level.isLoaded(footBlock)||level.getBlockState(footBlock).getCollisionShape(level,footBlock).isEmpty()))continue;

            Vec3 sum=Vec3.ZERO;double total=0,confidence=0,friction=0;
            var offsets=GroundProbe.supportOffsets(c,leg);
            for(int i=0;i<offsets.size();i++) {
                Vec3 sample=WalkerFrame.intoFrame(frame,scale,foot.logicalPose().transformPosition(leg.built.footPlot.add(offsets.get(i))));
                var hit=GroundProbe.down(c,hull,sample,.68,impactBrace?.14:.23,own);
                if(hit==null)continue;
                double gap=sample.y-hit.point().y;
                double quality=ContactSuspension.confidence(gap);
                if(standaloneGround(c)&&c.stanceCount==0&&v.y<-.20&&gap>.025)quality=0;

                if(impactBrace&&gap<-.12&&gap>=-.25)quality=Math.max(quality,1-(Math.abs(gap)-.12)/.13);
                if(quality<=0)continue;
                sum=sum.add(hit.point().scale(quality));total+=quality;confidence=Math.max(confidence,quality);friction+=hit.friction()*quality;
            }
            if(total<=0)continue;
            Vec3 r=sum.scale(1/total).subtract(com);
            double pointVy=v.y+w.z*r.x-w.x*r.z;
            contacts.add(new ContactSuspension.Contact(r.x,r.y,r.z,confidence,friction/total,pointVy));
        }
        if(contacts.isEmpty())return none;
        var surfaceForce=frame.transform(local?q.transform(new Vector3d(force)):new Vector3d(force)).div(scale);
        var gravity=frame.transform(new Vector3d(DimensionPhysicsData.getGravity(level))).div(scale);
        double planned=Math.min(1,c.stanceCount/Math.max(1,Math.ceil(legs.size()/2.0)))*c.supportScale;
        double slope=Math.min(-(c.terrainNormal.x*c.targetVelocity.x+c.terrainNormal.z*c.targetVelocity.z)/Math.max(.3,c.terrainNormal.y),c.groundFallRate);
        var tuning=LegSettings.suspension(c);
        double heightError=c.heightError;
        if(Double.isFinite(c.stanceCoreHeight) && c.stanceHeightTick>=level.getGameTime()-1) {
            double current=WalkerFrame.intoFrame(frame,scale,hull.logicalPose().transformPosition(Vec3.atCenterOf(c.getBlockPos()))).y;
            heightError=c.stanceCoreHeight-current;
        }

        var result=ContactSuspension.solve(contacts,legs.size(),mass.getMass(),Math.max(0,-gravity.y),dt,c.stanceCount==0?0:heightError,v.y,0,c.supportScale,planned,surfaceForce.x,surfaceForce.z,tuning);
        double normal=result.y();
        if(standaloneGround(c)&&!c.jumpCharging&&(impactBrace||c.motionLanding>.015)){

            double stop=mass.getMass()*Math.max(0,-v.y+Math.max(0,-gravity.y)*dt);
            if(v.y<0)normal=Math.min(normal,stop);
            else if(c.motionLanding>.015)normal=Math.min(normal,mass.getMass()*Math.max(0,-gravity.y)*dt*1.12);
        }
        Vector3d worldForce=frame.transformInverse(new Vector3d(result.x(),normal,result.z()).mul(scale));
        boolean customSole=legs.stream().anyMatch(l->l.built.dynamicFoot());
        double sway=ContactSuspension.rollPitchScale(tuning)*(customSole?.35:1);
        Vector3d torque=q.transformInverse(frame.transformInverse(new Vector3d(result.tx()*sway,customSole?0:result.ty(),result.tz()*sway).mul(scale*scale)));

        var inertia=mass.getInertiaTensor();
        var dv=new Matrix3d(inertia).invert().transform(new Vector3d(torque));
        double max=4*Math.min(dt,.05);
        if (!dv.isFinite()) {
            torque.zero();
        } else {
            double magnitude = dv.length();
            if (magnitude > max) torque.mul(max / magnitude);
        }
        if(standaloneGround(c))torque.zero();
        if(!worldForce.isFinite()||!torque.isFinite())return none;
        return new Result(local?q.transformInverse(worldForce):worldForce,local?torque:q.transform(torque),result.support()>0);
    }
}
