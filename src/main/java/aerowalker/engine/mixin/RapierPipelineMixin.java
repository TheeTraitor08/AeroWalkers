package aerowalker.engine.mixin;

import aerowalker.engine.walker.ConstraintGuard;
import aerowalker.engine.walker.WalkerCargo;
import aerowalker.engine.walker.WalkerSnap;
import dev.ryanhcode.sable.api.physics.PhysicsPipelineBody;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.physics.constraint.RotaryConstraintConfiguration;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   targets = {"dev.ryanhcode.sable.physics.impl.rapier.RapierPhysicsPipeline"},
   remap = false
)
public abstract class RapierPipelineMixin {
   @Inject(
      method = {"addConstraint"},
      at = {@At("RETURN")},
      require = 0
   )
   private void walkers$noteFixed(PhysicsPipelineBody bodyA, PhysicsPipelineBody bodyB, PhysicsConstraintConfiguration<?> configuration, CallbackInfoReturnable<PhysicsConstraintHandle> cir) {
      if (cir.getReturnValue() != null) {
         PhysicsConstraintHandle var10001 = (PhysicsConstraintHandle)cir.getReturnValue();
         ServerSubLevel var10002;
         if (bodyA instanceof ServerSubLevel) {
            ServerSubLevel a = (ServerSubLevel)bodyA;
            var10002 = a;
         } else {
            var10002 = null;
         }

         ServerSubLevel var10003;
         if (bodyB instanceof ServerSubLevel) {
            ServerSubLevel b = (ServerSubLevel)bodyB;
            var10003 = b;
         } else {
            var10003 = null;
         }

         ConstraintGuard.noted(this, var10001, var10002, var10003);
         if (configuration instanceof FixedConstraintConfiguration) {
            FixedConstraintConfiguration fixed = (FixedConstraintConfiguration)configuration;
            if (bodyA instanceof SubLevel) {
               SubLevel a = (SubLevel)bodyA;
               if (bodyB instanceof SubLevel) {
                  SubLevel b = (SubLevel)bodyB;
                  WalkerCargo.fixed(this, (PhysicsConstraintHandle)cir.getReturnValue(), a, b, fixed);
                  return;
               }
            }

            if (bodyA instanceof SubLevel) {
               SubLevel a = (SubLevel)bodyA;
               if (bodyB == null) {
                  WalkerCargo.fixedToWorld(this, (PhysicsConstraintHandle)cir.getReturnValue(), a, fixed.pos1(), fixed.pos2());
                  return;
               }
            }

            if (bodyB instanceof SubLevel) {
               SubLevel b = (SubLevel)bodyB;
               if (bodyA == null) {
                  WalkerCargo.fixedToWorld(this, (PhysicsConstraintHandle)cir.getReturnValue(), b, fixed.pos2(), fixed.pos1());
               }
            }

         } else {
            if ((configuration instanceof RotaryConstraintConfiguration || configuration instanceof GenericConstraintConfiguration) && bodyA instanceof SubLevel) {
               SubLevel a = (SubLevel)bodyA;
               if (bodyB instanceof SubLevel) {
                  SubLevel b = (SubLevel)bodyB;
                  WalkerCargo.jointed(this, (PhysicsConstraintHandle)cir.getReturnValue(), a, b);
               }
            }

         }
      }
   }

   @Inject(
      method = {"dispose"},
      at = {@At("HEAD")},
      require = 0
   )
   private void walkers$forget(CallbackInfo ci) {
      WalkerCargo.forget(this);
      ConstraintGuard.forget(this);
   }

   @Inject(
      method = {"prePhysicsTicks"},
      at = {@At("HEAD")},
      require = 0
   )
   private void walkers$sweepBeforeTick(CallbackInfo ci) {
      ConstraintGuard.sweep(this);
   }

   @Inject(
      method = {"physicsTick"},
      at = {@At("HEAD")},
      require = 0
   )
   private void walkers$sweepBeforeStep(double timeStep, CallbackInfo ci) {
      ConstraintGuard.sweep(this);
   }

   @Inject(
      method = {"postPhysicsTicks"},
      at = {@At("HEAD")},
      require = 0
   )
   private void walkers$snapLegs(CallbackInfo ci) {
      WalkerSnap.afterPhysics();
   }
}
