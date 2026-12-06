package aerowalker.engine.content;

import aerowalker.engine.WalkerEngine;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.slf4j.Logger;

public final class BlockShapes {
   private static final Map<String, List<double[]>> BOXES = load();
   private static final Map<String, VoxelShape> CACHE = new HashMap<>();

   private BlockShapes() {
   }

   public static synchronized VoxelShape get(String block, int x, int y) {
      return (VoxelShape)CACHE.computeIfAbsent(block + "/" + x + "/" + y, (k) -> build(block, x, y));
   }

   public static VoxelShape facing(String block, Direction facing) {
      VoxelShape var10000;
      switch (facing) {
         case SOUTH -> var10000 = get(block, 0, 180);
         case EAST -> var10000 = get(block, 0, 90);
         case WEST -> var10000 = get(block, 0, 270);
         case UP -> var10000 = get(block, 270, 0);
         case DOWN -> var10000 = get(block, 90, 0);
         default -> var10000 = get(block, 0, 0);
      }

      return var10000;
   }

   public static int yOf(Direction facing) {
      short var10000;
      switch (facing) {
         case SOUTH -> var10000 = 180;
         case EAST -> var10000 = 90;
         case WEST -> var10000 = 270;
         default -> var10000 = 0;
      }

      return var10000;
   }

   private static VoxelShape build(String block, int x, int y) {
      List<double[]> boxes = (List)BOXES.get(block);
      if (boxes != null && !boxes.isEmpty()) {
         VoxelShape shape = Shapes.empty();

         for(double[] b : boxes) {
            double[] lo = new double[]{b[0] - (double)8.0F, b[1] - (double)8.0F, b[2] - (double)8.0F};
            double[] hi = new double[]{b[3] - (double)8.0F, b[4] - (double)8.0F, b[5] - (double)8.0F};

            for(int i = 0; i < x / 90; ++i) {
               double[] l = new double[]{lo[0], lo[2], -lo[1]};
               double[] h = new double[]{hi[0], hi[2], -hi[1]};
               lo = min(l, h);
               hi = max(l, h);
            }

            for(int i = 0; i < y / 90; ++i) {
               double[] l = new double[]{-lo[2], lo[1], lo[0]};
               double[] h = new double[]{-hi[2], hi[1], hi[0]};
               lo = min(l, h);
               hi = max(l, h);
            }

            shape = Shapes.or(shape, Shapes.box((lo[0] + (double)8.0F) / (double)16.0F, (lo[1] + (double)8.0F) / (double)16.0F, (lo[2] + (double)8.0F) / (double)16.0F, (hi[0] + (double)8.0F) / (double)16.0F, (hi[1] + (double)8.0F) / (double)16.0F, (hi[2] + (double)8.0F) / (double)16.0F));
         }

         return shape.optimize();
      } else {
         return Shapes.block();
      }
   }

   private static double[] min(double[] a, double[] b) {
      return new double[]{Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.min(a[2], b[2])};
   }

   private static double[] max(double[] a, double[] b) {
      return new double[]{Math.max(a[0], b[0]), Math.max(a[1], b[1]), Math.max(a[2], b[2])};
   }

   private static Map<String, List<double[]>> load() {
      Map<String, List<double[]>> out = new HashMap<>();

      try {
         InputStream in = BlockShapes.class.getResourceAsStream("/assets/aerowalker/shapes.json");

         Object var14;
         label84: {
            try {
               if (in == null) {
                  var14 = out;
                  break label84;
               }

               JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();

               for(Map.Entry<String, JsonElement> e : json.entrySet()) {
                  List<double[]> boxes = new ArrayList<>();

                  for(JsonElement box : ((JsonElement)e.getValue()).getAsJsonArray()) {
                     JsonArray a = box.getAsJsonArray();
                     double[] b = new double[6];

                     for(int i = 0; i < 6; ++i) {
                        b[i] = a.get(i).getAsDouble();
                     }

                     boxes.add(b);
                  }

                  out.put((String)e.getKey(), boxes);
               }
            } catch (Throwable var12) {
               if (in != null) {
                  try {
                     in.close();
                  } catch (Throwable var11) {
                     var12.addSuppressed(var11);
                  }
               }

               throw var12;
            }

            if (in != null) {
               in.close();
            }

            return out;
         }

         if (in != null) {
            in.close();
         }

         return (Map<String, List<double[]>>)var14;
      } catch (Exception var13) {
         Logger var10000 = WalkerEngine.LOGGER;
         String var10001 = "Could not read block shapes";
         return out;
      }
   }
}
