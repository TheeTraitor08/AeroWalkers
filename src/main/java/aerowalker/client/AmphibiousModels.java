package aerowalker.client;
import aerowalker.engine.client.ModelParts;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import java.util.List;
public final class AmphibiousModels {
 public static final ThreadLocal<Boolean> ACTIVE=new ThreadLocal<>();
 private static ModelResourceLocation model(String s){return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath("aerowalker","block/amphibious_foot_"+s));}
 public static final ModelResourceLocation SOLE=model("pad"),BODY=model("static");
 public static final List<ModelResourceLocation> ALL=List.of(SOLE,BODY);
 public static ModelResourceLocation pick(ModelResourceLocation p){if(!Boolean.TRUE.equals(ACTIVE.get()))return p;if(p.equals(ModelParts.FOOT_SOLE))return SOLE;return p;}
}
