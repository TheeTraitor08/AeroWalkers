package aerowalker.engine.content;
import aerowalker.ElectricDrive;
import aerowalker.CorePorts;

import aerowalker.engine.ModContent;
import aerowalker.engine.WalkerEngine;
import aerowalker.engine.walker.BuiltLeg;
import aerowalker.engine.walker.BuiltLegAssembler;
import aerowalker.engine.walker.BuiltLegDriver;
import aerowalker.engine.walker.LegRuntime;
import aerowalker.engine.walker.TerrainProbe;
import aerowalker.engine.walker.WalkerBrain;
import aerowalker.engine.walker.WalkerCargo;
import aerowalker.engine.walker.WalkerCopy;
import aerowalker.engine.walker.WalkerDeferred;
import aerowalker.engine.walker.WalkerFold;
import aerowalker.engine.walker.WalkerFrame;
import aerowalker.engine.walker.WalkerPhysics;
import aerowalker.engine.walker.WalkerRemnants;
import aerowalker.engine.walker.WalkerTracker;
import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.schematic.SubLevelSchematicSerializationContext.Type;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.slf4j.Logger;

public class WalkerCoreBlockEntity extends KineticBlockEntity implements BlockEntitySubLevelActor {
   public final List<LegRuntime> legs = new ArrayList<>();
   public final Map<UUID, WalkerCargo.Carried> carried = new LinkedHashMap<>();
   public final List<PhysicsConstraintHandle> worldHolds = new ArrayList<>();
   private @Nullable UUID walkerId;
   public final List<PhysicsConstraintHandle> crossFilters = new ArrayList<>();
   public boolean parked;
   public boolean flying;
   public boolean flightKeyHeld;
   public @Nullable Vector3d dashVelocity;
   public int dashCarry;
   public long dashReadyAt;
   public boolean dashKeyHeld;
   public boolean grabKeyHeld;
   public double dashCharge;
   public boolean swimming;
   public double standComHeight = (double)3.0F;
   public double swimPhase;
   public double swimStroke;
   public double swimLift;
   public boolean jetsStopping;
   public double jetPower;
   public double jetHeat;
   public boolean jetHeatLocked;
   public double flightPitch;
   public double flightRoll;
   public double lastFlightSpeed;
   public boolean jetJump;
   public int jetJumpTicks;
   public double fuelOwed;
   public long lavaBurnt;
   public static final int LAVA_CAPACITY = 4000;
   public final FluidTank lavaTank = new FluidTank(4000, aerowalker.Fuels::accepts) {
      protected void onContentsChanged() {
         WalkerCoreBlockEntity.this.lavaChanged = true;
         WalkerCoreBlockEntity.this.setChanged();
      }
   };
   private boolean lavaChanged;
   public final Vector3d surfaceUp = new Vector3d((double)0.0F, (double)1.0F, (double)0.0F);
   public final Quaterniond toSurface = new Quaterniond();
   public double frameScale = (double)1.0F;
   public @Nullable Vector3d targetUp;
   public boolean climbing;
   public boolean spikesArmed;
   public boolean suctionOff;
   public int unheldTicks;
   public long nextSurfaceCheck;
   public @Nullable Quaterniond hullOrientation;
   public double hoverHeight = (double)3.5F;
   public double heightOffset;
   public int input;
   public long lastInputTime;
   public double throttle;
   public double strafe;
   public int idleTicks;
   public int stepCount;
   public int gear = 1;
   public double gaitLag;
   public boolean jointsReady;
   public long structureSignature;
   public @Nullable List<Vec3> undersides;
   public long undersideSignature;
   public double hullClearance = Double.MAX_VALUE;
   public int seenEdits = -1;
   private boolean remnantChecked;
   public boolean folded;
   public long splitSignature;
   public boolean rebuildQueued;
   public double leanRollTarget;
   public double leanPitchTarget;
   public double mouseTurn;
   public double mouseTurnRate;
   public int mouseTurnTicks;
   public double leanRoll;
   public double leanPitch;
   public double urgency;
   public double motionRoll;
   public double motionPitch;
   public double motionBob;
   public double terrainWalkPace=1;
   public double motionLanding, motionFallSpeed;
   private long gaitSampleTick = Long.MIN_VALUE;
   public double gaitSampleTime, gaitSampleDt = .05;

