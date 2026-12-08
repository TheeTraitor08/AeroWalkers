package aerowalker.engine.mixin.compat;

import aerowalker.engine.walker.WalkerTracker;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   targets = {"dev.simulated_team.simulated.content.blocks.merging_glue.MergingGlueBlockEntity"},
   remap = false
)
public abstract class MergingGlueMixin {
   @Shadow
   private BlockPos partnerPosition;

   @Shadow
   public abstract boolean isController();

   @Inject(
      method = {"tick"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void walkers$notBetweenWalkerParts(CallbackInfo ci) {
      BlockEntity self = (BlockEntity)(Object)this;
      Level var4 = self.getLevel();
      if (var4 instanceof ServerLevel level) {
         if (this.isController() && this.partnerPosition != null) {
            if (walkerBody(level, self.getBlockPos()) && walkerBody(level, this.partnerPosition)) {
               ci.cancel();
               this.walkers$letGo(level, self.getBlockPos());
            }

            return;
         }
      }

   }

   @Redirect(
      method = {"tick"},
      at = @At(
   value = "INVOKE",
   target = "Ldev/ryanhcode/sable/api/physics/mass/MassData;getMass()D"
),
      require = 0
   )
   private double walkers$walkersAreHeaviest(MassData data) {
      double mass = data.getMass();
      BlockEntity self = (BlockEntity)(Object)this;
      Level var6 = self.getLevel();
      if (var6 instanceof ServerLevel level) {
         for(BlockPos at : new BlockPos[]{self.getBlockPos(), this.partnerPosition}) {
            if (at != null) {
               SubLevel var11 = Sable.HELPER.getContaining(level, at);
               if (var11 instanceof ServerSubLevel) {
                  ServerSubLevel body = (ServerSubLevel)var11;
                  if (body.getMassTracker() == data && WalkerTracker.isWalkerBody(level, body.getUniqueId())) {
                     return 4.4942328371557893E307;
                  }
               }
            }
         }

         return mass;
      } else {
         return mass;
      }
   }

   @Inject(
      method = {"disassembleToPartner"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void walkers$neverMergeAWalker(Rotation rotation, CallbackInfo ci) {
      BlockEntity self = (BlockEntity)(Object)this;
      Level var5 = self.getLevel();
      if (var5 instanceof ServerLevel level) {
         if (walkerBody(level, self.getBlockPos())) {
            ci.cancel();
            this.walkers$letGo(level, self.getBlockPos());
            return;
         }
         if (walkerBody(level, this.partnerPosition)
             && Sable.HELPER.getContaining(level,self.getBlockPos()) instanceof ServerSubLevel detached) {
            if(!aerowalker.engine.walker.WalkerRemnants.prepareDetachedMerge(level,detached)) {
                
               ci.cancel();
               return;
            }
            aerowalker.engine.walker.BuiltLegAssembler.markEdited();
         }
      }

   }

   private static boolean walkerBody(ServerLevel level, @Nullable BlockPos at) {
      if (at == null) {
         return false;
      } else {
         SubLevel body = Sable.HELPER.getContaining(level, at);
         return body != null && WalkerTracker.isWalkerBody(level, body.getUniqueId());
      }
   }

   private void walkers$letGo(ServerLevel level, BlockPos at) {
      BlockPos partner = this.partnerPosition;
      Vec3 where = Sable.HELPER.projectOutOfSubLevel(level, Vec3.atCenterOf(at));
      if (partner != null) {
         level.destroyBlock(partner, true);
      }

      level.destroyBlock(at, true);

      for(ServerPlayer player : level.players()) {
         if (player.position().distanceToSqr(where) < (double)576.0F) {
            player.displayClientMessage(Component.translatable("aerowalker.merging_glue.walker"), true);
         }
      }

   }
}
