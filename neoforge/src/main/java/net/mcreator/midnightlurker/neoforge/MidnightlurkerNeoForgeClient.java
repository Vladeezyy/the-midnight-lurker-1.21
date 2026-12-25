package net.mcreator.midnightlurker.neoforge;

import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderHudEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.extensions.common.IClientMobEffectExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleResources;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import net.mcreator.midnightlurker.MidnightlurkerMod;
import net.mcreator.midnightlurker.init.MidnightlurkerModMobEffects;
import net.mcreator.midnightlurker.port.EffectVisibility;
import net.mcreator.midnightlurker.port.PortUtil;
import net.mcreator.midnightlurker.port.bus.ClientEventIndex;
import net.mcreator.midnightlurker.port.bus.LurkerBus;

/** NeoForge client entry point: the client events posted on {@link LurkerBus} */
@Mod(value = MidnightlurkerMod.MODID, dist = Dist.CLIENT)
public final class MidnightlurkerNeoForgeClient {
	public MidnightlurkerNeoForgeClient(IEventBus modBus) {
		ClientEventIndex.register();
		PortUtil.clientRegistries = () -> Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.registryAccess();
		PortUtil.clientPlayer = () -> Minecraft.getInstance().player;

		modBus.addListener(MidnightlurkerNeoForgeClient::registerClientEntries);
		modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> LurkerBus.post(new net.mcreator.midnightlurker.port.bus.EntityRenderersEvent.RegisterLayerDefinitions(event::registerLayerDefinition)));
		modBus.addListener(MidnightlurkerNeoForgeClient::registerClientExtensions);

		IEventBus bus = NeoForge.EVENT_BUS;
		bus.addListener((ClientTickEvent.Post event) -> LurkerBus.post(new net.mcreator.midnightlurker.port.bus.ClientTickEvent.Post()));
		bus.addListener((RenderHudEvent.Pre event) -> LurkerBus.post(new net.mcreator.midnightlurker.port.bus.RenderGuiEvent.Pre(event.getGuiGraphics())));
		bus.addListener((ScreenEvent.Render.Post event) -> LurkerBus.post(new net.mcreator.midnightlurker.port.bus.ScreenEvent.Render.Post(event.getScreen(), event.getGuiGraphics())));
		bus.addListener((ViewportEvent.ComputeFogColor event) -> {
			var ours = new net.mcreator.midnightlurker.port.bus.ViewportEvent.ComputeFogColor(event.getCamera(), event.getPartialTick(), event.getRed(), event.getGreen(), event.getBlue());
			LurkerBus.post(ours);
			event.setRed(ours.getRed());
			event.setGreen(ours.getGreen());
			event.setBlue(ours.getBlue());
		});
		bus.addListener((ViewportEvent.RenderFog event) -> {
			var ours = new net.mcreator.midnightlurker.port.bus.ViewportEvent.RenderFog(event.getType(), event.getCamera(), event.getPartialTick(), event.getNearPlaneDistance(),
					event.getFarPlaneDistance());
			LurkerBus.post(ours);
			event.setNearPlaneDistance(ours.getNearPlaneDistance());
			event.setFarPlaneDistance(ours.getFarPlaneDistance());
		});
	}

	/** The effects' inventory / HUD visibility (port.EffectVisibility) */
	private static void registerClientExtensions(RegisterClientExtensionsEvent event) {
		for (var entry : MidnightlurkerModMobEffects.REGISTRY.getEntries()) {
			MobEffect effect = entry.get();
			if (effect instanceof EffectVisibility visibility) {
				event.registerMobEffect(new IClientMobEffectExtensions() {
					@Override
					public boolean isVisibleInInventory(MobEffectInstance instance) {
						return visibility.isVisibleInInventory(instance);
					}

					@Override
					public boolean isVisibleInGui(MobEffectInstance instance) {
						return visibility.isVisibleInGui(instance);
					}
				}, effect);
			}
		}
	}

	/** 26.4: renderers, particle providers and screens are client registries, filled in RegisterEvent */
	private static void registerClientEntries(RegisterEvent event) {
		if (event.getRegistryKey() == ClientRegistries.ENTITY_RENDERER) {
			LurkerBus.post(new net.mcreator.midnightlurker.port.bus.EntityRenderersEvent.RegisterRenderers(new net.mcreator.midnightlurker.port.bus.EntityRenderersEvent.RegisterRenderers.Sink() {
				@Override
				public <T extends Entity> void register(EntityType<? extends T> type, EntityRendererProvider<T> provider) {
					event.register(ClientRegistries.ENTITY_RENDERER, BuiltInRegistries.ENTITY_TYPE.getKey(type), () -> provider);
				}
			}));
		} else if (event.getRegistryKey() == ClientRegistries.PARTICLE_PROVIDER) {
			LurkerBus.post(new net.mcreator.midnightlurker.port.bus.RegisterParticleProvidersEvent(new net.mcreator.midnightlurker.port.bus.RegisterParticleProvidersEvent.Sink() {
				@Override
				public <T extends ParticleOptions> void register(ParticleType<T> type, ParticleResources.SpriteParticleRegistration<T> registration) {
					event.register(ClientRegistries.PARTICLE_PROVIDER, BuiltInRegistries.PARTICLE_TYPE.getKey(type), () -> ParticleResources.instantiateSpriteParticleRegistration(type, registration));
				}
			}));
		} else if (event.getRegistryKey() == ClientRegistries.MENU_SCREEN) {
			LurkerBus.post(new net.mcreator.midnightlurker.port.bus.RegisterMenuScreensEvent(new net.mcreator.midnightlurker.port.bus.RegisterMenuScreensEvent.Sink() {
				@Override
				public <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void register(MenuType<? extends M> type, MenuScreens.ScreenConstructor<M, U> constructor) {
					event.register(ClientRegistries.MENU_SCREEN, BuiltInRegistries.MENU.getKey(type), () -> constructor);
				}
			}));
		}
	}
}