   public boolean motionWasSupported;
   public int urgencyCause;
   public double skated;
   public int lostFooting;
   public int blockedTotal;
   public int letGo;
   public int airSteps;
   public int unsupportedTicks;
   public boolean tippingOver;
   public int backSteps;
   public double turnRate;
   public double turnLimit = (double)1.0F;
   public int missingChecks;
   public long swingTicksTotal;
   public double swingHeightTotal;
   public int recoverTicks;
   public double lastFallSpeed;
   public double parkDrop;
   public double parkGoal;
   public double load = (double)1.0F;
   public double totalMass;
    
   public double lastSupportHullMass=Double.NaN, lastSupportAssemblyMass=Double.NaN;
   public double massSettleTime;
   public double lastSupportVerticalSpeed=Double.NaN, projectedPreStepY;
   public int projectedLandingState;  
   public int unpoweredTicks;
   public boolean spreadForParked;
   public final Vector3d targetVelocity = new Vector3d();
   public double heightError;

   public double stanceCoreHeight=Double.NaN;
   public long stanceHeightTick=Long.MIN_VALUE;
   public double groundFallRate;
   public double desiredYaw;
   public double airYaw = Double.NaN;
   public boolean yawInitialised;
   public double yawRate;
   public int stanceCount;
   public double friction = (double)1.0F;
   public boolean comSupported = true;
   public double supportScale = (double)1.0F;
   public @Nullable Vec3 supportPoint;
   public Vec3 assemblyComOffset=Vec3.ZERO;
   public List<double[]> groundFootprint=List.of();
   public int groundFootCount;
   public double groundLoadUnits;
   public boolean jumpCharging;
   public double jumpCharge;
   public int jumpAim;
   public double jumpVelocity;
   public @Nullable Vec3 jumpPush;
   public int airTicks;
   public double crouch;
   public double gallopPhase;
   public final Vector3d terrainNormal = new Vector3d((double)0.0F, (double)1.0F, (double)0.0F);
   public int latchedInput;
   public int manualLimb;
   public int manualUp;
   public int manualFwd;
   public int limbSeenUp;
   public int limbSeenFwd;
   public float pilotYaw;

   public boolean upright() {
      return WalkerFrame.isWorld(this.toSurface);
   }

   public boolean groundPoseValid(ServerSubLevel hull) {
      var up=hull.logicalPose().orientation().transform(new Vector3d(0,1,0));
      return up.isFinite() && up.dot(surfaceUp) > .42;
   }

   public void invalidateGroundSupport() {
      stanceCount=0; stanceCoreHeight=Double.NaN; stanceHeightTick=Long.MIN_VALUE; supportPoint=null; groundFootprint=List.of(); groundFootCount=0; groundLoadUnits=0;
      heightError=0; groundFallRate=0; targetVelocity.zero();
      comSupported=false; supportScale=0; tippingOver=false;
      motionRoll=0; motionPitch=0; motionBob=0; motionWasSupported=false;
   }

   public void releaseUnsupportedPose() {
      terrainWalkPace=1;
      stanceCount=0; stanceCoreHeight=Double.NaN; supportPoint=null; groundFootprint=List.of(); groundFootCount=0; groundLoadUnits=0;
      heightError=0; groundFallRate=0; targetVelocity.zero();
      comSupported=false; supportScale=0; tippingOver=false;
      jumpCharging=false; jumpCharge=0; jumpVelocity=0; jumpPush=null;
      crouch=0; airTicks=0; yawInitialised=false;
      for(var l:walking()) {
         l.grounded=false; l.groundSeek=false; l.reachForGround=false;
         l.state=LegRuntime.State.STANCE; l.jumpReleased=false;
         l.takeoff=null; l.hangLift=0;
      }
   }

