package aerowalker.engine.client;

import aerowalker.ControlsMod;
import aerowalker.ElectricDrive;
import aerowalker.engine.content.JetSource;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

public final class JetSounds {
   private static final double RANGE = (double)32.0F;
   private static final Map<BlockEntity, Loop[]> LOOPS = new WeakHashMap<>();

   private JetSounds() {
   }

   public static <T extends BlockEntity & JetSource> void tick(T be) {
      if (!(((JetSource)be).jetPower(1.0F) <= 0.0F)) {
         Loop[] loops = (Loop[])LOOPS.get(be);
         if (loops == null || loops[0].isStopped()) {
            Loop far = new Loop(be, (ElectricDrive.ion(be) ? ControlsMod.ION_SOUND.get() : ControlsMod.HOVER_SOUND.get()), false);
            Loop close = new Loop(be, (ElectricDrive.ion(be) ? ControlsMod.ION_CLOSE.get() : ControlsMod.HOVER_CLOSE.get()), true);
            LOOPS.put(be, new Loop[]{far, close});
            Minecraft.getInstance().getSoundManager().play(far);
            Minecraft.getInstance().getSoundManager().play(close);
         }
      }
   }

   static Vec3 nozzle(BlockEntity be) {
      if (be.getLevel() != null && !be.isRemoved() && be instanceof JetSource jet) {
         Vec3 local = jet.nozzlePlot();
         SubLevel sub = Sable.HELPER.getContaining(be.getLevel(), be.getBlockPos());
         if (sub instanceof ClientSubLevel client) {
            return client.isRemoved() ? null : client.logicalPose().transformPosition(local);
         } else {
            return local;
         }
      } else {
         return null;
      }
   }

   private static double clamp(double v, double lo, double hi) {
      return Math.max(lo, Math.min(hi, v));
   }

   private static final class Loop extends AbstractTickableSoundInstance {
      private final BlockEntity be;
      private final JetSource jet;
      private final boolean bass;

      Loop(BlockEntity be, SoundEvent sound, boolean bass) {
         super(sound, SoundSource.BLOCKS, RandomSource.create());
         this.be = be;
         this.jet = (JetSource)be;
         this.bass = bass;
         this.looping = true;
         this.delay = 0;
         this.attenuation = Attenuation.NONE;
         this.relative = false;
         this.volume = 0.001F;
         this.update();
      }

      public void tick() {
         if (!(this.jet.jetPower(1.0F) <= 0.0F) && !this.be.isRemoved()) {
            this.update();
         } else {
            this.stop();
         }
      }

      private void update() {
         Vec3 at = JetSounds.nozzle(this.be);
         if (at == null) {
            this.stop();
         } else {
            this.x = at.x;
            this.y = at.y;
            this.z = at.z;
            Vec3 ear = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            double d = ear.distanceTo(at);
            boolean under = Math.hypot(ear.x - at.x, ear.z - at.z) < 1.3 && ear.y < at.y && ear.y > at.y - (double)6.0F;
            double near = Math.max(under ? (double)1.0F : (double)0.0F, JetSounds.clamp((double)1.0F - (d - (double)1.0F) / (double)4.0F, (double)0.0F, (double)1.0F));
            double far = Math.pow(JetSounds.clamp((double)1.0F - d / (double)32.0F, (double)0.0F, (double)1.0F), (double)2.0F);
            float power = this.jet.jetPower(1.0F);
            float swell = power * power * (3.0F - 2.0F * power);
            if (this.bass) {
               this.volume = (float)((double)swell * near);
               this.pitch = 0.75F + 0.1F * swell;
            } else {
               this.volume = (float)((double)swell * (0.55 * far + 0.45 * near));
               this.pitch = (float)(0.85 + 0.15 * (double)swell - 0.12 * near);
            }

            this.volume = Math.max(0.001F, this.volume);
         }
      }

      public boolean canStartSilent() {
         return true;
      }
   }
}
