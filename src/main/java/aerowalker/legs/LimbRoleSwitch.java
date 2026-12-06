package aerowalker.legs;

import aerowalker.engine.content.*;
import aerowalker.engine.walker.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import java.util.Comparator;

public final class LimbRoleSwitch {
 private LimbRoleSwitch() {}
 private static boolean powered(ServerLevel level, BlockPos joint) {
  for (BlockPos mount : new BlockPos[]{joint.above(), joint.below()}) {
   if (!level.isLoaded(mount) || level.getBlockState(mount).isAir()) continue;
   for (Direction side : Direction.Plane.HORIZONTAL) {
    if (level.isLoaded(mount.relative(side)) && level.getSignal(mount.relative(side), side) > 0) return true;
   }
  }
  return false;
 }
 public static void update(WalkerCoreBlockEntity core, ServerSubLevel hull) {
  if (!(core.getLevel() instanceof ServerLevel level)) return;
  boolean changed = false;
  for (LegRuntime limb : core.legs) {
   if (!limb.configuredArm) continue;
   boolean signal = false, loaded = true;
   for (var part : limb.built.joints) {
    BlockPos pos = BlockPos.containing(part.parentPlot);
    if (!level.isLoaded(pos)) { loaded = false; continue; }
    if (level.getBlockEntity(pos) instanceof LegJointBlockEntity j && j.limbMode() == LimbMode.ARM
        && !OffsetterSettings.isOffsetter(j) && !(j.getBlockState().getBlock() instanceof DynamicFootBlock)) {
     signal |= powered(level, pos);
     if (level.isLoaded(BlockPos.containing(part.childPlot))) signal |= powered(level, BlockPos.containing(part.childPlot));
    }
   }
   if (!loaded) continue;
   boolean nextArm = !signal;
   limb.roleSignalTicks = LimbRolePolicy.stableTicks(limb.arm, nextArm, limb.roleSignalTicks);
   if (!LimbRolePolicy.maySwitch(nextArm, limb.roleSignalTicks, limb.grip != null)) continue;
   limb.arm = nextArm; limb.roleSignalTicks = 0;
   limb.manualAim = limb.manualHand = null; limb.manualFoot = null;
   limb.armBase = null; limb.armChain = null;
   limb.armSwing = limb.armSwingVel = limb.elbowBend = limb.elbowBendVel = limb.armSwingCentre = 0;
   limb.state = LegRuntime.State.STANCE; limb.grounded = false; limb.settled = false;
   limb.anchor = limb.actualFoot != null ? limb.actualFoot : WalkerFrame.intoFrame(core.toSurface, WalkerFrame.scaleOf(hull.logicalPose()), hull.logicalPose().transformPosition(limb.restFootLocal(core.getBlockPos())));
   limb.swingFrom = limb.swingTo = limb.anchor; limb.swingTicks = 1; limb.swingHeight = 0;
   limb.groundSeek = !nextArm; limb.reachForGround = !nextArm;
   limb.flightFoot = limb.takeoff = limb.lastFoothold = limb.failedFoothold = null;
   limb.blockedTicks = limb.outOfReachTicks = limb.hangTicks = limb.missedGround = limb.footingCooldown = 0;
   ((LiveOffsetLeg)(Object)limb).aw$refreshGeometry();
   changed = true;
  }
  if (!changed) return;

  Vec3 fwd = Vec3.atLowerCornerOf(LegSettings.forward(core).getNormal());
  for (int side : new int[]{-1, 1}) {
   var ordered = core.legs.stream().filter(l -> l.side == side)
       .sorted(Comparator.comparingDouble((LegRuntime l) -> -l.hipLocal(core.getBlockPos()).dot(fwd))).toList();
   for (int i=0;i<ordered.size();i++) ordered.get(i).order = i;
  }
  LegRuntime.countLegs(core.legs);
  core.manualLimb = 0;
  core.syncToClients();
 }
}
