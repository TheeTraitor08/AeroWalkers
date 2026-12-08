package aerowalker.engine.walker;

import aerowalker.engine.WalkersConfig;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.legs.LegSettings;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.Level;
import org.joml.Quaterniond;
import org.joml.Vector3d;

public final class GroundLimbSafety {
    private GroundLimbSafety() {}
    public static boolean naturalLeaves(Level level,BlockPos pos,BlockState state){
        return WalkersConfig.ignoreNaturalLeaves() && state.getBlock() instanceof LeavesBlock
            && state.hasProperty(LeavesBlock.PERSISTENT) && !state.getValue(LeavesBlock.PERSISTENT)
            && dev.ryanhcode.sable.Sable.HELPER.getContaining(level,pos)==null;
    }
    public static boolean canEscapeLog(WalkerCoreBlockEntity c,LegRuntime leg,BlockPos pos){
        return FootContactDrive.standaloneGround(c) && WalkersConfig.ignoreNaturalLeaves()
            && !leg.damaged && !leg.arm && !leg.heldElsewhere() && leg.escapingTree(c.getLevel().getGameTime())
            && leg.treeEscapeBlock.equals(pos)
            && c.getLevel().getBlockState(pos).is(net.minecraft.tags.BlockTags.LOGS)
            && dev.ryanhcode.sable.Sable.HELPER.getContaining(c.getLevel(),pos)==null;
    }
    public static boolean logContact(WalkerCoreBlockEntity c,LegRuntime leg,BlockPos pos){
        if(!FootContactDrive.standaloneGround(c)||!WalkersConfig.ignoreNaturalLeaves()||leg.damaged||leg.arm||leg.heldElsewhere())return false;
        long tick=c.getLevel().getGameTime();
        if(canEscapeLog(c,leg,pos))return true;
        if(Math.abs(c.throttle)+Math.abs(c.strafe)<.08)return false;
        if(leg.treeContactTick!=tick){
            leg.treeContactTicks=leg.treeContactTick==tick-1?leg.treeContactTicks+1:1;
            leg.treeContactTick=tick;
        }
        if(leg.treeContactTicks<4 && leg.blockedTicks<4)return false;

        leg.treeEscapeBlock=pos.immutable();leg.treeEscapeUntil=tick+12;leg.treeContactTicks=0;
        leg.grounded=false;leg.groundSeek=false;leg.state=LegRuntime.State.STANCE;leg.footingCooldown=0;
        return true;
    }
    static void configure(WalkerCoreBlockEntity c,LegRuntime l){
        if(!FootContactDrive.standaloneGround(c)||l.arm)return;
        var b=l.built;double[] lo=new double[b.angles.length],hi=new double[b.angles.length];
        for(int i=0;i<lo.length;i++){
            var limits=LegSettings.limits(c.getLevel().getBlockEntity(BlockPos.containing(b.joints.get(i).parentPlot)));
            lo[i]=limits.min();hi[i]=limits.max();
        }
        b.chain.configureLimits(lo,hi);
        b.chain.constrain(b.angles);
    }