   public boolean selfBalancing() {
      int walking = 0;
      boolean allPlanar = true;

      for(LegRuntime leg : this.legs) {
         if (!leg.arm && !leg.damaged) {
            ++walking;
            allPlanar &= leg.gait().planar();
         }
      }

      return walking < 3 || walking <= 4 && allPlanar;
   }

   public WalkerCoreBlockEntity(BlockPos pos, BlockState state) {
      super((BlockEntityType)ModContent.WALKER_CORE_BE.get(), pos, state);
   }

   public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
      super.addBehaviours(behaviours);
   }

   public UUID walkerId() {
      if (this.walkerId == null) {
         this.walkerId = UUID.randomUUID();
         this.setChanged();
      }

      return this.walkerId;
   }

   public static @Nullable WalkerCoreBlockEntity linked(MinecraftServer server, UUID id) {
      WalkerTracker.Located at = WalkerTracker.find(id);
      if (at == null) {
         return null;
      } else {
         ServerLevel level = server.getLevel(at.level());
         WalkerCoreBlockEntity var10000;
         if (level != null) {
            BlockEntity var5 = level.getBlockEntity(at.pos());
            if (var5 instanceof WalkerCoreBlockEntity) {
               WalkerCoreBlockEntity core = (WalkerCoreBlockEntity)var5;
               if (id.equals(core.walkerId)) {
                  var10000 = core;
                  return var10000;
               }
            }
         }

         var10000 = null;
         return var10000;
      }
   }

   public List<LegRuntime> walking() {
      List<LegRuntime> out = new ArrayList<>(this.legs.size());

      for(LegRuntime leg : this.legs) {
         if (!leg.arm && !leg.damaged) {
            out.add(leg);
         }
      }

      return out;
   }

   public boolean isAssembled() {
      return !this.legs.isEmpty();
   }

   public void tick() {
      super.tick();
      Level var2 = this.level;
      if (var2 instanceof ServerLevel server) {
         if (!this.legs.isEmpty() && Sable.HELPER.getContaining(server, this.worldPosition) == null) {
            BuiltLegDriver.holdInWorld(this, server);
         }
      }

      if (this.lavaChanged && this.level != null && !this.level.isClientSide && this.level.getGameTime() % 10L == 0L) {
         this.lavaChanged = false;
         this.sendData();
      }

      if (this.level != null && !this.level.isClientSide && this.speed == 0.0F && !this.overStressed && this.level.getGameTime() % 20L == 0L) {
         Direction front = (Direction)this.getBlockState().getValue(WalkerCoreBlock.FACING);
         BlockEntity var3 = this.level.getBlockEntity(this.worldPosition.relative(front));
         if (var3 instanceof KineticBlockEntity) {
            KineticBlockEntity feed = (KineticBlockEntity)var3;
            if (feed.getSpeed() != 0.0F) {
               Logger var10000 = WalkerEngine.LOGGER;
               String var10001 = "Walker core at {} rejoins the turning shaft in front of it";
               BlockPos var10002 = this.worldPosition;
               this.attachKinetics();
            }
         }

      }

var c=this;if(c.getLevel()!=null&&!c.getLevel().isClientSide&&c.getLevel().getGameTime()%20==0&&(CorePorts.refresh(c)||lastEnergy!=ElectricDrive.stored(c))){lastEnergy=ElectricDrive.stored(c);c.sendData();}

      refreshStress();
   }

   public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
      if(isCalcifer()) return false;
      boolean stress = super.addToGoggleTooltip(tooltip, isPlayerSneaking);
      boolean result=this.containedFluidTooltip(tooltip, isPlayerSneaking, this.lavaTank) || stress;
