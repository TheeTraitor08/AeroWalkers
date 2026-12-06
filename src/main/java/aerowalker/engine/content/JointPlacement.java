package aerowalker.engine.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

@EventBusSubscriber(
   modid = "aerowalker"
)
public final class JointPlacement {
   private JointPlacement() {
   }

   @SubscribeEvent
   public static void onPlace(BlockEvent.EntityPlaceEvent event) {
      LevelAccessor var2 = event.getLevel();
      if (var2 instanceof Level level) {
         if (!level.isClientSide()) {
            turnJointsTowards(level, event.getPos());
            if (dev.ryanhcode.sable.Sable.HELPER.getContaining(level,event.getPos()) != null) aerowalker.engine.walker.BuiltLegAssembler.markEdited();
         }
      }

   }

   @SubscribeEvent
   public static void onBreak(BlockEvent.BreakEvent event) {
      if(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level
          && dev.ryanhcode.sable.Sable.HELPER.getContaining(level,event.getPos()) instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel body){
         aerowalker.engine.walker.BuiltLegAssembler.markEdited();
         var c=aerowalker.engine.walker.WalkerTracker.owner(level,body.getUniqueId());
         var pos=event.getPos().immutable();
         if(c!=null)aerowalker.engine.walker.WalkerDeferred.later(()->{
            if(!c.isRemoved()&&level.isLoaded(pos)&&level.getBlockState(pos).isAir())
               aerowalker.engine.walker.BuiltLegAssembler.confirmedBreak(c,level,body,pos);
         });
      }
   }

   public static int turnJointsTowards(Level level, BlockPos placed) {
      if (level.getBlockState(placed).isAir()) {
         return 0;
      } else {
         int turned = 0;

         for(Direction d : Direction.values()) {
            BlockPos jointPos = placed.relative(d);
            BlockState joint = level.getBlockState(jointPos);
            if (joint.getBlock() instanceof LegJointBlock) {
               Direction towardsPlaced = d.getOpposite();
               Direction facing = (Direction)joint.getValue(LegJointBlock.FACING);
               if (towardsPlaced != facing && towardsPlaced != facing.getOpposite() && level.getBlockState(jointPos.relative(facing)).isAir()) {
                  BlockEntity var12 = level.getBlockEntity(jointPos);
                  if (var12 instanceof LegJointBlockEntity) {
                     LegJointBlockEntity be = (LegJointBlockEntity)var12;
                     if (be.child() != null) {
                        continue;
                     }
                  }

                  level.setBlock(jointPos, (BlockState)joint.setValue(LegJointBlock.FACING, towardsPlaced), 3);
                  ++turned;
               }
            }
         }

         return turned;
      }
   }
}
