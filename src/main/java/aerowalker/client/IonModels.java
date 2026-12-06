package aerowalker.client;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import aerowalker.engine.client.ModelParts;
import java.util.List;
public final class IonModels {
 public static final ThreadLocal<Boolean> ACTIVE=new ThreadLocal<>();
 public static final ModelResourceLocation BODY=model("ion_thruster_static"),SOLE=model("ion_thruster_pad"),FLUID_PORT=model("core_port_fluid"),FE_PORT=model("core_port_fe");
 public static final List<ModelResourceLocation> ALL=List.of(BODY,SOLE,FLUID_PORT,FE_PORT);
 private static ModelResourceLocation model(String path){return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath("aerowalker","block/"+path));}
 public static ModelResourceLocation pick(ModelResourceLocation part){if(!Boolean.TRUE.equals(ACTIVE.get()))return part;if(part.equals(ModelParts.JET_STATIC))return BODY;if(part.equals(ModelParts.JET_SOLE))return SOLE;return part;}
}
