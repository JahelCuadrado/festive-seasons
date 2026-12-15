package com.einsteinmods.festiveseasons.client;

import com.einsteinmods.festiveseasons.client.colour.ColdColours;
import com.einsteinmods.festiveseasons.config.FestiveSeasonsSettings;
import com.einsteinmods.festiveseasons.config.JsonConfigFile;
import java.nio.file.Path;
import java.time.MonthDay;
import net.minecraft.client.Minecraft;

/**
 * Holds the player's settings and the look they produce today. Global on purpose: model wrappers
 * (chunk meshing threads), mixins and render layers have no other way to reach it. The look is one
 * volatile immutable record, so readers pay a single volatile read and never see half an update.
 */
public final class FestiveSeasonsState {
  private static volatile FestiveLook look = FestiveLook.VANILLA;
  private static FestiveSeasonsSettings settings = FestiveSeasonsSettings.DEFAULTS;
  private static JsonConfigFile<FestiveSeasonsSettings> file =
      new JsonConfigFile<>(
          Path.of(FestiveSeasonsSettings.FILE_NAME),
          FestiveSeasonsSettings.class,
          FestiveSeasonsSettings.DEFAULTS);

  private FestiveSeasonsState() {}

  public static FestiveLook look() {
    return look;
  }

  public static FestiveSeasonsSettings settings() {
    return settings;
  }

  /** Loads {@code festiveseasons.json} from {@code configDirectory}; called once at start-up. */
  static void load(Path configDirectory) {
    file =
        new JsonConfigFile<>(
            configDirectory.resolve(FestiveSeasonsSettings.FILE_NAME),
            FestiveSeasonsSettings.class,
            FestiveSeasonsSettings.DEFAULTS);
    settings = file.load();
    look = FestiveLook.of(settings, settings.seasonOrDefault().isActive(MonthDay.now()));
  }

  /** Saves new settings and applies them at once (chunks are rebuilt when blocks change look). */
  public static void update(FestiveSeasonsSettings newSettings) {
    settings = newSettings;
    file.save(newSettings);
    refresh();
  }

  /** Re-reads the date; the client tick calls it now and then so the season starts on its own. */
  static void refresh() {
    FestiveLook next =
        FestiveLook.of(settings, settings.seasonOrDefault().isActive(MonthDay.now()));
    FestiveLook previous = look;
    if (next.equals(previous)) {
      return;
    }
    look = next;
    if (next.coldColours() != previous.coldColours()) {
      ColdColours.select(next.coldColours());
    }
    Minecraft minecraft = Minecraft.getInstance();
    if (next.meshesDifferFrom(previous)) {
      // Rebuilds every chunk mesh and clears the biome tint caches ({@code LevelExtractor}).
      minecraft.levelExtractor.allChanged();
    }
  }
}
