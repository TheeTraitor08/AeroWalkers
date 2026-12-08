package aerowalker.engine.walker;

import aerowalker.engine.content.WalkerCoreBlockEntity;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import java.util.*;

public final class WalkerSnap {
    private WalkerSnap(){}
    private record Snap(WalkerCoreBlockEntity core,ServerSubLevel hull,LegRuntime leg,double[] angles){}
    private record Part(ServerSubLevel body,RigidBodyHandle handle,Vector3d position,Quaterniond turn){}
    private static final Map<BuiltLeg,Snap> LAST=new LinkedHashMap<>();
    static void connected(WalkerCoreBlockEntity core,ServerSubLevel hull,LegRuntime leg,double[] angles){
        if(!leg.arm&&leg.grip==null)LAST.put(leg.built,new Snap(core,hull,leg,angles.clone()));
    }
    static void release(WalkerCoreBlockEntity core){LAST.values().removeIf(s->s.core==core);}
    public static void afterPhysics(){
        ProjectedLegSnap.afterPhysics();
        try {
            Set<ServerSubLevel> updated=Collections.newSetFromMap(new IdentityHashMap<>());
            for(var s:LAST.values()) {
                var c=s.core;var l=s.leg;var b=l.built;var hull=s.hull;
                if(c.isRemoved()||l.arm||l.damaged||l.grip!=null||!c.legs.contains(l)||ConstraintGuard.empty(hull)
                    ||!WalkerStructure.rooted(c,hull)||!WalkerStructure.available((net.minecraft.server.level.ServerLevel)c.getLevel(),hull,l))continue;
                var container=SubLevelContainer.getContainer(hull.getLevel());
                if(container==null)continue;
                if(updated.add(hull))container.physicsSystem().updatePose(hull);
                int n=b.joints.size();
                if(n==0||n!=b.segments.size()||n!=s.angles.length||n!=b.segmentOffsets.length)continue;
                var parts=new ArrayList<Part>(n);boolean complete=true;
                for(UUID id:b.segments){
                    if(!(container.getSubLevel(id) instanceof ServerSubLevel part)||ConstraintGuard.empty(part)){complete=false;break;}
                    var h=RigidBodyHandle.of(part);if(h==null||!h.isValid()){complete=false;break;}
                    container.physicsSystem().updatePose(part);
                }
                if(!complete)continue;
                double[] angles=s.angles;
                if(!BuiltLegDriver.projectedMode(c) && FootContactDrive.standaloneGround(c)){
                    boolean solveCurrent=!l.heldElsewhere()&&!c.flying&&!c.folded&&c.groundPoseValid(hull);
                    if(solveCurrent) BuiltLegDriver.solveWalkingPose(c,hull,l,WalkerFrame.pose(hull.logicalPose(),c.toSurface,WalkerFrame.scaleOf(hull.logicalPose())),hull.getLevel().getGameTime());
                    angles=GroundLimbSafety.safePose(c,hull,l,solveCurrent?aerowalker.animation.LegAnimations.pose(c,l,b.angles):s.angles.clone());
                    angles=GroundLimbSafety.collisionSafePose(c,hull,l,angles);
                    if(angles==null){

                        var foot=(ServerSubLevel)container.getSubLevel(b.segments.getLast());
                        l.actualFoot=WalkerFrame.intoFrame(c.toSurface,c.frameScale,foot.logicalPose().transformPosition(b.footPlot));
                        continue;
                    }
                }
                double[][] points=b.chain.forward(angles,null);var q=new Quaterniond();
                Vec3 core=Vec3.atLowerCornerOf(c.getBlockPos());
                for(int i=0;i<n;i++){
                    var part=(ServerSubLevel)container.getSubLevel(b.segments.get(i));var h=RigidBodyHandle.of(part);
                    double[] axis=b.restAxes[i],rest=b.restPivots[i],p=points[i];var off=b.segmentOffsets[i];var origin=part.logicalPose().rotationPoint();
                    q.mul(new Quaterniond().fromAxisAngleRad(axis[0],axis[1],axis[2],angles[i]));
                    var rel=q.transform(new Vector3d(origin.x()+off.x-rest[0],origin.y()+off.y-rest[1],origin.z()+off.z-rest[2])).add(p[0],p[1],p[2]);
                    Vec3 pos=hull.logicalPose().transformPosition(core.add(rel.x,rel.y,rel.z));
                    var turn=new Quaterniond(hull.logicalPose().orientation()).mul(q);
                    var world=new Vector3d(pos.x,pos.y,pos.z);
                    if(!world.isFinite()||!turn.isFinite()){complete=false;break;}
                    parts.add(new Part(part,h,world,turn));
                }
                if(!complete)continue;
                for(var p:parts){p.handle.teleport(p.position,p.turn);container.physicsSystem().updatePose(p.body);}
                b.lastAppliedAngles=angles.clone();
                l.actualFoot=WalkerFrame.intoFrame(c.toSurface,c.frameScale,parts.get(n-1).body.logicalPose().transformPosition(b.footPlot));
            }
        } finally {LAST.clear();}
    }
}
