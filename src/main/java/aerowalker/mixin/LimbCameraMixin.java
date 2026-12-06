package aerowalker.mixin;
import aerowalker.client.LimbCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.level.ClipContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(Camera.class)
public abstract class LimbCameraMixin {
 @ModifyArg(method="getMaxZoom",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/BlockGetter;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"),index=0,require=0)
 private ClipContext aw$ignoreOwnLimbs(ClipContext context){return LimbCamera.configure(context);}
}
