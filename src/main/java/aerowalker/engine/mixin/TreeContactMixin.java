package aerowalker.engine.mixin;

import aerowalker.engine.walker.GroundLimbSafety;
import aerowalker.engine.walker.WalkerTracker;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.block.BlockWithSubLevelCollisionCallback;
import dev.ryanhcode.sable.api.physics.callback.BlockSubLevelCollisionCallback;
import dev.ryanhcode.sable.api.physics.callback.BlockSubLevelCollisionCallback.CollisionResult;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets="dev.ryanhcode.sable.physics.impl.rapier.collider.RapierVoxelColliderBakery",remap=false)
public abstract class TreeContactMixin {
    @Redirect(method="buildPhysicsDataForBlock",at=@At(value="INVOKE",target="Ldev/ryanhcode/sable/api/block/BlockWithSubLevelCollisionCallback;sable$getCallback(Lnet/minecraft/world/level/block/state/BlockState;)Ldev/ryanhcode/sable/api/physics/callback/BlockSubLevelCollisionCallback;"))
    private BlockSubLevelCollisionCallback aerowalker$treeCallback(BlockState state){
        var original=BlockWithSubLevelCollisionCallback.sable$getCallback(state);
        if(!state.is(BlockTags.LOGS))return original;
        return (pos,other,normal,velocity)->{
            var system=SubLevelPhysicsSystem.getCurrentlySteppingSystem();
            if(system!=null && other!=null){
                var level=system.getLevel();
                var part=Sable.HELPER.getContaining(level,other);
                if(part!=null && Sable.HELPER.getContaining(level,pos)==null){
                    var core=WalkerTracker.owner(level,part.getUniqueId());
                    if(core!=null) for(var leg:core.walking())
                        if(leg.built.segments.contains(part.getUniqueId()) && GroundLimbSafety.logContact(core,leg,pos))
                            return new CollisionResult(new Vector3d(),true);
                }
            }
            return original==null?CollisionResult.NONE:original.sable$onCollision(pos,other,normal,velocity);
        };
    }
}
