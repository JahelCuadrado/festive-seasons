package com.einsteinmods.festiveseasons.client;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.client.config.FestiveSeasonsSettingsScreen;
import com.einsteinmods.festiveseasons.client.entity.ScarfLayers;
import com.einsteinmods.festiveseasons.client.model.FestiveModels;
import com.einsteinmods.festiveseasons.client.sky.NorthernLights;
import com.einsteinmods.festiveseasons.client.sky.SantaSleigh;
import com.einsteinmods.festiveseasons.client.sound.ChristmasSounds;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Client entrypoint: settings, model wrappers, scarf layers, far-off sounds, northern lights,
 * Santa's sleigh and the settings key.
 */
public final class FestiveSeasonsClient implements ClientModInitializer {
  /** The date is checked once a minute, so the season starts and ends on its own. */
  private static final int SEASON_CHECK_TICKS = 20 * 60;

  private static final KeyMapping.Category CATEGORY =
      KeyMapping.Category.register(FestiveSeasons.id("main"));

  private final ChristmasSounds christmasSounds = new ChristmasSounds();
  private int ticksToSeasonCheck = SEASON_CHECK_TICKS;

  /** Unbound by default, so it never clashes with vanilla or other mods. */
  private final KeyMapping openSettings =
      KeyMappingHelper.registerKeyMapping(
          new KeyMapping(
              "key.festiveseasons.settings", InputConstants.UNKNOWN.getValue(), CATEGORY));

  @Override
  public void onInitializeClient() {
    FestiveSeasonsState.load(FabricLoader.getInstance().getConfigDir());
    ModelLoadingPlugin.register(new FestiveModels());
    ScarfLayers.register();
    ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
  }

  private void onClientTick(Minecraft minecraft) {
    christmasSounds.tick(minecraft);
    NorthernLights.tick(minecraft);
    SantaSleigh.tick(minecraft);
    if (--ticksToSeasonCheck <= 0) {
      ticksToSeasonCheck = SEASON_CHECK_TICKS;
      FestiveSeasonsState.refresh();
    }
    while (openSettings.consumeClick()) {
      if (minecraft.gui.screen() == null) {
        minecraft.gui.setScreen(new FestiveSeasonsSettingsScreen(null));
      }
    }
  }
}
