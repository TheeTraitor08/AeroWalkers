package aerowalker.engine.client;

import aerowalker.client.PaintRender;
import aerowalker.engine.WalkerEngine;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.io.Reader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.slf4j.Logger;

public final class ModelParts {
   public static final ModelResourceLocation FOOT_SOLE = part("leg_foot_pad");
   public static final ModelResourceLocation JET_SOLE = part("jet_foot_pad");
   public static final ModelResourceLocation JET_STATIC = part("jet_foot_static");
   public static final ModelResourceLocation CLIMB_SOLE = part("spiked_foot_pad");
   public static final ModelResourceLocation CLIMB_STATIC = part("spiked_foot_static");
   public static final ModelResourceLocation LEVER_LEFT = part("pilot_controls_lever_left");
   public static final ModelResourceLocation LEVER_RIGHT = part("pilot_controls_lever_right");
   public static final ModelResourceLocation CORE_SHAFT = part("walker_core_shaft");
   public static final ModelResourceLocation CORE_HANDLES = part("walker_core_handles");
   public static final ModelResourceLocation[] SPIKE = new ModelResourceLocation[]{part("spiked_foot_spike0"), part("spiked_foot_spike1"), part("spiked_foot_spike2"), part("spiked_foot_spike3")};
   private static final Map<String, Vector3f> PIVOTS = new HashMap<>();
   private static boolean loaded;

   private ModelParts() {
   }

   public static List<ModelResourceLocation> all() {
      var models = new java.util.ArrayList<>(List.of(SPIKE[0], SPIKE[1], SPIKE[2], SPIKE[3], FOOT_SOLE, JET_SOLE, JET_STATIC, CLIMB_SOLE, CLIMB_STATIC, LEVER_LEFT, LEVER_RIGHT, CORE_SHAFT, CORE_HANDLES));
      for(int f=0;f<8;f++) for(int l=0;l<4;l++) models.add(calcifer(f,l));
      return models;
   }

   static ModelResourceLocation calcifer(int f,int l) {return part("calcifer_frame_"+f+"_"+l);}

   static ModelResourceLocation part(String name) {
      return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath("aerowalker", "block/" + name));
   }

   public static Vector3f pivot(ModelResourceLocation part) {
      if (!loaded) {
         load();
      }

      String name = part.id().getPath().substring("block/".length());
      return (new Vector3f((Vector3fc)PIVOTS.getOrDefault(name, new Vector3f(8.0F, 8.0F, 8.0F)))).div(16.0F);
   }

   public static void invalidate() {
      loaded = false;
   }

   private static void load() {
      loaded = true;
      PIVOTS.clear();
      Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(ResourceLocation.fromNamespaceAndPath("aerowalker", "pivots.json"));
      if (!res.isEmpty()) {
         try {
            Reader reader = ((Resource)res.get()).openAsReader();

            try {
               JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();

               for(Map.Entry<String, JsonElement> e : json.entrySet()) {
                  JsonArray a = ((JsonElement)e.getValue()).getAsJsonArray();
                  PIVOTS.put((String)e.getKey(), new Vector3f(a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()));
               }
            } catch (Throwable var7) {
               if (reader != null) {
                  try {
                     reader.close();
                  } catch (Throwable var6) {
                     var7.addSuppressed(var6);
                  }
               }

               throw var7;
            }

            if (reader != null) {
               reader.close();
            }
         } catch (Exception var8) {
            Logger var10000 = WalkerEngine.LOGGER;
            String var10001 = "Could not read model pivots";
         }

      }
   }

   public static void turnLikeVariant(PoseStack ps, int yDegrees) {
      ps.translate((double)0.5F, (double)0.5F, (double)0.5F);
      ps.mulPose(Axis.YP.rotationDegrees((float)(-yDegrees)));
      ps.translate((double)-0.5F, (double)-0.5F, (double)-0.5F);
   }

   public static int variantY(Direction facing) {
      short var10000;
      switch (facing) {
         case EAST -> var10000 = 90;
         case SOUTH -> var10000 = 180;
         case WEST -> var10000 = 270;
         default -> var10000 = 0;
      }

      return var10000;
   }

   public static void draw(PoseStack ps, MultiBufferSource buffers, int light, int overlay, ModelResourceLocation location) {
      location = aerowalker.client.AmphibiousModels.pick(aerowalker.client.WaterJetModels.pick(aerowalker.client.IonModels.pick(location)));

      Minecraft mc = Minecraft.getInstance();
      BakedModel model = mc.getModelManager().getModel(location);
      RenderType type = Sheets.cutoutBlockSheet();
      mc.getBlockRenderer().getModelRenderer().renderModel(ps.last(), buffers.getBuffer(type), (BlockState)null, model, PaintRender.r(), PaintRender.g(), PaintRender.b(), light, overlay, ModelData.EMPTY, type);
   }
}
