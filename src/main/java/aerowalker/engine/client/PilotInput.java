package aerowalker.engine.client;

import aerowalker.client.PilotKeys;
import aerowalker.engine.WalkersClientConfig;
import aerowalker.engine.content.PilotControlsBlockEntity;
import aerowalker.engine.content.RemoteControllerItem;
import aerowalker.engine.network.PilotStatusPayload;
import aerowalker.engine.network.WalkerControlPayload;
import aerowalker.engine.walker.WalkerBrain;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Type;
import dev.ryanhcode.sable.Sable;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

public final class PilotInput {
   private static @Nullable BlockPos active;
   private static byte source;
   private static String module = "";
   private static PilotStatusPayload remoteStatus;
   private static int lastSent;
   private static int lastRoll;
   private static int lastPitch;
   private static int sinceSend;
   private static int messageTimer;
   private static int pilotTicks;
   private static int jumpTicks;
   private static int dashTicks;
   private static final int HINT_TICKS = 100;
   private static int gear;
   private static int heldKeys;
   private static int redstoneArmed;
   private static int limb;
   private static double limbUp;
   private static double limbFwd;
   private static int lastLimbSent;
   private static final double LIMB_PER_PIXEL = 0.4;
   private static double leanRoll;
   private static double leanPitch;
   private static double lastMouseX;
   private static double lastMouseY;
   private static final double LEAN_PER_PIXEL = 0.09;
   public static final KeyMapping RAISE;
   public static final KeyMapping LOWER;
   public static final KeyMapping LEAN;


   private static double turnPending;
   private static final double TURN_PER_PIXEL = 0.1;
   public static final KeyMapping FLIGHT;
   public static final KeyMapping DASH;
   public static final KeyMapping GRAB;
   public static final KeyMapping CRAB;
   private static boolean crab;
   private static int latchedKeys;
   private static byte latchedSource;

   private PilotInput() {
   }

   public static void start(BlockPos controls) {
      begin(controls.immutable(), (byte)0, "");
   }

   public static void startRemote(InteractionHand hand) {
      begin(BlockPos.ZERO, (byte)(hand == InteractionHand.MAIN_HAND ? 1 : 2), "");
   }


   public static void status(PilotStatusPayload status) {
      remoteStatus = status;
   }

   public static PilotStatusPayload status() {return remoteStatus==null?PilotStatusPayload.NONE:remoteStatus;}

   private static void begin(BlockPos controls, byte from, String name) {
      latchedKeys = 0;
      active = controls;
      source = from;
      module = name;
      remoteStatus = PilotStatusPayload.NONE;
      lastSent = -1;
      messageTimer = 0;
      pilotTicks = 0;
      jumpTicks = 0;
      leanPitch = (double)0.0F;
      leanRoll = (double)0.0F;
      lastMouseY = Double.NaN;
      lastMouseX = Double.NaN;
      redstoneArmed = 0;
      limb = 0;

      while(CRAB.consumeClick()) {
      }

      turnPending = (double)0.0F;

   }

   public static void stop() {
      if (active != null) {
         int walk = heldKeys & 15;
         int keys = walk != 0 && WalkersClientConfig.rememberWalkKeys() ? heldKeys & 264079 | 524288 : 0;
         latchedKeys = keys;
         latchedSource = source;
         PacketDistributor.sendToServer(new WalkerControlPayload(active, keys, (byte)0, (byte)0, 0, (byte)0, source, module), new CustomPacketPayload[0]);
      }

      active = null;
      heldKeys = 0;
   }

   public static boolean isActive() {
      return active != null;
   }

   public static float jumpCharge(float partialTick) {
      if (active != null && jumpTicks != 0) {
         PilotStatusPayload status = status();
         return status.found() && status.powered() ? Math.min(1.0F, ((float)(jumpTicks - 1) + partialTick) / 30.0F) : -1.0F;
      } else {
         return -1.0F;
      }
   }

   public static boolean jetJump() {
      return active != null && status().jetJump();
   }

   public static float dashCharge(float partialTick) {
      return active != null && dashTicks != 0 ? Math.min(1.0F, ((float)(dashTicks - 1) + partialTick) / 20.0F) : -1.0F;
   }

   public static int gear() {
      return gear;
   }

   public static int topGear() {
      PilotStatusPayload status = status();
      return active != null && status.found() ? (status.calcifer()?1:WalkerBrain.maxGear((float)status.rpm())) : WalkerBrain.GEAR_SPEED.length - 1;
   }

   public static int keysAt(BlockPos controls) {
      return source == 0 && controls.equals(active) ? heldKeys : -1;
   }

   public static int remoteKeys(HumanoidArm arm) {
      Minecraft mc = Minecraft.getInstance();
      if (active != null && mc.player != null && (source == 1 || source == 2)) {
         HumanoidArm main = mc.player.getMainArm();
         return (source == 1 ? main : main.getOpposite()) == arm ? heldKeys : -1;
      } else {
         return -1;
      }
   }

