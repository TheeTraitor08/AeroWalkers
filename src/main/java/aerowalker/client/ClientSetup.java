package aerowalker.client;
import aerowalker.ControlsMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
@EventBusSubscriber(modid=ControlsMod.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class ClientSetup {
 @SubscribeEvent public static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e){e.enqueueWork(()->{for(var item:net.minecraft.core.registries.BuiltInRegistries.ITEM)if(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(ControlsMod.ID))if(com.simibubi.create.foundation.item.TooltipModifier.REGISTRY.get(item)==null)com.simibubi.create.foundation.item.TooltipModifier.REGISTRY.register(item,new com.simibubi.create.foundation.item.ItemDescription.Modifier(item,net.createmod.catnip.lang.FontHelper.Palette.STANDARD_CREATE));});}
 @SubscribeEvent public static void blockColors(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Block e){for(var block:net.minecraft.core.registries.BuiltInRegistries.BLOCK)if(block.defaultBlockState().hasProperty(aerowalker.paint.PaintState.COLOR))e.register((state,level,pos,tint)->tint==0?aerowalker.paint.PaintState.color(state):0xffffff,block);}
 @SubscribeEvent public static void itemColors(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item e){for(var block:net.minecraft.core.registries.BuiltInRegistries.BLOCK)if(block.defaultBlockState().hasProperty(aerowalker.paint.PaintState.COLOR))e.register((stack,tint)->{if(tint!=0||!aerowalker.paint.PaintState.allowed(block.defaultBlockState()))return 0xffffff;var state=stack.get(net.minecraft.core.component.DataComponents.BLOCK_STATE);if(state==null)return 0xffffff;try{return aerowalker.paint.Palette.rgb(Integer.parseInt(state.properties().getOrDefault("paint","0")));}catch(NumberFormatException ex){return 0xffffff;}},block.asItem());}
 @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e){e.registerBlockEntityRenderer(ControlsMod.SE.get(),StabilizerRenderer::new);e.registerBlockEntityRenderer(ControlsMod.POWER_BE.get(),PowerWireRenderer::new);}
 @SubscribeEvent public static void models(ModelEvent.RegisterAdditional e){e.register(StabilizerRenderer.ROTOR);e.register(StabilizerRenderer.SHAFT);for(var m:WaterJetModels.ALL)e.register(m);for(var m:IonModels.ALL)e.register(m);for(var m:AmphibiousModels.ALL)e.register(m);e.register(OffsetterModels.BASE);e.register(OffsetterModels.MIDDLE);e.register(OffsetterModels.TIP);e.register(OffsetterModels.FOOT_BASE);e.register(OffsetterModels.FOOT_MIDDLE);e.register(OffsetterModels.FOOT_TIP);}
}