    static boolean clearsHull(WalkerCoreBlockEntity c,ServerSubLevel hull,LegRuntime l,double[] angles){
        if(!FootContactDrive.standaloneGround(c)||l.arm)return true;
        var b=l.built;var p=b.chain.forward(angles,null);Vec3 origin=Vec3.atLowerCornerOf(c.getBlockPos());
        var level=hull.getLevel();
        for(int i=0;i+1<p.length;i++){
            Vec3 a=origin.add(p[i][0],p[i][1],p[i][2]),end=origin.add(p[i+1][0],p[i+1][1],p[i+1][2]);
            double len=a.distanceTo(end);int n=Math.max(1,(int)Math.ceil(len*4));
            for(int k=1;k<=n;k++){

                Vec3 sample=a.lerp(end,(double)k/n);
                if(i==0&&sample.distanceTo(a)<.75)continue;
                BlockPos cell=BlockPos.containing(sample);
                if(dev.ryanhcode.sable.Sable.HELPER.getContaining(level,cell)!=hull)continue;
                var state=level.getBlockState(cell);
                if(state.isAir())continue;
                for(var box:state.getCollisionShape(level,cell).toAabbs())
                    if(box.move(cell.getX(),cell.getY(),cell.getZ()).deflate(.015).contains(sample))return false;
            }
        }
        return true;
    }
    static double[] safePose(WalkerCoreBlockEntity c,ServerSubLevel hull,LegRuntime l,double[] candidate){
        if(!FootContactDrive.standaloneGround(c)||l.arm)return candidate;
        var b=l.built;b.chain.constrain(candidate);
        if(clearsHull(c,hull,l,candidate))return candidate;

        double[] prior=b.lastAppliedAngles!=null?b.lastAppliedAngles.clone():b.angles.clone();
        double[] rest=boundedPose(c,hull,l,prior,b.restOffsets,.10);
        if(rest!=null)return rest;
        b.chain.constrain(prior);
        return prior;
    }
    static double[] collisionSafePose(WalkerCoreBlockEntity c,ServerSubLevel hull,LegRuntime l,double[] candidate){
        if(!FootContactDrive.standaloneGround(c)||l.arm||l.heldElsewhere()||l.damaged)return candidate;
        var b=l.built;
        b.chain.constrain(candidate);
        if(clearsHull(c,hull,l,candidate)&&FootTerrainGuard.clear(c,hull,l,candidate))return candidate;

        double[] previous=b.lastAppliedAngles==null?b.angles.clone():b.lastAppliedAngles.clone();
        b.chain.constrain(previous);
        if(clearsHull(c,hull,l,previous)&&FootTerrainGuard.clear(c,hull,l,previous))return previous;
        double[] rest=b.restOffsets.clone();b.chain.constrain(rest);

        return boundedPose(c,hull,l,previous,rest,.10);
    }
    static double[] boundedPose(WalkerCoreBlockEntity c,ServerSubLevel hull,LegRuntime l,double[] prior,double[] goal,double max){
        if(prior.length!=goal.length)return null;
        double[] candidate=prior.clone();
        for(double fraction:new double[]{1,.5,.25}){
            for(int i=0;i<candidate.length;i++)candidate[i]=prior[i]+Math.max(-max,Math.min(max,goal[i]-prior[i]))*fraction;
            l.built.chain.constrain(candidate);
            if(clearsHull(c,hull,l,candidate)&&FootTerrainGuard.clear(c,hull,l,candidate))return candidate.clone();
        }
        return null;
    }
    static void recoverPose(WalkerCoreBlockEntity c,ServerSubLevel hull,LegRuntime l,
          dev.ryanhcode.sable.companion.math.Pose3dc frame,long time){
        if(!FootContactDrive.standaloneGround(c)||l.damaged||l.heldElsewhere())return;
        var b=l.built;
        double[] prior=b.lastAppliedAngles!=null?b.lastAppliedAngles.clone():b.angles.clone();

        l.grounded=false;l.groundSeek=false;l.state=LegRuntime.State.STANCE;
        l.footingCooldown=Math.max(l.footingCooldown,3);l.takeoff=null;l.hangLift=0;
        l.anchor=l.actualFoot!=null?l.actualFoot:frame.transformPosition(l.neutralLocal(c.getBlockPos()));
        if(l.poseRecoveryTick!=time){l.poseRecoveryTick=time;l.blockedTicks++;}
        double[] goal=b.restOffsets.clone();
        var neutral=l.neutralLocal(c.getBlockPos()).subtract(Vec3.atLowerCornerOf(c.getBlockPos()));
        b.chain.solve(new double[]{neutral.x,neutral.y+Math.min(.35,l.gait().stepHeight()*.3),neutral.z},goal,12);
        double[] next=boundedPose(c,hull,l,prior,goal,.16);
        if(next==null)next=boundedPose(c,hull,l,prior,b.restOffsets,.10);
        if(next!=null)System.arraycopy(next,0,b.angles,0,next.length);
        else System.arraycopy(prior,0,b.angles,0,prior.length);
    }

