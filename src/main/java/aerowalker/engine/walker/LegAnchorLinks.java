package aerowalker.engine.walker;

import aerowalker.engine.content.WalkerCoreBlockEntity;
import dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import java.util.*;

public final class LegAnchorLinks {
    private LegAnchorLinks() {}
    private static final Set<ConstraintJointAxis> TRANSLATION = EnumSet.of(
        ConstraintJointAxis.LINEAR_X, ConstraintJointAxis.LINEAR_Y, ConstraintJointAxis.LINEAR_Z);
    private static final Set<ConstraintJointAxis> REVOLUTE = EnumSet.of(
        ConstraintJointAxis.LINEAR_X, ConstraintJointAxis.LINEAR_Y, ConstraintJointAxis.LINEAR_Z,
        ConstraintJointAxis.ANGULAR_Y, ConstraintJointAxis.ANGULAR_Z);
    private record Key(UUID parent, UUID child, net.minecraft.world.phys.Vec3 p, net.minecraft.world.phys.Vec3 q,int mode) {
        static Key of(BuiltLeg.Joint j,int mode) { return new Key(j.parent,j.child,j.parentPlot,j.childPlot,mode); }
        boolean samePivot(Key other){return parent.equals(other.parent)&&child.equals(other.child)&&p.equals(other.p)&&q.equals(other.q);}
    }
    private static int mode(WalkerCoreBlockEntity c,LegRuntime l,int i){
        if(l.built.passive)return 2;

        return !l.arm && FootContactDrive.standaloneGround(c) && !aerowalker.legs.OffsetterSettings.fixed(l.built,i)
            && !(l.built.dynamicFoot()&&i==l.built.joints.size()-1) ? 1:0;
    }
    private static void limits(ServerLevel level,BuiltLeg.Joint j,PhysicsConstraintHandle h){
        if(h instanceof dev.ryanhcode.sable.api.physics.constraint.GenericConstraintHandle g){
            var bounds=aerowalker.legs.LegSettings.limits(level.getBlockEntity(net.minecraft.core.BlockPos.containing(j.parentPlot)));

            double lo=bounds.min(),hi=bounds.max();
            if(hi-lo<.001){lo-=.0005;hi+=.0005;}
            g.setLimit(ConstraintJointAxis.ANGULAR_X,lo,hi);
        }
    }
    private static final Map<WalkerCoreBlockEntity, Map<Key,PhysicsConstraintHandle>> LIVE = new WeakHashMap<>();
    public static boolean active(WalkerCoreBlockEntity c,BuiltLeg b) {
        var links=LIVE.get(c);
        return links!=null&&!b.joints.isEmpty()&&b.joints.stream().allMatch(j->links.entrySet().stream().anyMatch(e->e.getKey().samePivot(Key.of(j,0))&&e.getValue().isValid()));
    }
    public static void release(WalkerCoreBlockEntity c) {
        var links=LIVE.remove(c); if(links!=null)for(var h:links.values())if(h.isValid())h.remove();
    }
    static boolean jointPresent(ServerLevel level,BuiltLeg.Joint j) {
        var pos=net.minecraft.core.BlockPos.containing(j.parentPlot);
        if(!level.isLoaded(pos))return true;
        var body=dev.ryanhcode.sable.Sable.HELPER.getContaining(level,pos);
        return body!=null&&body.getUniqueId().equals(j.parent)&&level.getBlockState(pos).getBlock() instanceof aerowalker.engine.content.LegJointBlock;
    }

    public static void prepare(WalkerCoreBlockEntity c) {
        if(!(c.getLevel() instanceof ServerLevel level))return;
        ServerSubLevelContainer container=SubLevelContainer.getContainer(level);if(container==null)return;
        var links=LIVE.computeIfAbsent(c,k->new HashMap<>());
        Set<Key> wanted=new HashSet<>();
        for(var l:c.legs) {
            if(l.built.joints.isEmpty()||!(dev.ryanhcode.sable.Sable.HELPER.getContaining(level,c.getBlockPos()) instanceof ServerSubLevel root)||!root.getUniqueId().equals(l.built.joints.getFirst().parent)||(!l.built.passive&&l.damaged))continue;
            if(l.arm&&NativeArmDrive.active(c,l.built))continue;
            if(!l.arm && !l.built.passive && BuiltLegDriver.projectedMode(c))continue;
            for(int i=0;i<l.built.joints.size();i++) {
                var j=l.built.joints.get(i);int mode=mode(c,l,i);
                if(!jointPresent(level,j))continue;
                if(!(container.getSubLevel(j.parent) instanceof ServerSubLevel parent)||!(container.getSubLevel(j.child) instanceof ServerSubLevel child)||parent==child||ConstraintGuard.empty(parent)||ConstraintGuard.empty(child))continue;
                Key key=Key.of(j,mode);wanted.add(key);

                var oldLinks=links.entrySet().iterator();
                while(oldLinks.hasNext()){var entry=oldLinks.next();if(entry.getKey().samePivot(key)&&!entry.getKey().equals(key)){
                    if(entry.getValue().isValid())entry.getValue().remove();oldLinks.remove();
                }}
                var existing=links.get(key);
                if(existing!=null&&existing.isValid()){if(mode==1)limits(level,j,existing);continue;}
                var p=j.parentPlot;var q=j.childPlot;
                try {
                     if(l.built.passive){

                        var axis=new Vector3d(j.axis.x,j.axis.y,j.axis.z).normalize();
                        var frame=new Quaterniond().rotationTo(new Vector3d(1,0,0),axis);
                        var h=container.physicsSystem().getPipeline().addConstraint(parent,child,new GenericConstraintConfiguration(new Vector3d(p.x,p.y,p.z),new Vector3d(q.x,q.y,q.z),frame,new Quaterniond(frame),EnumSet.of(ConstraintJointAxis.LINEAR_X,ConstraintJointAxis.LINEAR_Y,ConstraintJointAxis.LINEAR_Z,ConstraintJointAxis.ANGULAR_Y,ConstraintJointAxis.ANGULAR_Z)));
                        if(h!=null&&h.isValid()){var limit=aerowalker.legs.LegSettings.limits(level.getBlockEntity(net.minecraft.core.BlockPos.containing(p)));h.setLimit(ConstraintJointAxis.ANGULAR_X,limit.min(),limit.max());h.setContactsEnabled(false);links.put(key,h);}
                        continue;
                    }
                    var axis=new Vector3d(j.axis.x,j.axis.y,j.axis.z);
                    if(mode==1&&(!axis.isFinite()||axis.lengthSquared()<1e-9))continue;
                    var frame=mode==1?new Quaterniond().rotationTo(new Vector3d(1,0,0),axis.normalize()):new Quaterniond();
                    var h=container.physicsSystem().getPipeline().addConstraint(parent,child,new GenericConstraintConfiguration(
                        new Vector3d(p.x,p.y,p.z),new Vector3d(q.x,q.y,q.z),frame,new Quaterniond(frame),mode==1?REVOLUTE:TRANSLATION));
                    if(h!=null&&h.isValid()){h.setContactsEnabled(false);links.put(key,h);if(mode==1)limits(level,j,h);}
                } catch(IllegalArgumentException|IllegalStateException failure) {

                }
            }
        }
        var it=links.entrySet().iterator();
        while(it.hasNext()) {var e=it.next();if(!wanted.contains(e.getKey())||!e.getValue().isValid()){if(e.getValue().isValid())e.getValue().remove();it.remove();}}
    }
}
