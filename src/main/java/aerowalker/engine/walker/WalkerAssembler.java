package aerowalker.engine.walker;

import dev.ryanhcode.sable.Sable;
import aerowalker.legs.AssemblyAttachmentPolicy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class WalkerAssembler {
   public static final TagKey<Block> NEVER_ASSEMBLE;
   public static final TagKey<Block> GLUED_TERRAIN = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("aerowalker", "glued_terrain"));

   private WalkerAssembler() {
   }

   public static Component assemble(ServerLevel level, BlockPos corePos) {
      return (Component)(Sable.HELPER.getContaining(level, corePos) != null ? Component.translatable("aerowalker.assembly.already") : BuiltLegAssembler.assemble(level, corePos));
   }

   public static boolean canAssembleState(BlockState state) {
      return canAssembleState(state, false);
   }

   public static boolean canAssembleState(BlockState state, boolean explicitlyGlued) {
      return AssemblyAttachmentPolicy.canSelect(!state.isAir() && state.getFluidState().isEmpty() && !state.is(Blocks.BEDROCK),
            state.is(NEVER_ASSEMBLE), explicitlyGlued, state.is(GLUED_TERRAIN));
   }

   public static boolean canCarry(BlockState state) {
      return !state.isAir() && !(state.getBlock() instanceof LiquidBlock);
   }

   static {
      NEVER_ASSEMBLE = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("aerowalker", "never_assemble"));
   }
}
