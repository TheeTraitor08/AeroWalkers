package aerowalker.engine.walker;

import aerowalker.engine.WalkerEngine;
import aerowalker.engine.content.LegJointBlock;
import aerowalker.engine.content.LegJointBlockEntity;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

public final class WalkerFold {
   private WalkerFold() {
   }

   public static void beforeDisassembly(ServerSubLevel sub) {
      BlockPos core = WalkerTracker.coreOf(sub);
      if (core != null) {
         BlockEntity var3 = sub.getLevel().getBlockEntity(core);
         if (var3 instanceof WalkerCoreBlockEntity) {
            WalkerCoreBlockEntity be = (WalkerCoreBlockEntity)var3;
            fold(be, sub.getLevel(), sub);
         }
      }

   }

   public static void fold(WalkerCoreBlockEntity be, ServerLevel level, ServerSubLevel hull) {
      ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
      if (container != null && !be.legs.isEmpty()) {
         BuiltLegDriver.releaseAll(be);
         BuiltLegDriver.releaseWorldHolds(be);
         Vec3 coreCorner = Vec3.atLowerCornerOf(be.getBlockPos());
         int moved = 0;

         for(LegRuntime leg : be.legs) {
            for(int k = 0; k < leg.built.segments.size() && k < leg.built.segmentOffsets.length; ++k) {
               SubLevel s = container.getSubLevel((UUID)leg.built.segments.get(k));
               if (s instanceof ServerSubLevel) {
                  ServerSubLevel seg = (ServerSubLevel)s;
                  if (!seg.isRemoved() && seg != hull) {
                     Vec3 o = leg.built.segmentOffsets[k].add(coreCorner);
                     BlockPos off = BlockPos.containing((double)Math.round(o.x), (double)Math.round(o.y), (double)Math.round(o.z));
                     Set<BlockPos> blocks = new HashSet<>();
                     BoundingBox3ic box = seg.getPlot().getBoundingBox();

                     for(int x = box.minX(); x <= box.maxX(); ++x) {
                        for(int y = box.minY(); y <= box.maxY(); ++y) {
                           for(int z = box.minZ(); z <= box.maxZ(); ++z) {
                              BlockPos p = new BlockPos(x, y, z);
                              if (!level.getBlockState(p).isAir() && level.getBlockState(p.offset(off)).isAir()) {
                                 blocks.add(p);
                              }
                           }
                        }
                     }

                     if (!blocks.isEmpty()) {
                        BlockPos anchor = (BlockPos)blocks.iterator().next();
                        var glue = aerowalker.legs.NativeHoneyGlue.captureMoves(level, blocks);
                        SubLevelAssemblyHelper.moveBlocks(level, new SubLevelAssemblyHelper.AssemblyTransform(anchor, anchor.offset(off), 0, Rotation.NONE, level), blocks);
                        aerowalker.legs.NativeHoneyGlue.transferMoves(level, glue, off);
                        moved += blocks.size();
                     }
                  }
               }
            }
         }

         BoundingBox3ic box = hull.getPlot().getBoundingBox();

         for(int x = box.minX(); x <= box.maxX(); ++x) {
            for(int y = box.minY(); y <= box.maxY(); ++y) {
               for(int z = box.minZ(); z <= box.maxZ(); ++z) {
                  BlockEntity var24 = level.getBlockEntity(new BlockPos(x, y, z));
                  if (var24 instanceof LegJointBlockEntity) {
                     LegJointBlockEntity j = (LegJointBlockEntity)var24;
                     if (j.child() != null) {
                        j.setChild((UUID)null, (Vec3)null, j.mount());
                     }
                  }
               }
            }
         }

         Logger var10000 = WalkerEngine.LOGGER;
         String var10001 = "Walker core at {}: {} legs folded into the hull as built ({} blocks)";
         Object[] var10002 = new Object[]{be.getBlockPos(), be.legs.size(), moved};
         be.setLegs(List.of());
         be.folded = true;
         be.syncToClients();
      }
   }

   public static boolean splitIfFolded(WalkerCoreBlockEntity be, ServerLevel level, ServerSubLevel hull) {
      if (!be.folded && be.legs.isEmpty() && level.getGameTime() % 20L == 0L) {
         long signature = BuiltLegDriver.signature(be, level, hull);
         if (signature == be.splitSignature) {
            return false;
         } else if (!hasLimb(level, hull)) {
            be.splitSignature = signature;
            return false;
         } else {
            be.rebuildQueued = true;
            WalkerDeferred.later(() -> {
               be.rebuildQueued = false;
               if (!be.isRemoved() && !hull.isRemoved() && be.legs.isEmpty()) {
                  if (BuiltLegAssembler.rescan(be, level, hull)) {
                     be.splitSignature = signature;
                     be.structureSignature = BuiltLegDriver.signature(be, level, hull);
                     be.seenEdits = BuiltLegAssembler.edits();
                     if (!be.legs.isEmpty()) {
                        Logger var10000 = WalkerEngine.LOGGER;
                        String var10001 = "Walker core at {}: one body split into {} limbs";
                        be.getBlockPos();
                        Integer var10003 = be.legs.size();
                     }

                  }
               }
            });
            return false;
         }
      } else {
         return !be.legs.isEmpty();
      }
   }

   private static boolean hasLimb(ServerLevel level, ServerSubLevel hull) {
      BoundingBox3ic box = hull.getPlot().getBoundingBox();

      for(int x = box.minX(); x <= box.maxX(); ++x) {
         for(int y = box.minY(); y <= box.maxY(); ++y) {
            for(int z = box.minZ(); z <= box.maxZ(); ++z) {
               BlockPos p = new BlockPos(x, y, z);
               BlockState state = level.getBlockState(p);
               if (state.getBlock() instanceof LegJointBlock && WalkerAssembler.canCarry(level.getBlockState(p.relative((Direction)state.getValue(LegJointBlock.FACING))))) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   public static boolean splitNow(WalkerCoreBlockEntity be, ServerLevel level, ServerSubLevel hull) {
      be.folded = false;
      if (hasLimb(level, hull) && BuiltLegAssembler.rescan(be, level, hull)) {
         be.splitSignature = BuiltLegDriver.signature(be, level, hull);
         be.structureSignature = be.splitSignature;
         be.seenEdits = BuiltLegAssembler.edits();
         return !be.legs.isEmpty();
      } else {
         return false;
      }
   }
}
