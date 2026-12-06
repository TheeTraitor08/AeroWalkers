package aerowalker.mixin;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import aerowalker.linkage.SolidChain;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=SubLevelPhysicsSystem.class,remap=false)
public abstract class ChainPhysicsLifecycleMixin {
 @Inject(method="tickPipelinePhysics",at=@At("HEAD"))
 private void aw$beforePhysics(ServerSubLevelContainer container,CallbackInfo ci){SolidChain.tick(((SubLevelPhysicsSystem)(Object)this).getLevel());}
}
