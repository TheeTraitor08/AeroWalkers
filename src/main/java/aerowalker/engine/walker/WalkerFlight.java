package aerowalker.engine.walker;
import aerowalker.FuelColors;
import aerowalker.jet.AmphibiousSupport;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.LivingEntity;

import aerowalker.engine.WalkersConfig;
import aerowalker.engine.content.JetFootBlock;
import aerowalker.engine.content.LegFootBlock;
import aerowalker.engine.content.WalkerCoreBlock;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

public final class WalkerFlight {
   public static final double MIN_HOVER = (double)2.0F;
   public static final double MAX_HOVER = (double)8.0F;
   public static final double DEFAULT_HOVER = (double)3.5F;
   private static final double SWAY_MAX = 0.3;
   private static final double SWAY_PER_SPEED = 0.12;
   private static final double SWAY_PER_TURN = 0.9;
   public static final int SPOOL_TICKS = 30;
   private static final double GROUND_PROBE = (double)96.0F;
   public static final double FLIGHT_SPEED = (double)2.5F;
   private static final double MAX_PITCH = Math.toRadians((double)28.0F);
   private static final double MAX_BANK = Math.toRadians((double)32.0F);
   private static final double FULL_TURN = 0.8;

   private WalkerFlight() {
   }

   public static boolean toggle(WalkerCoreBlockEntity be, ServerSubLevel sub, List<LegRuntime> legs, boolean powered) {
      if (JetHeat.blocked(be)) return false;
      if (be.flying) {
         be.jetsStopping = !be.jetsStopping;
         light(be, !be.jetsStopping);
         tell(be, sub, be.jetsStopping ? "aerowalker.flight.off" : "aerowalker.flight.on");
         return true;
      } else if (powered && !be.parked && be.upright()) {
         if (!WalkersConfig.jetFlight()) {
            tell(be, sub, "aerowalker.flight.disabled");
            return false;
         } else if (!aerowalker.Propulsion.canFly(be)) {
            tell(be, sub, "aerowalker.flight.no_jets");
            return false;
         } else if (flooded(be, legs)) {
            tell(be, sub, "aerowalker.flight.flooded");
            return false;
         } else if (!WalkerFuel.hasLava(be)) {
            tell(be, sub, "aerowalker.flight.no_fuel");
            return false;
         } else {
            be.flying = true;
            be.jetsStopping = false;
            be.jetPower = (double)0.0F;
            if (be.hoverHeight < (double)2.0F) {
               be.hoverHeight = (double)3.5F;
            }

            for(LegRuntime leg : legs) {
               leg.state = LegRuntime.State.STANCE;
               leg.grounded = false;
               leg.takeoff = null;
               leg.flightSway = Vec3.ZERO;
            }

            light(be, true);
            tell(be, sub, "aerowalker.flight.on");
            return true;
         }
      } else {
         return false;
      }
   }

   public static void stop(WalkerCoreBlockEntity be, List<LegRuntime> legs) {
      be.flying = false;
      be.jetsStopping = false;
      be.jetPower = (double)0.0F;

      for(LegRuntime leg : legs) {
         leg.flightFoot = null;
         leg.grounded = false;
         leg.state = LegRuntime.State.STANCE;
      }

      light(be, false);
   }

   public static boolean flooded(WalkerCoreBlockEntity be, List<LegRuntime> legs) {

  if(be.getLevel()==null)return false;

  var engines=aerowalker.Propulsion.engines(be);boolean hasDry=false;
  for(var e:engines)if(aerowalker.Propulsion.lift(e)&&(!e.wet()||e.sealed()||e.electric())){hasDry=true;break;}
  return !engines.isEmpty()&&!hasDry;

   }

