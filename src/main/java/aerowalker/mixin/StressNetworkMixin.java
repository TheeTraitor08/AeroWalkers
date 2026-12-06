package aerowalker.mixin;
import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.StabilizerEntity;
import java.util.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(value=KineticNetwork.class,remap=false)
public abstract class StressNetworkMixin {
 @Shadow public Long id;
 @Shadow public Map<KineticBlockEntity,Float> members;
 @Shadow private int unloadedMembers;
 @Shadow private float unloadedStress;
 @Unique private boolean aw$containsWalker;
 @Unique private static boolean aw$aero(KineticBlockEntity e){return e instanceof WalkerCoreBlockEntity||e instanceof StabilizerEntity;}
 @Unique private boolean aw$valid(KineticBlockEntity e){return !e.isRemoved()&&Objects.equals(id,e.network)&&e.getLevel()!=null&&(!e.getLevel().hasChunkAt(e.getBlockPos())||e.getLevel().getBlockEntity(e.getBlockPos())==e);}

 @Inject(method="updateStressFor",at=@At("HEAD"),cancellable=true)
 private void aw$rejectStale(KineticBlockEntity e,float stress,CallbackInfo ci){if(aw$aero(e)&&(!aw$valid(e)||!members.containsKey(e)||!Float.isFinite(stress)||stress<0))ci.cancel();}
 @Inject(method="calculateStress",at=@At("HEAD"))
 private void aw$reconcile(CallbackInfoReturnable<Float> ci){
  for(var it=members.entrySet().iterator();it.hasNext();){var e=it.next().getKey();if(aw$aero(e)){aw$containsWalker=true;if(!aw$valid(e))it.remove();}}

  if(aw$containsWalker&&unloadedMembers<=0)unloadedStress=0;
 }
}
