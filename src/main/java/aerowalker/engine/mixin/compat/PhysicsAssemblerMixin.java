package aerowalker.engine.mixin.compat;

import aerowalker.engine.walker.WalkerFold;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   targets = {"dev.simulated_team.simulated.content.blocks.physics_assembler.PhysicsAssemblerBlockEntity"},
   remap = false
)
public abstract class PhysicsAssemblerMixin {
   @Inject(
      method = {"startDisassembling"},
      at = {@At("HEAD")},
      require = 0
   )
   private void walkers$foldWalker(ServerSubLevel subLevel, ServerLevel level, SubLevel containing, CallbackInfo ci) {
      WalkerFold.beforeDisassembly(subLevel);
   }
}
