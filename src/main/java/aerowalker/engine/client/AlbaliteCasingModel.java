package aerowalker.engine.client;

import aerowalker.engine.ModContent;
import com.google.common.collect.UnmodifiableIterator;
import com.simibubi.create.content.decoration.encasing.CasingBlock;
import com.simibubi.create.foundation.block.connected.AllCTTypes;
import com.simibubi.create.foundation.block.connected.CTModel;
import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;
import com.simibubi.create.foundation.block.connected.CTSpriteShifter;
import com.simibubi.create.foundation.block.connected.SimpleCTBehaviour;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;

public final class AlbaliteCasingModel {
   public static final CTSpriteShiftEntry SHIFT;

   private AlbaliteCasingModel() {
   }

   public static void wrap(ModelEvent.ModifyBakingResult event) {
      UnmodifiableIterator var1 = ((CasingBlock)ModContent.ALBALITE_CASING.get()).getStateDefinition().getPossibleStates().iterator();

      while(var1.hasNext()) {
         BlockState state = (BlockState)var1.next();
         ModelResourceLocation location = BlockModelShaper.stateToModelLocation(state);
         BakedModel model = (BakedModel)event.getModels().get(location);
         if (model != null && !(model instanceof CTModel)) {
            event.getModels().put(location, new CTModel(model, new SimpleCTBehaviour(SHIFT)));
         }
      }

   }

   static {
      SHIFT = CTSpriteShifter.getCT(AllCTTypes.OMNIDIRECTIONAL, ResourceLocation.fromNamespaceAndPath("aerowalker", "block/albalite_casing"), ResourceLocation.fromNamespaceAndPath("aerowalker", "block/albalite_casing_connected"));
   }
}
