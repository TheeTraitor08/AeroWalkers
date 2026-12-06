package aerowalker.engine.walker;

import aerowalker.engine.content.WalkerCoreBlock;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

public final class WalkerSwim {
   static final double DRAFT = 0.35;
   private static final double STROKES_BASE = 0.35;
   private static final double STROKES_PER_GEAR = 0.06;
   private static final double STROKES_PER_SPEED = 0.035;
   private static final double STROKE = 0.22;
   private static final double TUCK = (double)0.25F;
   private static final double LIFT_RATE = 0.08;
   private static final double SINK_RATE = 0.15;

   private WalkerSwim() {
   }

   static double surface(Level level, Vec3 point) {
      Vec3 world = WalkerFrame.toWorld(point);
      BlockPos pos = BlockPos.containing(world);
      if (!level.getFluidState(pos).is(FluidTags.WATER)) {
         return Double.NaN;
      } else {
         for(int i = 0; i < 64 && level.getFluidState(pos.above()).is(FluidTags.WATER); ++i) {
            pos = pos.above();
         }

         return WalkerFrame.fromWorld(new Vec3(world.x, (double)((float)pos.getY() + level.getFluidState(pos).getHeight(level, pos)), world.z)).y;
      }
   }

   static boolean tick(WalkerCoreBlockEntity be, ServerSubLevel sub, List<LegRuntime> legs, Pose3dc pose, Vec3 com, Vec3 commandVel, Vector3d velocity, long time) {
      aerowalker.linkage.ConvoyUpgrade.swimPrepare(be,sub,com);
      if(aerowalker.legs.FootModes.underwater(be,legs))return false;

      Level level = be.getLevel();
      if (level != null && !be.flying && aerowalker.linkage.ConvoyUpgrade.swimUpright(be)) {
         Vec3 coreWorld=pose.transformPosition(Vec3.atCenterOf(be.getBlockPos()));
         double top = surface(level, coreWorld);
         boolean coreWet=Double.isFinite(top);
         if (Double.isNaN(top)) {
            top = surface(level, coreWorld.subtract((double)0.0F, (double)1.0F, (double)0.0F));
         }

         if (Double.isNaN(top)) {
            top = surface(level, coreWorld.subtract((double)0.0F, be.standComHeight + (double)0.5F, (double)0.0F));
         }

         if (Double.isNaN(top)) {
            if (!be.swimming) {
               learnStandHeight(be, legs, com);
            }

            if (be.swimming) {
               stop(be, legs);
            }

            return false;
         } else {
            TerrainProbe.Ground bed = TerrainProbe.down(level, coreWorld.add((double)0.0F, (double)0.5F, (double)0.0F), be.standComHeight * (double)3.0F + (double)48.0F, sub);
            double stand=legs.stream().mapToDouble(leg->Math.max(.5,coreWorld.y-pose.transformPosition(leg.restFootLocal(be.getBlockPos())).y)).average().orElse(be.standComHeight);
            double depth = bed == null ? Double.POSITIVE_INFINITY : top - bed.point().y;
            int groundedShore=0;
            for(LegRuntime leg:legs)if(leg.grounded && leg.anchor!=null && leg.anchor.y>=top-.65)groundedShore++;
            if (!be.swimming && (coreWet || depth > stand * .95 && groundedShore<Math.max(1,(legs.size()+1)/2))) {
               be.swimming = true;
            } else if (be.swimming && !coreWet && depth < stand * .85) {
               stop(be, legs);
               return false;
            }

            if (!be.swimming) {
               return false;
            } else {
               boolean moving = commandVel.horizontalDistance() > .08;
               Vec3 dir = moving ? new Vec3(commandVel.x,0,commandVel.z).normalize() : Vec3.ZERO;
               java.util.Map<LegRuntime,Vec3> targets = new java.util.HashMap<>();
               int bankContacts = 0;
               double bankHeight = Double.NEGATIVE_INFINITY;
               double candidateHeight=Double.NEGATIVE_INFINITY;
               boolean shoreAssist=GroundLimbSafety.shoreEligible(be);
               for (LegRuntime leg : legs) {
                  if (leg.actualFoot != null) {
                     var contact = aerowalker.legs.GroundProbe.contact(be,sub,leg,leg.actualFoot,.35,.25);
                     if (contact != null && aerowalker.legs.TravelDynamics.shoreContact(leg.actualFoot.y-contact.point().y,contact.point().y,top)) {
                        Vec3 anchor = shoreAssist?contact.point():leg.grounded && leg.anchor != null ? leg.anchor : contact.point();
                        if (WalkerBrain.reachable(leg,pose,be.getBlockPos(),anchor)) {
                           targets.put(leg,anchor); leg.grounded=true;
                           if(shoreAssist){leg.shoreTarget=null;leg.shoreStage=0;}
                           bankContacts++; bankHeight=Math.max(bankHeight,contact.point().y); continue;
                        }
                     }
                  }
                  leg.grounded=false;
                  if (moving) {
                     Vec3 next = shoreFoot(be,sub,leg,pose,dir,top);
                     if(shoreAssist){
                        if(next!=null){
                           candidateHeight=Math.max(candidateHeight,next.y);
                           next=shoreWaypoint(be,leg,pose,next);
                        }else{leg.shoreTarget=null;leg.shoreStage=0;}
                     }
                     if (next!=null) targets.put(leg,next);
                  }
               }
               if (!coreWet && bankContacts >= Math.max(1,(legs.size()+1)/2)) {
                  stop(be,legs); return false;
               }
               double lift = bankContacts == 0 ? 0 : Math.max(0,bankHeight + .75*be.standComHeight - (top-DRAFT));
               if(shoreAssist&&moving&&bankContacts==0&&Double.isFinite(candidateHeight))
                  lift=Math.max(lift,Math.min(.75,Math.max(.15,candidateHeight-top+.20)));
               be.swimLift += Math.max(-0.15, Math.min(0.08, lift - be.swimLift));
               double bob = moving ? .025*Math.sin(time*.12)*Math.max(0,1-be.swimLift) : 0;
               be.stanceCoreHeight=top+be.swimLift;
               be.stanceHeightTick=time;
               be.heightError = be.stanceCoreHeight - coreWorld.y;
               double cap=aerowalker.legs.TravelDynamics.speedCap(aerowalker.engine.WalkersConfig.swimSpeed(),be.gear,(be.input & 128)!=0);

               if(bankContacts>0) cap*=Math.max(.45,1-.55*bankContacts/(double)Math.max(1,legs.size()));
               double effort=Math.min(1,Math.max(Math.hypot(be.throttle,be.strafe),Math.min(1,commandVel.horizontalDistance()/.8)));
               be.targetVelocity.set(dir.x*cap*effort,0,dir.z*cap*effort);
               be.gaitLag = (double)0.0F;
               be.stanceCount = legs.size();
               be.supportScale = (double)1.0F;
               be.comSupported = true;
               be.supportPoint = null;
               be.terrainNormal.set((double)0.0F, (double)1.0F, (double)0.0F);
               be.urgency = (double)0.0F;
               be.crouch = (double)0.0F;
               be.motionRoll *= 0.9;
               be.motionBob *= 0.9;
               double speed = Math.hypot(velocity.x, velocity.z);
               double pitch = moving ? .025*Math.sin(time*.07) + .02*Math.min(1,speed/4) : 0;
               double roll = (moving ? .025*Math.sin(time*.05+1) : 0)-.10*be.yawRate;
               be.flightPitch += (pitch - be.flightPitch) * 0.08;
               be.flightRoll += (roll - be.flightRoll) * 0.08;
               row(be, legs, pose, speed, top, targets);
               return true;
            }
         }
      } else {
         if (be.swimming) {
            stop(be, legs);
         }

         return false;
      }
   }

