package aerowalker.engine.client;

import aerowalker.engine.WalkerEngine;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.dynamicbuffer.DynamicBufferType;
import foundry.veil.api.client.render.light.data.PointLightData;
import foundry.veil.api.client.render.light.renderer.LightRenderHandle;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL15C;
import org.slf4j.Logger;

public final class JetGlow {
   private static final ResourceLocation BUFFERS = ResourceLocation.fromNamespaceAndPath("aerowalker", "jet_glow");
   private static final float RADIUS = 12.0F;
   private static final Map<BlockPos, Glow> GLOWS = new HashMap<>();
   private static boolean buffersOn;
   private static boolean broken;
   private static Method ensureTexture;
   private static boolean noGrid;

   private JetGlow() {
   }

   static void keep(BlockPos key, Vec3 at, long gameTime, float time, float power) {
      if (!broken) {
         try {
            Glow glow = (Glow)GLOWS.get(key);
            if (glow == null || !glow.handle.isValid()) {
               if (!prepareShadowGrid()) {
                  broken = true;
                  Logger var10 = WalkerEngine.LOGGER;
                  String var11 = "Jet Foot glow off: Veil's light shadow texture could not be made safely; the flames will still glow";
                  return;
               }

               PointLightData data = new PointLightData();
               data.setRadius(12.0F);
               data.setColor(1.0F, 0.42F, 0.08F);
               glow = new Glow(VeilRenderSystem.renderer().getLightRenderer().addLight(data));
               GLOWS.put(key.immutable(), glow);
               if (!buffersOn) {
                  VeilRenderSystem.renderer().enableBuffers(BUFFERS, new DynamicBufferType[]{DynamicBufferType.ALBEDO, DynamicBufferType.NORMAL});
                  buffersOn = true;
               }
            }

            PointLightData data = (PointLightData)glow.handle.getLightData();
            var level=Minecraft.getInstance().level;
            if(level!=null && level.getBlockEntity(key)!=null){var be=level.getBlockEntity(key);var state=level.getBlockState(key);int color=aerowalker.ElectricDrive.ion(be)?0x87cfff:aerowalker.FuelColors.exhaust(state.hasProperty(aerowalker.FuelColors.FLAME)?state.getValue(aerowalker.FuelColors.FLAME):0,aerowalker.jet.AmphibiousSupport.isWaterproof(be));data.setColor(((color>>16)&255)/255f,((color>>8)&255)/255f,(color&255)/255f);}
            data.setPosition(at.x, at.y, at.z);
            data.setBrightness(power * (1.5F + 0.25F * (float)Math.sin((double)(time * 1.7F + (float)key.hashCode())) + 0.1F * (float)Math.sin((double)(time * 4.3F))));
            data.setRadius(12.0F * (0.4F + 0.6F * power));
            glow.handle.markDirty();
            glow.seen = gameTime;
         } catch (Throwable var8) {
            broken = true;
            Logger var10000 = WalkerEngine.LOGGER;
            String var10001 = "Jet Foot glow (Veil lights) unavailable; the flames will still glow";
         }

      }
   }

   private static boolean prepareShadowGrid() {
      if (noGrid) {
         return true;
      } else {
         try {
            Class<?> grid = Class.forName("foundry.veil.impl.client.render.light.VoxelShadowGrid");
            if ((Integer)grid.getMethod("getTextureId").invoke((Object)null) != 0) {
               return true;
            } else {
               if (ensureTexture == null) {
                  ensureTexture = grid.getDeclaredMethod("ensureTexture");
                  ensureTexture.setAccessible(true);
               }

               int[] names = new int[]{3314, 3315, 3316, 32878, 32877, 3312, 3313};
               int[] saved = new int[names.length];

               for(int i = 0; i < names.length; ++i) {
                  saved[i] = GL11C.glGetInteger(names[i]);
                  GL11C.glPixelStorei(names[i], 0);
               }

               int alignment = GL11C.glGetInteger(3317);
               GL11C.glPixelStorei(3317, 1);
               int unpackBuffer = GL11C.glGetInteger(35055);
               GL15C.glBindBuffer(35052, 0);
               int texture3d = GL11C.glGetInteger(32874);
               boolean var12 = false;

               try {
                  var12 = true;
                  ensureTexture.invoke((Object)null);
                  var12 = false;
               } finally {
                  if (var12) {
                     GL11C.glBindTexture(32879, texture3d);
                     GL15C.glBindBuffer(35052, unpackBuffer);
                     GL11C.glPixelStorei(3317, alignment);

                     for(int i = 0; i < names.length; ++i) {
                        GL11C.glPixelStorei(names[i], saved[i]);
                     }

                  }
               }

               GL11C.glBindTexture(32879, texture3d);
               GL15C.glBindBuffer(35052, unpackBuffer);
               GL11C.glPixelStorei(3317, alignment);

               for(int i = 0; i < names.length; ++i) {
                  GL11C.glPixelStorei(names[i], saved[i]);
               }

               return true;
            }
         } catch (NoSuchMethodException | ClassNotFoundException var14) {
            noGrid = true;
            return true;
         } catch (RuntimeException | LinkageError | ReflectiveOperationException var15) {
            Logger var10000 = WalkerEngine.LOGGER;
            String var10001 = "Could not prepare Veil's light shadow texture";
            return false;
         }
      }
   }

   public static void onClientTick(ClientTickEvent.Post event) {
      if (!GLOWS.isEmpty() && !broken) {
         Minecraft mc = Minecraft.getInstance();
         long now = mc.level != null ? mc.level.getGameTime() : Long.MAX_VALUE;

         try {
            Iterator<Glow> it = GLOWS.values().iterator();

            while(it.hasNext()) {
               Glow glow = (Glow)it.next();
               if (mc.level == null || now - glow.seen > 3L || now < glow.seen) {
                  glow.handle.free();
                  it.remove();
               }
            }

            if (GLOWS.isEmpty() && buffersOn) {
               VeilRenderSystem.renderer().disableBuffers(BUFFERS);
               buffersOn = false;
            }
         } catch (Throwable var6) {
            broken = true;
            Logger var10000 = WalkerEngine.LOGGER;
            String var10001 = "Jet Foot glow (Veil lights) unavailable";
         }

      }
   }

   private static final class Glow {
      final LightRenderHandle<PointLightData> handle;
      long seen;

      Glow(LightRenderHandle<PointLightData> handle) {
         this.handle = handle;
      }
   }
}
