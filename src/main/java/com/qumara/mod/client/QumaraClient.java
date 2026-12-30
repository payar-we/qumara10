package com.qumara.mod.client;

import com.qumara.mod.Qumara;
import com.qumara.mod.entity.AzaleaEntity;
import com.qumara.mod.entity.BombaEntity;
import com.qumara.mod.entity.BulboEntity;
import com.qumara.mod.entity.PimpolloEntity;
import com.qumara.mod.entity.QumaraEntity;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

public class QumaraClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(Qumara.BOSS, ctx -> new GeoRenderer<QumaraEntity>(ctx, "qumara", 1.6f));
        EntityRendererRegistry.register(Qumara.BULBO, ctx -> new GeoRenderer<BulboEntity>(ctx, "bulba", 1.5f));
        EntityRendererRegistry.register(Qumara.AZALEA, ctx -> new GeoRenderer<AzaleaEntity>(ctx, "azalea", 0.9f));
        EntityRendererRegistry.register(Qumara.PIMPOLLO, ctx -> new GeoRenderer<PimpolloEntity>(ctx, "pimpollo", 2.4f));
        EntityRendererRegistry.register(Qumara.BOMBA, ctx -> new GeoRenderer<BombaEntity>(ctx, "bomba", 0.7f));
        EntityRendererRegistry.register(Qumara.BULBA, ctx -> new GeoRenderer<com.qumara.mod.entity.BulbaEntity>(ctx, "bulba", 1.0f));
        EntityRendererRegistry.register(Qumara.FRUTA, ctx -> new GeoRenderer<com.qumara.mod.entity.FrutaEntity>(ctx, "floral", 0.9f));
        net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
                .register(com.qumara.mod.Humo.TIPO, HumoParticle::provider);
        EntityRendererRegistry.register(Qumara.DINO, ctx -> new GeoRenderer<com.qumara.mod.entity.DinoEntity>(ctx, "dino", 0.95f));
        EntityRendererRegistry.register(Qumara.ZONA, ZonaRenderer::new);
        ClientTickEvents.START_CLIENT_TICK.register(AgarreHud::block);
        ClientTickEvents.END_CLIENT_TICK.register(AgarreHud::tick);
        ClientTickEvents.END_CLIENT_TICK.register(Musica::update);
        ClientTickEvents.END_CLIENT_TICK.register(Cinematic::tick);
        HudRenderCallback.EVENT.register((gui, delta) -> {
            BossHud.render(gui);
            AgarreHud.render(gui);
            Cinematic.overlay(gui);
        });
    }
}