   private static void row(WalkerCoreBlockEntity be, List<LegRuntime> legs, Pose3dc pose, double speed, double top, java.util.Map<LegRuntime,Vec3> targets) {
      BlockPos core = be.getBlockPos();
      Direction facing = aerowalker.legs.LegSettings.forward(be);
      Vec3 ahead = Vec3.atLowerCornerOf(facing.getNormal());
      double paddling = Math.max(Math.abs(be.throttle), Math.min((double)1.0F, Math.abs(be.yawRate) / 0.8));
      double strokes = paddling * (0.35 + 0.06 * WalkerBrain.GEAR_SPEED[be.gear]) + 0.035 * speed;
      be.swimPhase = (be.swimPhase + (Math.PI * 2D) * strokes * 0.05) % (Math.PI * 2D);
      be.swimStroke += (Math.min((double)1.0F, paddling + speed / (double)3.0F) - be.swimStroke) * 0.1;

      for(LegRuntime leg : legs) {
         double reach = leg.built.chain.reach();
         Vec3 rest = leg.restFootLocal(core);
         Vec3 hip = leg.hipLocal(core);
         Vec3 target=targets.get(leg);
         if (target!=null) {
            leg.flightFoot=pose.transformPositionInverse(target);
         } else {
            double a = be.swimPhase + (double)leg.order * Math.PI / (double)2.0F + (leg.side > 0 ? Math.PI : (double)0.0F);
            Vec3 tucked = rest.add(hip.subtract(rest).scale(.12 + .13*be.swimStroke));
            double r = 0.22 * reach * be.swimStroke;
            leg.flightFoot = tucked.add(ahead.scale(r * Math.cos(a))).add((double)0.0F, (double)0.5F * r * Math.sin(a), (double)0.0F);
         }

         leg.state = LegRuntime.State.STANCE;
         leg.grounded = target != null && leg.grounded;
         leg.takeoff = null;
         leg.hangLift = (double)0.0F;
         leg.anchor = target!=null ? target : pose.transformPosition(leg.flightFoot);
         Level var24 = be.getLevel();
         if (var24 instanceof ServerLevel level) {
            if (be.swimStroke > 0.3 && Math.abs(leg.anchor.y - top) < 0.6 && level.random.nextInt(6) == 0) {
               Vec3 at = WalkerFrame.toWorld(new Vec3(leg.anchor.x, top, leg.anchor.z));
               level.sendParticles(ParticleTypes.SPLASH, at.x, at.y, at.z, 6, 0.3, 0.05, 0.3, 0.1);
            }
         }
      }

   }