   static void flameOut(WalkerCoreBlockEntity be, ServerSubLevel sub, List<LegRuntime> legs) {
      stop(be, legs);
      be.jetJump = false;
      tell(be, sub, "aerowalker.flight.flooded_out");
      Level var4 = be.getLevel();
      if (var4 instanceof ServerLevel level) {
         for(LegRuntime leg : legs) {
            if (leg.built.footKind == LegFootBlock.Kind.JET && leg.actualFoot != null) {
               Vec3 at = WalkerFrame.outOfFrame(be.toSurface, be.frameScale, leg.actualFoot);
               level.playSound((Player)null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 0.8F);
               level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.3, at.z, 12, 0.3, 0.2, 0.3, 0.05);
               level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.3, at.z, 6, (double)0.25F, 0.2, (double)0.25F, 0.02);
            }
         }

      }
   }

   public static void tick(WalkerCoreBlockEntity be, ServerSubLevel sub, List<LegRuntime> legs, Vec3 commandVel, Vector3d velocity, int keys, long time) {
      aerowalker.Propulsion.sync(be);

      BlockPos core = be.getBlockPos();
      Pose3dc pose = WalkerFrame.pose(sub.logicalPose(), be.toSurface, be.frameScale);
      Level level = be.getLevel();
      if (level != null) {
         be.hoverHeight=Double.isFinite(be.hoverHeight)?clamp(be.hoverHeight,MIN_HOVER,MAX_HOVER):DEFAULT_HOVER;
         if ((keys & 16) != 0) {
            be.hoverHeight = Math.min((double)8.0F, be.hoverHeight + 0.1);
         }

         if ((keys & 32) != 0) {
            be.hoverHeight = Math.max((double)2.0F, be.hoverHeight - 0.1);
         }

         if (flooded(be, legs)) {
            flameOut(be, sub, legs);
         } else {
            be.jetPower = Math.max((double)0.0F, Math.min((double)1.0F, be.jetPower + (be.jetsStopping ? (double)-1.0F : (double)1.0F) / (double)30.0F));
            if (be.jetsStopping && be.jetPower <= (double)0.0F) {
               stop(be, legs);
            } else {
               double thrust = be.jetPower * be.jetPower * ((double)3.0F - (double)2.0F * be.jetPower);
               if (!be.jetsStopping && !WalkerFuel.burnFlying(be, Math.hypot(velocity.x, velocity.z), thrust)) {
                  be.jetsStopping = true;
                  light(be, false);
                  tell(be, sub, "aerowalker.flight.out_of_fuel");
               }

               Direction facing = aerowalker.legs.LegSettings.forward(be);
               Vec3 right = Vec3.atLowerCornerOf(facing.getClockWise().getNormal());
               Vec3 vLocal = pose.transformNormalInverse(new Vec3(velocity.x, (double)0.0F, velocity.z));
               Vec3 drift = (new Vec3(vLocal.x, (double)0.0F, vLocal.z)).scale(-0.12).add(right.scale(be.yawRate * 0.9));
               boolean waterFlight=aerowalker.FlightSupport.waterSurface(be);
               double groundTop = Double.NEGATIVE_INFINITY;
               double lowestFoot = Double.POSITIVE_INFINITY;

               for(LegRuntime leg : legs) {
                  double reach = leg.built.chain.reach();
                  Vec3 want = drift.scale(reach / (double)4.0F);
                  if (want.length() > 0.3 * reach) {
                     want = want.normalize().scale(0.3 * reach);
                  }

                  leg.flightSway = leg.flightSway.add(want.subtract(leg.flightSway).scale(0.08));
                  Vec3 rest = leg.restFootLocal(core);
                  Vec3 hip = leg.hipLocal(core);
                  leg.flightFoot = rest.add(hip.subtract(rest).scale(0.12)).add(leg.flightSway);
                  leg.state = LegRuntime.State.STANCE;
                  leg.grounded = false;
                  leg.takeoff = null;
                  leg.hangLift = (double)0.0F;
                  leg.anchor = pose.transformPosition(leg.flightFoot);
                  lowestFoot = Math.min(lowestFoot, leg.anchor.y);
                  Vec3 hipW = pose.transformPosition(hip);
                  TerrainProbe.Ground g = waterFlight?null:flightGround(be,level,hipW,reach+96,sub);
                  if (g != null) {
                     groundTop = Math.max(groundTop, g.point().y);
                  }
               }

               double bob = 0.12 * Math.sin((double)time * 0.09) * thrust;
               if(!waterFlight) be.heightError = groundTop == Double.NEGATIVE_INFINITY ? (double)0.0F : groundTop + aerowalker.FlightSupport.effectiveHover(be) * thrust + bob - lowestFoot;
               double cap = aerowalker.legs.TravelDynamics.speedCap(aerowalker.engine.WalkersConfig.jetSpeed(),be.gear,(keys & 128)!=0)*thrust;
               double effort=Math.min(1,Math.max(Math.hypot(be.throttle,be.strafe),Math.min(1,commandVel.horizontalDistance()/.8)));
               double horizontal=commandVel.horizontalDistance();
               be.targetVelocity.set(horizontal>.001?commandVel.x/horizontal*cap*effort:0,0,horizontal>.001?commandVel.z/horizontal*cap*effort:0);
               be.gaitLag = (double)0.0F;
               Vec3 ahead = Vec3.atLowerCornerOf(facing.getNormal());
               double forward = vLocal.x * ahead.x + vLocal.z * ahead.z;
               double accel = (forward - be.lastFlightSpeed) / 0.05;
               be.lastFlightSpeed = forward;
               double slowest = Double.MAX_VALUE;

               for(LegRuntime leg : legs) {
                  slowest = Math.min(slowest, leg.gait().speed());
               }

               double top = aerowalker.engine.WalkersConfig.jetSpeed();
               double share = Math.sqrt(Math.min((double)1.0F, Math.abs(forward) / Math.max((double)1.0F, top)));
               double pitch = clamp(-Math.signum(forward) * MAX_PITCH * share - 0.035 * accel, -MAX_PITCH, MAX_PITCH) + 0.03 * Math.sin((double)time * 0.07);
               double bank = clamp(-be.yawRate / 0.8 * MAX_BANK * (0.3 + 0.7 * share), -MAX_BANK, MAX_BANK) + 0.03 * Math.sin((double)time * 0.053 + (double)1.0F);
               if(!waterFlight) {
                  be.flightPitch += (pitch * thrust - be.flightPitch) * 0.08;
                  be.flightRoll += (bank * thrust - be.flightRoll) * 0.08;
               }
               be.stanceCount = legs.size();
               be.supportScale = (double)1.0F;
               be.comSupported = true;
               be.supportPoint = null;
               be.terrainNormal.set((double)0.0F, (double)1.0F, (double)0.0F);
               be.urgency = (double)0.0F;
               be.crouch = (double)0.0F;
               be.motionRoll *= 0.9;
               be.motionBob *= 0.9;
               if (time % 40L == 0L) {
                  light(be, true);
               }

            }
         }
      }

      updateFlightExhaust(be,sub,legs,commandVel,velocity,keys,time);
      aerowalker.linkage.AirConvoy.afterFlight(be,sub);
      if(aerowalker.FlightSupport.waterSurface(be)) {
         waterHover(be,sub,legs);
      } else {
         aerowalker.linkage.ConvoyUpgrade.suspension(be,sub,legs);
      }
   }

   private static void waterHover(WalkerCoreBlockEntity c,ServerSubLevel s,List<LegRuntime> legs) {
      if(!c.flying) return;
      double power=clamp(c.jetPower,0,1);
      double clearance=clamp(c.hoverHeight,MIN_HOVER,MAX_HOVER)*aerowalker.FlightSupport.localScale(c)*power*power*(3-2*power);
      double error=Double.NEGATIVE_INFINITY;

      for(var engine:aerowalker.Propulsion.engines(c)) {
         if(!aerowalker.Propulsion.lift(engine)||!aerowalker.Propulsion.available(c,engine)) continue;
         Vec3 nozzle=null;
         if(engine.hull()) {
            nozzle=s.logicalPose().transformPosition(Vec3.atCenterOf(engine.entity().getBlockPos()).add(0,-.4,0));
         } else {
            for(var leg:legs) if(engine.entity().getBlockPos().equals(leg.built.footBlockPlot())) {
               Vec3 foot=leg.anchor!=null?leg.anchor:leg.actualFoot;
               if(foot!=null) nozzle=WalkerFrame.outOfFrame(c.toSurface,c.frameScale,foot);
               break;
            }
         }
         if(nozzle==null) continue;
         var ground=TerrainProbe.waterFlightGround(s.getLevel(),nozzle,s);
         if(ground!=null) error=Math.max(error,ground.point().y+clearance*c.frameScale-nozzle.y);
      }

      c.heightError=Double.isFinite(error)?clamp(error/c.frameScale,-8,8):-1;
      c.groundFallRate=0;
      c.terrainNormal.set(0,1,0);
      c.flightPitch=c.flightRoll=c.leanPitch=c.leanRoll=c.motionPitch=c.motionRoll=0;
      c.leanPitchTarget=c.leanRollTarget=0;
   }

   private static double clamp(double v, double lo, double hi) {
      return Math.max(lo, Math.min(hi, v));
   }

   public static void light(WalkerCoreBlockEntity be, boolean on) {
      Level var3 = be.getLevel();
      if (var3 instanceof ServerLevel level) {
         for(LegRuntime leg : be.walking()) {
            if (leg.built.footKind == LegFootBlock.Kind.JET) {
               BlockPos pos = leg.built.footBlockPlot();
               BlockState state = level.getBlockState(pos);
               if (state.getBlock() instanceof JetFootBlock && (Boolean)state.getValue(JetFootBlock.LIT) != on) {
                  level.setBlock(pos, (BlockState)state.setValue(JetFootBlock.LIT, on), 3);
               }
            }
         }

      }
   }

   static void tell(WalkerCoreBlockEntity be, ServerSubLevel sub, String key) {
      if((key.equals("aerowalker.flight.no_fuel")||key.equals("aerowalker.flight.out_of_fuel"))&&!aerowalker.Propulsion.notice(be))return;

      Level var4 = be.getLevel();
      if (var4 instanceof ServerLevel level) {
         Vec3 var7 = sub.logicalPose().transformPosition(Vec3.atCenterOf(be.getBlockPos()));

         for(ServerPlayer p : level.players()) {
            if (p.position().distanceToSqr(var7) < (double)576.0F) {
               p.displayClientMessage(Component.translatable(key), true);
            }
         }

      }
   }

 private static TerrainProbe.Ground flightGround(WalkerCoreBlockEntity be,Level level,Vec3 from,double distance,ServerSubLevel sub){
    var previous=aerowalker.jet.AmphibiousSupport.FLIGHT_PROBE.get();aerowalker.jet.AmphibiousSupport.FLIGHT_PROBE.set(aerowalker.FlightSupport.waterSurface(be));try{return TerrainProbe.down(level,from,distance,sub);}finally{if(previous==null)aerowalker.jet.AmphibiousSupport.FLIGHT_PROBE.remove();else aerowalker.jet.AmphibiousSupport.FLIGHT_PROBE.set(previous);}
 }

 private static void updateFlightExhaust(WalkerCoreBlockEntity c,ServerSubLevel s,List<LegRuntime> legs,Vec3 forward,Vector3d velocity,int keys,long time){

  aerowalker.Propulsion.sync(c);
  if(!c.flying)return;

  var hullJets=aerowalker.Propulsion.engines(c);
  if(!c.jetsStopping&&!aerowalker.FlightSupport.waterSurface(c)){
   double correction=Double.NEGATIVE_INFINITY;
   for(var engine:hullJets){
    if(!engine.hull()||!aerowalker.Propulsion.lift(engine)||!aerowalker.Propulsion.available(c,engine))continue;
    if(dev.ryanhcode.sable.Sable.HELPER.getContaining(c.getLevel(),engine.entity().getBlockPos())!=s)continue;
    var nozzle=s.logicalPose().transformPosition(Vec3.atCenterOf(engine.entity().getBlockPos()).add(0,-.4,0));
    var prior=AmphibiousSupport.FLIGHT_PROBE.get();AmphibiousSupport.FLIGHT_PROBE.set(engine.sealed()||engine.electric());
    try{var ground=aerowalker.engine.walker.TerrainProbe.down(s.getLevel(),nozzle.add(0,.2,0),64,s);if(ground!=null)correction=Math.max(correction,ground.point().y+aerowalker.FlightSupport.effectiveHover(c)*c.jetPower-nozzle.y);}
    finally{if(prior==null)AmphibiousSupport.FLIGHT_PROBE.remove();else AmphibiousSupport.FLIGHT_PROBE.set(prior);}
   }
   if(Double.isFinite(correction))c.heightError=Math.max(-8,Math.min(8,correction));
  }
  if(!aerowalker.FlightSupport.waterSurface(c)) aerowalker.legs.FlightLookahead.update(c,s,legs,forward,velocity);
  if(time%5!=0)return;
  var level=s.getLevel();
  for(var leg:legs){if(leg.built.footKind!=LegFootBlock.Kind.JET)continue;
   if(leg.actualFoot==null||c.jetPower<.25||!(level.getBlockState(leg.built.footBlockPlot()).getBlock() instanceof aerowalker.engine.content.JetFootBlock)||!level.getBlockState(leg.built.footBlockPlot()).getValue(aerowalker.engine.content.JetFootBlock.LIT)||aerowalker.ElectricDrive.ion(level.getBlockEntity(leg.built.footBlockPlot())))continue;
   Vec3 foot=aerowalker.engine.walker.WalkerFrame.outOfFrame(c.toSurface,c.frameScale,leg.actualFoot);
   boolean water=AmphibiousSupport.isWaterproof(level.getBlockEntity(leg.built.footBlockPlot()));
   double radius=water?.65:.4, length=water?2.2:1.7;
   AABB box=new AABB(foot.x-radius,foot.y-length,foot.z-radius,foot.x+radius,foot.y-.1,foot.z+radius);
   boolean radioactive=level.getBlockState(leg.built.footBlockPlot()).hasProperty(FuelColors.FLAME)&&level.getBlockState(leg.built.footBlockPlot()).getValue(FuelColors.FLAME)==11;
   var radiation=net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getHolder(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.MOB_EFFECT,net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("createnuclear","radiation")));
   for(var victim:level.getEntitiesOfClass(LivingEntity.class,box)){if(!victim.fireImmune()){victim.hurt(level.damageSources().inFire(),radioactive?4:2);victim.setRemainingFireTicks(Math.max(radioactive?100:40,victim.getRemainingFireTicks()));}if(radioactive)radiation.ifPresent(effect->victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(effect,100,0)));}
   if(radioactive&&level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOFIRETICK)){
    var floor=aerowalker.engine.walker.TerrainProbe.down(level,foot.add(0,.1,0),length,s);
    if(floor!=null){var pos=net.minecraft.core.BlockPos.containing(floor.point().add(0,.05,0));if(level.isLoaded(pos)&&level.getBlockState(pos).isAir()&&level.getFluidState(pos).isEmpty()&&net.minecraft.world.level.block.Blocks.FIRE.defaultBlockState().canSurvive(level,pos))level.setBlockAndUpdate(pos,net.minecraft.world.level.block.Blocks.FIRE.defaultBlockState());}
   }
  }
 }
}
