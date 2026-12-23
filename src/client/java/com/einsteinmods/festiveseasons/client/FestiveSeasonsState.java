package com.einsteinmods.festiveseasons.client;

import com.einsteinmods.festiveseasons.client.colour.ColdColours;
import com.einsteinmods.festiveseasons.client.model.SnowySpriteSource;
import com.einsteinmods.festiveseasons.config.FestiveSeasonsSettings;
import com.einsteinmods.festiveseasons.config.JsonConfigFile;
import java.nio.file.Path;
import java.time.MonthDay;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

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

  /** Test-only day that replaces the computer's date ({@code /festive day}); null means none. */
  private static volatile @Nullable MonthDay testDay;

  private FestiveSeasonsState() {}

  /** The day the mod goes by: the computer's date, or the test day while one is set. */
  public static MonthDay today() {
    MonthDay day = testDay;
    return day != null ? day : MonthDay.now();
  }

  /**
   * Test only: makes the whole mod (holiday by date and snow level) believe it is {@code day}; null
   * goes back to the computer's date. Unlike a real change of day, reloads the resources when the
   * snow of that day needs other texture copies.
   */
  public static void setTestDay(@Nullable MonthDay day) {
    testDay = day;
    refresh();
    if (look.usesSnowyCopies() && !SnowySpriteSource.isBuiltFor(today())) {
      Minecraft.getInstance().reloadResourcePacks();
    }
  }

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
    look = FestiveLook.of(settings, settings.seasonOrDefault().holidayOn(today()));
  }

  /** Saves new settings and applies them at once (chunks are rebuilt when blocks change look). */
  public static void update(FestiveSeasonsSettings newSettings) {
    settings = newSettings;
    file.save(newSettings);
    refresh();
    if (look.usesSnowyCopies() && !SnowySpriteSource.copiesBuilt()) {
      // The snowy texture copies are only built while the look uses them: build them now (a
      // resource reload, like F3+T, only when the player switches to Christmas in the settings).
      Minecraft.getInstance().reloadResourcePacks();
    }
  }

  /**
   * Re-reads the date; the client tick calls it now and then so the season starts on its own. A
   * Christmas that starts while the game runs shows its snow after the next restart or F3+T (the
   * snowy copies are not built mid-game: user, 2026-12-22).
   */
  static void refresh() {
    FestiveLook next = FestiveLook.of(settings, settings.seasonOrDefault().holidayOn(today()));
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