   private static @Nullable Vec3 shoreFoot(WalkerCoreBlockEntity be, ServerSubLevel sub, LegRuntime leg, Pose3dc pose, Vec3 dir, double top) {
      BlockPos core=be.getBlockPos();
      Vec3 hip=pose.transformPosition(leg.hipLocal(core));
      Vec3 neutral=pose.transformPosition(leg.restFootLocal(core));
      double reach=leg.built.chain.motionReach();
      double span=Math.min(12,Math.max(.7,reach*.8));
      Vec3 across=new Vec3(-dir.z,0,dir.x);
      var own=aerowalker.legs.GroundProbe.ownIds(be,sub);

      if(GroundLimbSafety.shoreEligible(be)){
         if(leg.shoreTarget!=null&&WalkerBrain.reachable(leg,pose,core,leg.shoreTarget)
             && leg.shoreTarget.subtract(hip).dot(dir)>-reach*.25){
            var hit=aerowalker.legs.GroundProbe.plannedContact(be,sub,leg,leg.shoreTarget,.22,.25);
            if(hit!=null&&Math.abs(hit.point().y-leg.shoreTarget.y)<.25&&!hit.state().is(net.minecraft.tags.BlockTags.LOGS))return leg.shoreTarget;
         }
         Vec3 best=null;double score=-Double.MAX_VALUE;

         for(Vec3 base:new Vec3[]{neutral,hip})for(double d=.25;d<=span+.01;d+=Math.max(.4,span/10)){
            for(double side:new double[]{0,-.5,.5,-1,1}){
               Vec3 probe=base.add(dir.scale(d)).add(across.scale(side));
               double high=Math.min(hip.y+reach*.30,top+Math.max(1.5,leg.gait().stepHeight()+1));
               var g=aerowalker.legs.GroundProbe.plannedContact(be,sub,leg,new Vec3(probe.x,top,probe.z),Math.max(.8,high-top),.72);
               if(g==null||g.point().y<top-.55||g.state().is(net.minecraft.tags.BlockTags.LOGS))continue;
               Vec3 p=g.point();if(!WalkerBrain.reachable(leg,pose,core,p))continue;
               if(legsTooClose(be,leg,p))continue;
               Vec3 from=leg.actualFoot!=null?leg.actualFoot:neutral;
               double value=2*p.subtract(hip).dot(dir)/Math.max(1,reach)-.18*from.distanceTo(p)+.35*Math.min(1,p.y-top);
               if(value>score){score=value;best=p;}
            }
         }
         return best;
      }
      for(double d=.25;d<=span+.01;d+=Math.max(.5,span/8)) {
         for(double side:new double[]{0,-.5,.5}) {
            Vec3 probe=neutral.add(dir.scale(d)).add(across.scale(side));
            double high=Math.max(top+.8,hip.y+Math.min(2,reach*.3));
            var ground=aerowalker.legs.GroundProbe.down(be,sub,new Vec3(probe.x,high-.1,probe.z),.1,Math.max(.5,high-top+.65),own);
            if(ground==null||ground.point().y<top-.65)continue;
            Vec3 p=ground.point();
            if(!WalkerBrain.reachable(leg,pose,core,p))continue;
            return p;
         }
      }
      return null;
   }

