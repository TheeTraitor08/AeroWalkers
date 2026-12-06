package aerowalker.client;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import aerowalker.engine.client.ModelParts;
import java.util.List;
public final class WaterJetModels {
 public static final ThreadLocal<Boolean> ACTIVE=new ThreadLocal<>();
 public static final ModelResourceLocation SOLE=model("water_jet_foot_pad"),STATIC=model("water_jet_foot_static");
 private static ModelResourceLocation[] corners(String name){var result=new ModelResourceLocation[4];for(int i=0;i<4;i++)result[i]=model(name+"_corner_"+i);return result;}
 private static final ModelResourceLocation[] NORMAL=corners("jet_foot"),WATER=corners("water_jet_foot"),ION=corners("ion_thruster");
 public static ModelResourceLocation corner(int i){return (Boolean.TRUE.equals(aerowalker.client.IonModels.ACTIVE.get())?ION:Boolean.TRUE.equals(ACTIVE.get())?WATER:NORMAL)[i];}
 public static final List<ModelResourceLocation> ALL=all();
 private static List<ModelResourceLocation> all(){var result=new java.util.ArrayList<>(List.of(SOLE,STATIC));for(var group:List.of(NORMAL,WATER,ION))result.addAll(java.util.Arrays.asList(group));return List.copyOf(result);}
 private static ModelResourceLocation model(String path){return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath("aerowalker","block/"+path));}
 public static ModelResourceLocation pick(ModelResourceLocation model){if(!Boolean.TRUE.equals(ACTIVE.get()))return model;if(model.equals(ModelParts.JET_SOLE))return SOLE;if(model.equals(ModelParts.JET_STATIC))return STATIC;return model;}
}
