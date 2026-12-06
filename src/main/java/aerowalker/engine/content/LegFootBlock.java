package aerowalker.engine.content;

import aerowalker.engine.ModContent;
import aerowalker.engine.client.JetSounds;
import aerowalker.paint.PaintState;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

public class LegFootBlock extends Block implements EntityBlock, IWrenchable {
   public final Kind kind;

   public LegFootBlock(BlockBehaviour.Properties properties) {
      this(properties, LegFootBlock.Kind.NORMAL);
   }

   public LegFootBlock(BlockBehaviour.Properties properties, Kind kind) {
      super(properties);
      this.kind = kind;
   }

   protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
      return BlockShapes.get("leg_foot", 0, 0);
   }

   protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
      return this.kind == Kind.NORMAL ? BlockShapes.get("leg_foot", 0, 0) : Shapes.block();
   }

   public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
      return new LegFootBlockEntity(pos, state);
   }

   public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
      if (level.isClientSide && this.kind != LegFootBlock.Kind.NORMAL) {
         return this.kind == LegFootBlock.Kind.CLIMB ? (lvl, pos, st, be) -> {
            if (be instanceof LegFootBlockEntity foot) {
               foot.spikeTimeOld = foot.spikeTime;
               boolean dig = (Boolean)st.getOptionalValue(SpikedFootBlock.ARMED).orElse(false);
               foot.spikeTime = Math.max(0.0F, Math.min(0.5F, foot.spikeTime + (dig ? 0.05F : -0.05F)));
            }
         } : (lvl, pos, st, be) -> {
            if (be instanceof LegFootBlockEntity foot) {
               foot.jetPowerOld = foot.jetPower;
               boolean lit = (Boolean)st.getOptionalValue(JetFootBlock.LIT).orElse(false);
               float var6 = 0.033333335F;
               foot.jetPower = Math.max(0.0F, Math.min(1.0F, foot.jetPower + (lit ? 0.033333335F : -0.033333335F)));
               JetSounds.tick(foot);
            }
         };
      } else {
         return null;
      }
   }

   protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> var1) {
      super.createBlockStateDefinition(var1);
      PaintState.add(var1);
   }

   public static enum Kind {
      NORMAL,
      JET,
      CLIMB;
   }

   public static class LegFootBlockEntity extends BlockEntity implements JetSource {
      public final Quaternionf sole = new Quaternionf();
      public @Nullable Vec3 groundNormal;
      public double groundDistance = Double.MAX_VALUE;
      public long probedAt = Long.MIN_VALUE;
      public long lastFrameNanos;
      public double flameLength = (double)12.0F;
      public boolean flameHitsGround;
      public long flameProbedAt = Long.MIN_VALUE;
      public float jetPower;
      public float jetPowerOld;
      public float spikeTime;
      public float spikeTimeOld;

      public Vec3 nozzlePlot() {
         return Vec3.atLowerCornerOf(this.getBlockPos()).add((double)0.5F, (double)0.0F, (double)0.5F);
      }

      public float jetPower(float partialTick) {
         return this.jetPowerOld + (this.jetPower - this.jetPowerOld) * partialTick;
      }

      public float spikeTime(float partialTick) {
         return this.spikeTimeOld + (this.spikeTime - this.spikeTimeOld) * partialTick;
      }

      public LegFootBlockEntity(BlockPos pos, BlockState state) {
         super((BlockEntityType)ModContent.LEG_FOOT_BE.get(), pos, state);
      }
   }
}
