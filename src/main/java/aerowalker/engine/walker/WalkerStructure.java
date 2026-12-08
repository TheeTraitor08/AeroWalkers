package aerowalker.engine.walker;

import aerowalker.engine.content.LegFootBlock;
import aerowalker.engine.content.LegJointBlockEntity;
import net.minecraft.world.phys.Vec3;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import java.util.UUID;

 
public final class WalkerStructure {
    private WalkerStructure() {}
    static boolean rooted(WalkerCoreBlockEntity core, ServerSubLevel hull) {
        return !core.isRemoved() && !hull.isRemoved() && core.getLevel() instanceof ServerLevel level
            && level.isLoaded(core.getBlockPos()) && level.getBlockEntity(core.getBlockPos()) == core
            && Sable.HELPER.getContaining(level,core.getBlockPos()) == hull;
    }
    static boolean available(ServerLevel level,ServerSubLevel hull,LegRuntime leg) {
        var b=leg.built; var container=SubLevelContainer.getContainer(level);
        if(container==null || b.passive || b.joints.isEmpty() || b.joints.size()!=b.segments.size())return false;
        UUID parent=hull.getUniqueId();
        for(int i=0;i<b.joints.size();i++) {
            var j=b.joints.get(i); var pos=BlockPos.containing(j.parentPlot);
            if(!parent.equals(j.parent)||!b.segments.get(i).equals(j.child)||j.parent.equals(j.child)
                ||!level.isLoaded(pos)||!LegAnchorLinks.jointPresent(level,j))return false;
            if(level.getBlockEntity(pos) instanceof LegJointBlockEntity joint && joint.child()!=null && !j.child.equals(joint.child()))return false;
            if(!(container.getSubLevel(j.child) instanceof ServerSubLevel child)||ConstraintGuard.empty(child))return false;
            parent=j.child;
        }
        if(!leg.arm && !leg.configuredArm && !b.dynamicFoot() && b.functionalFootPlot!=null) {
            var foot=b.footBlockPlot();
            if(!level.isLoaded(foot)||!(level.getBlockState(foot).getBlock() instanceof LegFootBlock)
                || !(Sable.HELPER.getContaining(level,foot) instanceof ServerSubLevel body)
                || !parent.equals(body.getUniqueId()))return false;
        }
        return true;
    }
     


    public static void rebindRoots(WalkerCoreBlockEntity core,ServerLevel level,ServerSubLevel hull) {
        boolean changed=false;
        for(var leg:core.legs){
            var b=leg.built;
            if(b.joints.isEmpty()||b.restPivots.length==0)continue;
            var j=b.joints.getFirst();var p=b.restPivots[0];
            Vec3 expected=Vec3.atLowerCornerOf(core.getBlockPos()).add(p[0],p[1],p[2]);
            BlockPos pos=BlockPos.containing(expected);
            if(j.parent.equals(hull.getUniqueId())&&BlockPos.containing(j.parentPlot).equals(pos))continue;
            if(!level.isLoaded(pos)||Sable.HELPER.getContaining(level,pos)!=hull
                ||!(level.getBlockEntity(pos) instanceof LegJointBlockEntity joint)||!j.child.equals(joint.child()))continue;
            b.joints.set(0,new BuiltLeg.Joint(hull.getUniqueId(),j.child,expected,j.childPlot,j.axis,j.swivel));
            b.prevDesired=null;b.prevDesiredRot=null;leg.grounded=false;leg.groundSeek=false;changed=true;
        }
        if(changed){
            BuiltLegDriver.releaseAll(core);core.jointsReady=false;
            core.invalidateGroundSupport();core.setChanged();core.syncToClients();
        }
    }
     
    public static boolean refresh(WalkerCoreBlockEntity core,ServerSubLevel hull) {
        if(!rooted(core,hull)){core.releaseUnsupportedPose();return false;}
        var level=(ServerLevel)core.getLevel();boolean changed=false;
        for(var leg:core.legs) {
            boolean invalid=!available(level,hull,leg);
            if(invalid!=leg.damaged){leg.damaged=invalid;changed=true;}
            if(invalid){leg.grounded=false;leg.groundSeek=false;leg.actualFoot=null;leg.grip=null;}
        }
        if(changed){
            LegRuntime.countLegs(core.legs);core.invalidateGroundSupport();
            WalkerSnap.release(core);aerowalker.Propulsion.invalidate(core);
        }
        if(core.walking().isEmpty()) {
            core.invalidateGroundSupport();
            core.dashVelocity=null;core.dashCarry=0;core.jumpVelocity=0;core.jumpPush=null;
            core.jumpCharging=false;core.jumpCharge=0;
             
        }
        return true;
    }
}