var core=this;int water=aerowalker.legs.BallastTank.amount(core);if(water>0){tooltip.add(Component.literal("Water: "+water+" / 4000 mB").withStyle(net.minecraft.ChatFormatting.AQUA));result=true;}int energy=ElectricDrive.stored(core);boolean connected=false;for(var dir:net.minecraft.core.Direction.values())if(CorePorts.type(core,dir)==2){connected=true;break;}if(!connected&&energy==0&&ElectricDrive.mode(core)==0)return result;
  var fmt=java.text.NumberFormat.getIntegerInstance();tooltip.add(Component.translatable("aerowalker.goggles.energy").withStyle(net.minecraft.ChatFormatting.GRAY));
  tooltip.add(Component.literal("    ").append(Component.literal(fmt.format(energy)+" FE").withStyle(net.minecraft.ChatFormatting.AQUA)).append(Component.literal(" / "+fmt.format(ElectricDrive.CAPACITY)+" FE").withStyle(net.minecraft.ChatFormatting.DARK_GRAY)));result=true;
      return result;
   }

   public boolean isCalcifer(){return getBlockState().getBlock() instanceof CalciferCoreBlock;}
   public float walkerRpm(){return isCalcifer()?16f:getTheoreticalSpeed();}

   public boolean isPowered() {
      return isCalcifer() || this.getSpeed() != 0.0F;
   }

   public void setLegs(List<LegRuntime> legs) {
      this.legs.clear();
      this.legs.addAll(legs);
      invalidateGroundSupport();
      aerowalker.Propulsion.invalidate(this);
      LegRuntime.countLegs(this.legs);
      this.setChanged();
   }

   public void receiveInput(int keys, long time) {
      this.latchedInput = (keys & 524288) != 0 ? keys & 264079 : 0;
      this.input = (keys & 524288) != 0 ? this.latchedInput : keys;
      this.lastInputTime = time;
   }

   public void receiveLimb(int limb, int up, int fwd) {
      this.manualLimb = limb;
      this.manualUp = up;
      this.manualFwd = fwd;
   }

   public void receiveTurn(double radians) {
      this.mouseTurn = Math.max((double)-1.0F, Math.min((double)1.0F, this.mouseTurn + radians));
   }

   public void receiveLean(double roll, double pitch) {
      this.leanRollTarget = roll;
      this.leanPitchTarget = pitch;
   }

   public float calculateStressApplied() {
      float impact = (float)(BlockStressValues.getImpact(this.getStressConfigKey()) * this.load);
      this.lastStressApplied = impact;
      return impact;
   }

   public void setLoad(double load) {
      var command=aerowalker.ControlState.get(this);if(command!=null){double input=Math.max(Math.abs(command.strafe()),Math.max(Math.abs(command.throttle()),Math.abs(command.steer())));load*=.35+.65*input;}

      if (!(Math.abs(load - this.load) < 0.05)) {
         this.load = load;
         if (this.level != null && !this.level.isClientSide) {
            if (this.hasNetwork()) {
               this.getOrCreateNetwork().updateStressFor(this, this.calculateStressApplied());
            }

            this.sendData();
         }

      }
   }

   public void syncToClients() {
      if (this.level != null && !this.level.isClientSide) {
         this.setChanged();
         this.sendData();
      }

   }

   public void sable$tick(ServerSubLevel subLevel) {
      this.tickOnSubLevel(subLevel);

      refreshStress();
   }

   private void tickOnSubLevel(ServerSubLevel subLevel) {
      if (!this.worldHolds.isEmpty()) {
         BuiltLegDriver.releaseWorldHolds(this);
      }

      if (!subLevel.isRemoved() && BuiltLegDriver.valid(subLevel)) {
         if (WalkerTracker.coreOf(subLevel) == null) {
            Logger var10000 = WalkerEngine.LOGGER;
            String var10001 = "Walker core at {} ticking on sub-level {} (pose {})";
            Object[] var10002 = new Object[]{this.worldPosition, subLevel.getUniqueId(), subLevel.logicalPose().position()};
         }

         WalkerTracker.track(subLevel, this.worldPosition);
         if (this.level != null) {
            WalkerTracker.trackId(this.walkerId(), this.level, this.worldPosition);
         }

         Level var3 = this.level;
         if (var3 instanceof ServerLevel) {
            ServerLevel server = (ServerLevel)var3;
            aerowalker.engine.walker.WalkerStructure.rebindRoots(this,server,subLevel);
            if(!aerowalker.engine.walker.WalkerStructure.refresh(this,subLevel))return;
            BuiltLegAssembler.queueDamageCheck(this,server,subLevel);
            if (this.legs.isEmpty() && !this.remnantChecked) {
               this.remnantChecked = true;
               this.rebuildQueued = true;
               WalkerDeferred.later(() -> {
                  this.rebuildQueued = false;
                  if (!this.isRemoved() && !subLevel.isRemoved()) {
                     WalkerRemnants.adopt(this, server, subLevel);
                  }

               });
            } else if (!this.rebuildQueued) {
               if (!this.legs.isEmpty() || WalkerFold.splitIfFolded(this, server, subLevel)) {
                  if (this.seenEdits == -1) {
                     this.seenEdits = BuiltLegAssembler.edits();
                     this.structureSignature = BuiltLegDriver.signature(this, server, subLevel);
                  }

                  if (this.level.getGameTime() % 10L == 0L) {
                     long signature = BuiltLegDriver.signature(this, server, subLevel);
                     boolean waiting = BuiltLegDriver.missingBodies(this, server) > 0 && ++this.missingChecks < 8;
                     if (!waiting) {
                        this.missingChecks = 0;
                     }

                     if (!waiting && (signature != this.structureSignature || BuiltLegAssembler.edits() != this.seenEdits)) {
                        int edits = BuiltLegAssembler.edits();
                        this.rebuildQueued = true;
                        WalkerDeferred.later(() -> {
                           this.rebuildQueued = false;
                           if (!this.isRemoved() && !subLevel.isRemoved()) {
                              if (this.seenEdits==BuiltLegAssembler.edits()&&this.structureSignature==BuiltLegDriver.signature(this,server,subLevel))return;
                              if (BuiltLegAssembler.rescan(this, server, subLevel)) {
                                 this.seenEdits = edits;
                                 this.structureSignature = BuiltLegDriver.signature(this, server, subLevel);
                              }

                           }
                        });
                     }

                  }

                  if (!this.jointsReady || this.level.getGameTime() % 40L == 0L) {
                     this.jointsReady = BuiltLegDriver.ensureContactFilters(this, server);
                  }

                   
                  this.totalMass = BuiltLegDriver.totalMass(this, server, subLevel);
                  BuiltLegDriver.updateActualFeet(this, server);
                  aerowalker.legs.LimbRoleSwitch.update(this, subLevel);

                  for(LegRuntime leg : this.legs) {
                     if (!leg.built.footKindKnown) {
                        BlockPos foot = leg.built.footBlockPlot();
                        if (server.isLoaded(foot)) {
                           BuiltLeg var15 = leg.built;
                           Block var7 = server.getBlockState(foot).getBlock();
                           LegFootBlock.Kind var16;
                           if (var7 instanceof LegFootBlock) {
                              LegFootBlock f = (LegFootBlock)var7;
                              var16 = f.kind;
                           } else {
                              var16 = LegFootBlock.Kind.NORMAL;
                           }

                           var15.footKind = var16;
                           leg.built.footKindKnown = true;
                        }
                     }
                  }

                  Set<UUID> own = new HashSet<>();

                  for(LegRuntime leg : this.legs) {
                     own.addAll(leg.built.segments);
                  }

                  aerowalker.engine.walker.NativeArmDrive.prepare(this, subLevel);
                  WalkerCargo.update(this, subLevel);
                  WalkerCargo.updateGrips(this);
                  own.addAll(this.carried.keySet());
                  TerrainProbe.withIgnored(aerowalker.linkage.Convoys.terrainExclusions(this,(s) -> own.contains(s.getUniqueId())), () -> WalkerBrain.tick(this, subLevel));
                  aerowalker.engine.walker.LegAnchorLinks.prepare(this);
               }
            }
         }
      }
   }

   public Iterable<SubLevel> sable$getLoadingDependencies() {
      return aerowalker.linkage.ConvoyLoading.dependencies(this,BuiltLegDriver.segments(this));
   }

   public void sable$physicsTick(ServerSubLevel subLevel, RigidBodyHandle handle, double timeStep) {
      if (!subLevel.isRemoved() && handle.isValid()) {
         if(!Double.isFinite(timeStep)||timeStep<=0||timeStep>.1){
            for(var leg:legs){leg.built.prevDesired=null;leg.built.prevDesiredRot=null;aerowalker.legs.RigidPoseBlend.reset(leg.built);}
            return;
         }
         if(!aerowalker.engine.walker.WalkerStructure.refresh(this,subLevel))return;
         if(BuiltLegDriver.projectedMode(this))
            projectedPreStepY=toSurface.transform(handle.getLinearVelocity(new Vector3d())).y/WalkerFrame.scaleOf(subLevel.logicalPose());
         WalkerPhysics.substep(this, subLevel, handle, timeStep);
         if (!this.legs.isEmpty() && this.level != null) {
            long tick = this.level.getGameTime();
            if (gaitSampleTick != tick) {
               gaitSampleTick = tick;
               gaitSampleTime = tick;
            }
            gaitSampleDt = Double.isFinite(timeStep) && timeStep > 0 ? Math.min(timeStep, .05) : .05;
            gaitSampleTime = aerowalker.legs.StridePolicy.sampleTime(tick, gaitSampleTime, gaitSampleDt);
            BuiltLegDriver.solve(this, subLevel, tick);
            if(!BuiltLegDriver.projectedMode(this)) aerowalker.engine.walker.FootTerrainGuard.arrestFall(this,subLevel,handle,timeStep);
            WalkerCargo.substep(this, subLevel, BuiltLegDriver.substep(this, subLevel, timeStep), timeStep);
            if(BuiltLegDriver.projectedMode(this)) aerowalker.engine.walker.FootTerrainGuard.arrestProjectedPenetration(this,subLevel,handle,timeStep);
         }

      }
   }

   public void invalidate() {
      aerowalker.legs.SpatialArms.clear(this);

      super.invalidate();
      BuiltLegDriver.releaseAll(this);
      BuiltLegDriver.releaseWorldHolds(this);
      this.jointsReady = false;
      WalkerTracker.forget(this.worldPosition);
   }

   public void destroy() {
      super.destroy();
      if (!this.legs.isEmpty()) {
         Level var2 = this.level;
         if (var2 instanceof ServerLevel) {
            ServerLevel server = (ServerLevel)var2;
            SubLevel var3 = Sable.HELPER.getContaining(server, this.worldPosition);
            if (var3 instanceof ServerSubLevel) {
               ServerSubLevel hull = (ServerSubLevel)var3;
               WalkerRemnants.store(server, hull, this);
            }

            return;
         }
      }

   }

   protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
      super.write(tag, registries, clientPacket);
      tag.put("legs", this.saveLegs());
      tag.putBoolean("parked", this.parked);
      if (this.latchedInput != 0) {
         tag.putInt("latchedInput", this.latchedInput);
      }

      tag.putBoolean("flying", this.flying);
      tag.putBoolean("suctionOff", this.suctionOff);
      tag.put("lava", this.lavaTank.writeToNBT(registries, new CompoundTag()));
      tag.putDouble("hover", this.hoverHeight);
      tag.putDouble("jetHeat",this.jetHeat);
      tag.putBoolean("jetHeatLocked",this.jetHeatLocked);
      tag.putDouble("upX", this.surfaceUp.x);
      tag.putDouble("upY", this.surfaceUp.y);
      tag.putDouble("upZ", this.surfaceUp.z);
      if (this.walkerId != null) {
         tag.putUUID("walkerId", this.walkerId);
      }

      tag.putDouble("heightOffset", this.heightOffset);
      tag.putDouble("seekX", this.targetVelocity.x);
      tag.putDouble("seekZ", this.targetVelocity.z);
      tag.putDouble("hErr", this.heightError);
      tag.putDouble("lag", this.gaitLag);
      tag.putInt("gear", this.gear);
      tag.putInt("stance", this.stanceCount);
      tag.putDouble("load", this.load);
      if (!clientPacket) {
         WalkerCopy.schematicCore(tag, Type.SAVE);
      }

