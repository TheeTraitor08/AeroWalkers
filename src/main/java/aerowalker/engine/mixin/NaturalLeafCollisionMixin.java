package aerowalker.engine.mixin;

import aerowalker.engine.walker.FootContactDrive;
import aerowalker.engine.walker.GroundLimbSafety;
import aerowalker.engine.walker.WalkerTracker;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.callback.BlockSubLevelCollisionCallback.CollisionResult;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import net.minecraft.core.BlockPos;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets="dev.ryanhcode.sable.physics.callback.FragileBlockCallback",remap=false)
public abstract class NaturalLeafCollisionMixin {
    @Inject(method="sable$onCollision",at=@At("HEAD"),cancellable=true)
    private void aerowalker$ignoreNaturalLeaf(BlockPos leaf,BlockPos other,Vector3d normal,double velocity,CallbackInfoReturnable<CollisionResult> cir){
        var system=SubLevelPhysicsSystem.getCurrentlySteppingSystem();if(system==null||other==null)return;
        var level=system.getLevel();
        if(!GroundLimbSafety.naturalLeaves(level,leaf,level.getBlockState(leaf)))return;
        var sub=Sable.HELPER.getContaining(level,other);if(sub==null)return;
        var c=WalkerTracker.owner(level,sub.getUniqueId());
        if(c!=null&&FootContactDrive.standaloneGround(c)&&c.walking().stream().anyMatch(l->l.built.segments.contains(sub.getUniqueId())))
            cir.setReturnValue(new CollisionResult(new Vector3d(),true));
    }
}
