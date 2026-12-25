package net.mcreator.midnightlurker.fabric;

import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.particle.ParticleResources;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import net.mcreator.midnightlurker.port.PortUtil;
import net.mcreator.midnightlurker.port.bus.ClientEventIndex;
import net.mcreator.midnightlurker.port.bus.ClientTickEvent;
import net.mcreator.midnightlurker.port.bus.EntityJoinLevelEvent;
import net.mcreator.midnightlurker.port.bus.EntityLeaveLevelEvent;
import net.mcreator.midnightlurker.port.bus.EntityRenderersEvent;
import net.mcreator.midnightlurker.port.bus.LurkerBus;
import net.mcreator.midnightlurker.port.bus.RegisterMenuScreensEvent;
import net.mcreator.midnightlurker.port.bus.RegisterParticleProvidersEvent;
import net.mcreator.midnightlurker.port.bus.ScreenEvent;

/** Fabric client entry point: renderers, screens, packets and the client events posted on {@link LurkerBus} */
public final class MidnightlurkerFabricClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientEventIndex.register();
		PortUtil.clientRegistries = () -> Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.registryAccess();
		PortUtil.clientPlayer = () -> Minecraft.getInstance().player;
		FabricPlatform.CLIENTBOUND.forEach(MidnightlurkerFabricClient::receive);

		LurkerBus.post(new EntityRenderersEvent.RegisterRenderers(new EntityRenderersEvent.RegisterRenderers.Sink() {
			@Override
			public <T extends Entity> void register(EntityType<? extends T> type, EntityRendererProvider<T> provider) {
				Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, BuiltInRegistries.ENTITY_TYPE.getKey(type), provider);
			}
		}));
		LurkerBus.post(new EntityRenderersEvent.RegisterLayerDefinitions((location, definition) -> ModelLayerRegistry.registerModelLayer(location, definition::get)));
		LurkerBus.post(new RegisterParticleProvidersEvent(new RegisterParticleProvidersEvent.Sink() {
			@Override
			public <T extends ParticleOptions> void register(ParticleType<T> type, ParticleResources.SpriteParticleRegistration<T> registration) {
				ParticleProviderRegistry.getInstance().register(type, registration::create);
			}
		}));
		LurkerBus.post(new RegisterMenuScreensEvent(new RegisterMenuScreensEvent.Sink() {
			@Override
			public <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void register(MenuType<? extends M> type, MenuScreens.ScreenConstructor<M, U> constructor) {
				Registry.register(BuiltInClientRegistries.MENU_SCREEN, BuiltInRegistries.MENU.getKey(type), constructor);
			}
		}));

		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> LurkerBus.post(new ClientTickEvent.Post()));
		ScreenEvents.AFTER_INIT.register((minecraft, screen, width, height) -> ScreenEvents.afterExtract(screen)
				.register((s, guiGraphics) -> LurkerBus.post(new ScreenEvent.Render.Post(s, guiGraphics))));
		ClientEntityEvents.ENTITY_LOAD.register((entity, level) -> LurkerBus.post(new EntityJoinLevelEvent(entity, level)));
		ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> LurkerBus.post(new EntityLeaveLevelEvent(entity, level)));
	}

	private static <T extends CustomPacketPayload> void receive(FabricPlatform.Clientbound<T> packet) {
		ClientPlayNetworking.registerGlobalReceiver(packet.type(), (payload, context) -> packet.handler().accept(payload));
	}
}