   public static int remoteLevers(HumanoidArm arm) {
      int keys = remoteKeys(arm);
      if (keys >= 0) {
         return keys;
      } else {
         Minecraft mc = Minecraft.getInstance();
         if (active == null && latchedKeys != 0 && mc.player != null) {
            HumanoidArm main = mc.player.getMainArm();
            return (latchedSource != 1 || main != arm) && (latchedSource != 2 || main == arm) ? 0 : latchedKeys;
         } else {
            return 0;
         }
      }
   }


   public static KeyMapping redstoneKey(int var0) {
      return PilotKeys.get(var0);
   }

   private static boolean physicallyDown(KeyMapping key) {


      InputConstants.Key bound = key.getKey();
      long window = Minecraft.getInstance().getWindow().getWindow();
      if (bound.equals(InputConstants.UNKNOWN)) {
         return false;
      } else if (bound.getType() == Type.MOUSE) {
         return GLFW.glfwGetMouseButton(window, bound.getValue()) == 1;
      } else {
         return InputConstants.isKeyDown(window, bound.getValue());
      }
   }

   public static void onClientTickPre(ClientTickEvent.Pre event) {
      if (active != null) {

         while(Minecraft.getInstance().options.keySwapOffhand.consumeClick()) {
         }

         for(int i = 0; i < 4; ++i) {
            KeyMapping key = Minecraft.getInstance().options.keyHotbarSlots[i];

            while(key.consumeClick()) {
            }
         }

         for(int i = 0; i < 4; ++i) {
            KeyMapping key = redstoneKey(i);

            while(key.consumeClick()) {
            }

            key.setDown(false);
         }

      }
   }