   private static boolean legsTooClose(WalkerCoreBlockEntity be,LegRuntime self,Vec3 p){
      for(var l:be.walking())if(l!=self){Vec3 other=l.grounded?l.anchor:l.shoreTarget;if(other!=null&&Math.hypot(other.x-p.x,other.z-p.z)<.6)return true;}
      return false;
   }

   private static Vec3 shoreWaypoint(WalkerCoreBlockEntity be,LegRuntime leg,Pose3dc pose,Vec3 target){
      if(leg.shoreTarget==null||leg.shoreTarget.distanceToSqr(target)>.20){leg.shoreTarget=target;leg.shoreStage=0;}
      Vec3 from=leg.actualFoot;
      if(from==null)return target;
      double clearance=Math.min(.55,Math.max(.18,leg.gait().stepHeight()*.4));
      double high=target.y+clearance;
      double horizontal=Math.hypot(from.x-target.x,from.z-target.z);
      if(leg.shoreStage==0&&from.y>=high-.10)leg.shoreStage=1;
      if(leg.shoreStage==1&&horizontal<.22)leg.shoreStage=2;
      Vec3 desired=leg.shoreStage==0?new Vec3(from.x,Math.max(from.y,high),from.z):leg.shoreStage==1?new Vec3(target.x,high,target.z):target;
      double max=Math.max(.15,Math.min(.55,leg.gait().speed()*.13));
      Vec3 delta=desired.subtract(from);
      if(delta.length()>max)desired=from.add(delta.normalize().scale(max));
      if(WalkerBrain.reachable(leg,pose,be.getBlockPos(),desired))return desired;

      for(double fraction:new double[]{.75,.5,.25}){
         Vec3 candidate=from.lerp(desired,fraction);
         if(WalkerBrain.reachable(leg,pose,be.getBlockPos(),candidate))return candidate;
      }
      leg.shoreStage=1;
      Vec3 shortLift=from.lerp(target,.15).add(0,Math.min(.15,clearance),0);
      return WalkerBrain.reachable(leg,pose,be.getBlockPos(),shortLift)?shortLift:from;
   }

   static void stop(WalkerCoreBlockEntity be, List<LegRuntime> legs) {
      be.swimming = false;
      be.stanceCoreHeight=Double.NaN;
      be.swimLift = (double)0.0F;
      be.swimStroke = (double)0.0F;

      for(LegRuntime leg : legs) {
         leg.flightFoot = null;
         leg.shoreTarget=null;leg.shoreStage=0;
         if (!leg.grounded && leg.actualFoot!=null) leg.anchor=leg.actualFoot;
         leg.state = LegRuntime.State.STANCE;
      }

   }

   private static void learnStandHeight(WalkerCoreBlockEntity be, List<LegRuntime> legs, Vec3 com) {
      double feet = (double)0.0F;
      int n = 0;

      for(LegRuntime leg : legs) {
         if (leg.state == LegRuntime.State.STANCE && leg.grounded && leg.anchor != null) {
            feet += leg.anchor.y;
            ++n;
         }
      }

      if (n >= Math.max(1, legs.size() / 2)) {
         be.standComHeight += (com.y - feet / (double)n - be.standComHeight) * 0.05;
      }
   }
}