tag.putInt("AerowalkerForward27",aerowalker.legs.LegSettings.directionIndex(this));

var c=this;tag.putInt(ElectricDrive.STORED,ElectricDrive.stored(c));tag.putInt(CorePorts.KEY,CorePorts.mask(c));tag.putInt(aerowalker.legs.BallastTank.KEY,aerowalker.legs.BallastTank.amount(c));
   }

   protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
      super.read(tag, registries, clientPacket);
      if (!clientPacket) {
         WalkerCopy.schematicCore(tag, Type.PLACE);
      }

      this.loadLegs(tag.getList("legs", 10));
      this.parked = tag.getBoolean("parked");
      this.latchedInput = tag.getInt("latchedInput");
      this.flying = tag.getBoolean("flying");
      this.suctionOff = tag.getBoolean("suctionOff");
      this.lavaTank.readFromNBT(registries, tag.getCompound("lava"));
      if (tag.contains("hover")) {
         this.hoverHeight = tag.getDouble("hover");
         this.jetHeat = Math.max(0,Math.min(1,tag.getDouble("jetHeat")));
         this.jetHeatLocked = tag.getBoolean("jetHeatLocked");
      }

      if (tag.contains("upY")) {
         this.surfaceUp.set(tag.getDouble("upX"), tag.getDouble("upY"), tag.getDouble("upZ"));
         if (this.surfaceUp.lengthSquared() < 1.0E-6) {
            this.surfaceUp.set((double)0.0F, (double)1.0F, (double)0.0F);
         }

         this.surfaceUp.normalize();
         this.toSurface.set(WalkerFrame.toSurface(this.surfaceUp));
      }

      if (tag.hasUUID("walkerId")) {
         this.walkerId = tag.getUUID("walkerId");
      }

      this.heightOffset = tag.getDouble("heightOffset");
      if (clientPacket) {
         this.targetVelocity.set(tag.getDouble("seekX"), (double)0.0F, tag.getDouble("seekZ"));
         this.heightError = tag.getDouble("hErr");
         this.gaitLag = tag.getDouble("lag");
         this.gear = tag.getInt("gear");
         this.stanceCount = tag.getInt("stance");
         if (tag.contains("load")) {
            this.load = tag.getDouble("load");
         }
      }