    record RouteCommand(double steer,double speed){}
    private static final class Route {
        final Vec3 origin,direction;
        Vec3 heading,lastForward;
        long scan=Long.MIN_VALUE,lastPoseTick=Long.MIN_VALUE;
        boolean clear=true;
        double steer;
        Route(Vec3 origin,Vec3 direction){this.origin=origin;this.direction=direction;this.heading=direction;}
    }
    private static final java.util.Map<WalkerCoreBlockEntity,Route> ROUTES=new java.util.WeakHashMap<>();
    public static boolean shoreEligible(WalkerCoreBlockEntity c){
        return c.upright()&&!c.flying&&!c.climbing&&!c.folded
            && !aerowalker.linkage.ConvoyFuelBalance.linked(c)
            && !aerowalker.legs.FootModes.amphibious(c,c.walking());
    }
    static RouteCommand latchedRoute(WalkerCoreBlockEntity c,ServerSubLevel hull,
          dev.ryanhcode.sable.companion.math.Pose3dc pose,java.util.List<LegRuntime> legs,Vec3 forward,boolean enabled){
        if(!enabled||(c.latchedInput&15)!=1||!shoreEligible(c)){
            ROUTES.remove(c);return null;
        }
        Vec3 center=pose.transformPosition(Vec3.atCenterOf(c.getBlockPos()));
        Route route=ROUTES.computeIfAbsent(c,k->new Route(center,forward));
        if(!c.groundPoseValid(hull))return new RouteCommand(0,0);
        var level=hull.getLevel();long now=level.getGameTime();
        if(!c.swimming&&route.lastForward!=null&&now>route.lastPoseTick) {
            double change=Math.atan2(route.lastForward.z*forward.x-route.lastForward.x*forward.z,route.lastForward.dot(forward));
            if(aerowalker.legs.WalkerBalance.externalHeadingChange(change,c.yawRate,(now-route.lastPoseTick)*.05)) {
                 
                route=new Route(center,forward);
                ROUTES.put(c,route);
            }
        }
        route.lastForward=forward;route.lastPoseTick=now;
        if(route.scan==Long.MIN_VALUE||now-route.scan>=3){
            route.scan=now;
            Vec3 along=route.direction,side=new Vec3(-along.z,0,along.x);
            double cross=center.subtract(route.origin).dot(side);
            Vec3 preferred=along.subtract(side.scale(Math.max(-.45,Math.min(.45,cross*.09)))).normalize();
            double height=legs.stream().mapToDouble(l->l.gait().standHeight()).min().orElse(2);
            double step=legs.stream().mapToDouble(l->l.gait().stepHeight()).min().orElse(1);
            step=Math.max(1.05,Math.min(2.05,Math.max(step,height*.22)));
            double hipY=legs.stream().mapToDouble(l->pose.transformPosition(l.hipLocal(c.getBlockPos())).y).average().orElse(center.y);
            double floor=legs.stream().filter(l->l.grounded&&l.anchor!=null).mapToDouble(l->l.anchor.y).average().orElse(hipY-height);
            if(c.swimming){double water=WalkerSwim.surface(level,center);if(!Double.isFinite(water))water=WalkerSwim.surface(level,center.add(0,-1,0));if(Double.isFinite(water))floor=Math.max(floor,water-.65);}
            var own=aerowalker.legs.GroundProbe.ownIds(c,hull);
            Vec3 right=new Vec3(-forward.z,0,forward.x);
            double width=legs.stream().mapToDouble(l->Math.abs(pose.transformPosition(l.hipLocal(c.getBlockPos())).subtract(center).dot(right))).max().orElse(.5);
            width=Math.max(.5,Math.min(6,width+.4));
            double speed=Math.hypot(c.targetVelocity.x,c.targetVelocity.z);
            double look=Math.max(3,Math.min(9,3+speed*.85));
            Vec3 best=null;double bestScore=-Double.MAX_VALUE;
            for(double angle:new double[]{0,15,-15,30,-30,45,-45,65,-65,85,-85,105,-105}){
                double radians=Math.toRadians(angle),cs=Math.cos(radians),sn=Math.sin(radians);
                Vec3 dir=new Vec3(preferred.x*cs+preferred.z*sn,0,preferred.z*cs-preferred.x*sn);
                if(dir.dot(along)<-.27)continue;
                Vec3 lateral=new Vec3(-dir.z,0,dir.x);
                boolean clear=true;double wet=0,missing=0,rough=0;
                for(double lane:new double[]{-width,0,width}){
                    Vec3 start=center.add(lateral.scale(lane));
                    if(aerowalker.legs.GroundProbe.crossesSolid(c,hull,new Vec3(start.x,hipY+.25,start.z),new Vec3(start.x,hipY+.25,start.z).add(dir.scale(look)),own)){clear=false;break;}
                    double previous=floor;
                    Vec3 last=new Vec3(start.x,previous+step+.22,start.z);
                    for(double fraction:new double[]{.28,.60,1}){
                        Vec3 p=start.add(dir.scale(look*fraction));
                        Vec3 probe=new Vec3(p.x,previous,p.z);
                        var hit=aerowalker.legs.GroundProbe.down(c,hull,probe,step+.35,Math.max(2.5,height*.65),own);
                        double waterY=Double.NaN;
                        double bottom=hit==null?previous-2:hit.point().y;

                        for(double y:new double[]{bottom+.12,bottom+.65,previous-.4,previous+.2}){
                            waterY=WalkerSwim.surface(level,new Vec3(p.x,y,p.z));
                            if(Double.isFinite(waterY))break;
                        }
                        boolean water=Double.isFinite(waterY)&&waterY>bottom+.12;
                        if(water)wet+=1;
                        if(hit==null&&!water){missing+=1;}
                        double next=hit!=null?hit.point().y:water?waterY-.35:previous;
                        if(hit!=null&&WalkersConfig.ignoreNaturalLeaves()&&hit.state().is(net.minecraft.tags.BlockTags.LOGS)){clear=false;break;}
                        if(!water&&hit!=null&&next-previous>step+.02){clear=false;break;}
                        if(!water&&hit!=null)rough+=Math.abs(next-previous)*.12;
                        Vec3 clearance=new Vec3(p.x,Math.max(previous,next)+step+.20,p.z);
                        if(aerowalker.legs.GroundProbe.crossesSolid(c,hull,last,clearance,own)){clear=false;break;}
                        last=clearance;previous=water?waterY-.35:next;
                    }
                    if(!clear)break;
                }
                if(!clear||missing>=6)continue;

                double score=dir.dot(preferred)*2+dir.dot(forward)*.65+dir.dot(route.heading)*.85-wet*.75-missing*.65-rough;
                if(score>bestScore){bestScore=score;best=dir;}
            }
            route.clear=best!=null;
            if(best!=null)route.heading=best;
        }
        if(!route.clear){route.steer=0;return new RouteCommand(0,0);}
        double err=Math.atan2(forward.z*route.heading.x-forward.x*route.heading.z,forward.dot(route.heading));
        double wanted=Math.abs(err)<.025?0:Math.max(-1,Math.min(1,err*1.65));
        route.steer+=Math.max(-.10,Math.min(.10,(wanted-route.steer)*.35));
        return new RouteCommand(route.steer,1);
    }
    static double speedCap(LegRuntime l,double gear){

        double[] ordered={.5,.85,1,1.7,2.2,3.74,4,5.5,6.8,9.35};
        int rank=0;
        while(rank<ordered.length-1&&gear>ordered[rank]+.00001)rank++;
        return .60*previousSpeedCap(l,ordered[ordered.length-1])*(rank+1)/ordered.length;
    }
    private static double previousSpeedCap(LegRuntime l,double gear){
        double half=Math.max(.05,l.maxHalfStride());
        double footSpeed=Math.min(WalkersConfig.limbLinearSpeed(),Math.max(3,l.gait().speed()*2.5)*Math.pow(Math.max(.5,gear),.85));

        double swing=Math.max(.15,2*half/footSpeed);
        return Math.min(footSpeed*.5,half/(swing+.10));
    }
}