   public static void onClientTick(ClientTickEvent.Post event) {


      if (active != null) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.level != null) {
            boolean gone = source != 1 && source != 2 ? Sable.HELPER.distanceSquaredWithSubLevels(mc.level, mc.player.position(), Vec3.atCenterOf(active)) > (double)100.0F : !(mc.player.getItemInHand(source == 1 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND).getItem() instanceof RemoteControllerItem);
            if (mc.screen == null && !mc.options.keyShift.isDown() && !gone) {
               int keys = 0;
               if (mc.options.keyUp.isDown()) {
                  keys |= 1;
               }

               if (mc.options.keyDown.isDown()) {
                  keys |= 2;
               }

               if (mc.options.keyLeft.isDown()) {
                  keys |= 4;
               }

               if (mc.options.keyRight.isDown()) {
                  keys |= 8;
               }

               if (RAISE.isDown()) {
                  keys |= 16;
               }

               if (LOWER.isDown()) {
                  keys |= 32;
               }

               if (mc.options.keyJump.isDown()) {
                  keys |= 64;
               }

               jumpTicks = mc.options.keyJump.isDown() ? jumpTicks + 1 : 0;
               if (mc.options.keySprint.isDown()) {
                  keys |= 128;
               }

               if (FLIGHT.isDown()) {
                  keys |= 32768;
               }

               if (DASH.isDown()) {
                  keys |= 65536;
               }

               if (GRAB.isDown()) {
                  keys |= 131072;
               }

               while(CRAB.consumeClick()) {
                  crab = !crab;
                  mc.player.displayClientMessage(Component.translatable(crab ? "aerowalker.controls.crab_on" : "aerowalker.controls.crab_off"), true);
                  messageTimer = 60;
               }

               if (crab) {
                  keys |= 262144;
               }


               dashTicks = DASH.isDown() ? dashTicks + 1 : 0;

               for(int i = 0; i < PilotControlsBlockEntity.REDSTONE_KEYS.length; ++i) {
                  int bit = PilotControlsBlockEntity.REDSTONE_KEYS[i];
                  if (!physicallyDown(redstoneKey(i))) {
                     redstoneArmed |= bit;
                  } else if ((redstoneArmed & bit) != 0) {
                     keys |= bit;
                  }
               }

               gear = Math.min(gear, topGear());
               keys |= gear << 8;
               heldKeys = keys;
               int held = 0;

               for(int i = 0; i < 4; ++i) {
                  if (physicallyDown(mc.options.keyHotbarSlots[i])) {
                     held = i + 1;
                  }
               }

               if (held != limb) {
                  limb = held;
                  limbFwd = (double)0.0F;
                  limbUp = (double)0.0F;
                  if (held > 0) {
                     mc.player.displayClientMessage(Component.translatable("aerowalker.controls.limb", new Object[]{held}), true);
                     messageTimer = 60;
                  }
               }

               if (!LEAN.isDown()) {
                  leanRoll *= 0.8;
                  if (Math.abs(leanRoll) < (double)0.5F) {
                     leanRoll = (double)0.0F;
                  }
               }

               if (!LEAN.isDown()) {
                  leanPitch *= 0.8;
                  if (Math.abs(leanPitch) < (double)0.5F) {
                     leanPitch = (double)0.0F;
                  }
               }

               int roll = (int)Math.round(leanRoll);
               int pitch = (int)Math.round(leanPitch);
               int limbState = WalkerControlPayload.limbs(limb, (int)Math.round(limbUp), (int)Math.round(limbFwd));
               int turn = (int)Math.max((double)-127.0F, Math.min((double)127.0F, turnPending * (double)10.0F));
               if (keys != lastSent || roll != lastRoll || pitch != lastPitch || limbState != lastLimbSent || turn != 0 || ++sinceSend >= 5) {
                  PacketDistributor.sendToServer(new WalkerControlPayload(active, keys, (byte)roll, (byte)pitch, limbState, (byte)turn, source, module), new CustomPacketPayload[0]);
                  if (turn != 0) {
                     turnPending = (double)0.0F;
                  }

                  lastLimbSent = limbState;
                  lastSent = keys;
                  lastRoll = roll;
                  lastPitch = pitch;
                  sinceSend = 0;
               }

               ++pilotTicks;
               if (messageTimer-- <= 0) {
                  PilotStatusPayload status = status();
                  boolean noRotation = status.found() && !status.powered();
                  if (noRotation) {
                     mc.player.displayClientMessage(Component.translatable("aerowalker.controls.no_rotation"), true);

                  }

                  messageTimer = 40;
               }

            } else {
               stop();
            }
         } else {
            active = null;
         }
      }
   }

   public static void onPlayerTurn(CalculatePlayerTurnEvent event) {
      Minecraft mc = Minecraft.getInstance();
      double x = mc.mouseHandler.xpos();
      double y = mc.mouseHandler.ypos();
      double dx = Double.isNaN(lastMouseX) ? (double)0.0F : x - lastMouseX;
      double dy = Double.isNaN(lastMouseY) ? (double)0.0F : y - lastMouseY;
      lastMouseX = x;
      lastMouseY = y;
      if (active != null && mc.screen == null) {
         if (limb > 0) {
            double s = 0.6 * (Double)mc.options.sensitivity().get() + 0.2;
            double perPixel = 0.4 * s * s * s * (double)8.0F;
            limbUp = (limbUp - dy * perPixel) % (double)16384.0F;
            limbFwd = (limbFwd + dx * perPixel) % (double)16384.0F;
            event.setMouseSensitivity(-0.3333333333333333);
            event.setCinematicCameraEnabled(false);
         } else if (LEAN.isDown()) {
            leanRoll += dx * 0.09;
            leanPitch -= dy * 0.09;
            double max = Math.toDegrees(WalkerBrain.MAX_LEAN);
            double size = Math.hypot(leanRoll, leanPitch);
            if (size > max) {
               leanRoll *= max / size;
               leanPitch *= max / size;
            }

            event.setMouseSensitivity(-0.3333333333333333);
            event.setCinematicCameraEnabled(false);
         }
      }
   }

   public static void onScroll(InputEvent.MouseScrollingEvent event) {
      if(isActive()&&limb>0&&event.getScrollDeltaY()!=0){turnPending=Math.max(-12,Math.min(12,turnPending+Math.signum(event.getScrollDeltaY())));event.setCanceled(true);return;}

      if (active != null && event.getScrollDeltaY() != (double)0.0F) {
         event.setCanceled(true);
         int wanted = Math.max(0, Math.min(WalkerBrain.GEAR_SPEED.length - 1, gear + (event.getScrollDeltaY() > (double)0.0F ? 1 : -1)));
         int top = topGear();
         if (wanted > top) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
               mc.player.displayClientMessage(status().calcifer()?Component.translatable("aerowalker.gear.calcifer_limit"):Component.translatable("aerowalker.gear.needs_rpm", new Object[]{wanted + 1, WalkerBrain.GEAR_RPM[wanted]}), true);
               messageTimer = 60;
            }

         } else {
            gear = wanted;
         }
      }
   }

   public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
      if (active != null) {
         event.setSwingHand(false);
         event.setCanceled(true);
      }
   }

   public static void onMovementInput(MovementInputUpdateEvent event) {
      if (active != null) {
         Input in = event.getInput();
         in.forwardImpulse = 0.0F;
         in.leftImpulse = 0.0F;
         in.up = in.down = in.left = in.right = false;
         in.jumping = false;
      }
   }

   static {
      remoteStatus = PilotStatusPayload.NONE;
      lastSent = -1;
      gear = 1;
      lastMouseX = Double.NaN;
      lastMouseY = Double.NaN;
      RAISE = new KeyMapping("key.aerowalker.raise", 88, "key.categories.aerowalker");
      LOWER = new KeyMapping("key.aerowalker.lower", 90, "key.categories.aerowalker");
      LEAN = new KeyMapping("key.aerowalker.lean", 342, "key.categories.aerowalker");

      FLIGHT = new KeyMapping("key.aerowalker.flight", 71, "key.categories.aerowalker");
      DASH = new KeyMapping("key.aerowalker.dash", 70, "key.categories.aerowalker");
      GRAB = new KeyMapping("key.aerowalker.grab", 82, "key.categories.aerowalker");
      CRAB = new KeyMapping("key.aerowalker.crab", 86, "key.categories.aerowalker");
   }

 public static BlockPos activeCore(){return active;}
}