if(tag.contains("AerowalkerForward27")){var c=this;var data=c.getPersistentData().getCompound(aerowalker.legs.LegSettings.KEY);data.putInt("forward",tag.getInt("AerowalkerForward27"));c.getPersistentData().put(aerowalker.legs.LegSettings.KEY,data);}

(this).getPersistentData().putInt(CorePorts.KEY,tag.getInt(CorePorts.KEY));if(tag.contains(aerowalker.legs.BallastTank.KEY))(this).getPersistentData().putInt(aerowalker.legs.BallastTank.KEY,tag.getInt(aerowalker.legs.BallastTank.KEY));if(tag.contains(ElectricDrive.STORED))(this).getPersistentData().putInt(ElectricDrive.STORED,tag.getInt(ElectricDrive.STORED));
   }

   public ListTag saveLegs() {
      ListTag list = new ListTag();

      for(LegRuntime leg : this.legs) {
         list.add(leg.save());
      }

      return list;
   }

   public void loadLegs(ListTag list) {
      this.legs.clear();

      for(Tag t : list) {
         LegRuntime leg = LegRuntime.load((CompoundTag)t);
         if (leg != null) {
            this.legs.add(leg);
         }
      }

      LegRuntime.countLegs(this.legs);
   }

 private int lastEnergy=-1;

 private long lastStressCheck=Long.MIN_VALUE;
 private void refreshStress(){
  var core=this;
  if(core.getLevel()==null||core.getLevel().isClientSide||core.isRemoved()||!core.hasNetwork())return;
  long now=core.getLevel().getGameTime();if(now==lastStressCheck||Math.floorMod(now+core.getBlockPos().asLong(),20)!=0)return;lastStressCheck=now;
  if(core.getLevel().getBlockEntity(core.getBlockPos())!=core)return;
  var network=core.getOrCreateNetwork();if(!network.members.containsKey(core))return;
  float value=core.calculateStressApplied();if(Float.isFinite(value)&&value>=0)network.members.put(core,value);
  network.updateStress();
 }
}
