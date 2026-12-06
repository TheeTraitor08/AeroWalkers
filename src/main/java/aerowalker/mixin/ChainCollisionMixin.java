package aerowalker.mixin;
import aerowalker.linkage.ChainWalkway;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(Entity.class)
public abstract class ChainCollisionMixin {
 @Unique private AABB ce$beforeMove;
 @Unique private static boolean ce$eligible(Entity e){return e instanceof LivingEntity&&!e.noPhysics&&!e.isPassenger();}
 @Inject(method="move",at=@At("HEAD")) private void ce$remember(MoverType type,Vec3 motion,CallbackInfo ci){Entity e=(Entity)(Object)this;ce$beforeMove=ce$eligible(e)?e.getBoundingBox():null;}

 @Unique private static double ce$floor(Entity e,AABB dest,double min,double max){
  if(max<min)return Double.NEGATIVE_INFINITY;
  return ChainWalkway.floor(e.level(),dest,min,max);
 }
 @Inject(method="collide",at=@At("RETURN"),cancellable=true,require=1)
 private void ce$chainCollision(Vec3 motion,CallbackInfoReturnable<Vec3> cir){
  Entity e=(Entity)(Object)this;if(!ce$eligible(e)||motion.y>.01)return;
  Vec3 v=cir.getReturnValue();AABB box=e.getBoundingBox();double feet=box.minY;
  double atStart=ce$floor(e,box,feet-.20,feet+.06);
  boolean walking=Double.isFinite(atStart)||e.onGround();
  double max=feet+(walking?.52:.015);double min=Math.min(feet,feet+v.y)-(walking?.12:0);
  AABB dest=box.move(v.x,0,v.z);double floor=ce$floor(e,dest,min,max);
  if(!Double.isFinite(floor)||floor<=feet+v.y+1e-6)return;
  double dy=floor-feet;
  if(dy>0&&!e.level().noCollision(e,box.move(v.x,dy,v.z)))return;

  cir.setReturnValue(new Vec3(v.x,dy,v.z));
 }
 @Inject(method="move",at=@At("RETURN")) private void ce$finish(MoverType type,Vec3 motion,CallbackInfo ci){
  Entity e=(Entity)(Object)this;AABB before=ce$beforeMove;ce$beforeMove=null;
  if(before==null||motion.y>.01||!ce$eligible(e))return;
  AABB after=e.getBoundingBox();double old=before.minY,feet=after.minY;
  boolean walking=Double.isFinite(ce$floor(e,before,old-.20,old+.06));
  double floor=ce$floor(e,after,Math.min(old,feet)-.025,Math.max(feet,old+(walking?.52:.025)));
  if(!Double.isFinite(floor)||floor<feet-.025||floor>Math.max(old+.025,feet+.52))return;
  if(floor>feet+1e-6){if(!e.level().noCollision(e,after.move(0,floor-feet,0)))return;e.setPos(e.getX(),e.getY()+floor-feet,e.getZ());}
  Vec3 v=e.getDeltaMovement();if(v.y<0)e.setDeltaMovement(v.x,0,v.z);e.setOnGround(true);e.fallDistance=0;
 }
}
