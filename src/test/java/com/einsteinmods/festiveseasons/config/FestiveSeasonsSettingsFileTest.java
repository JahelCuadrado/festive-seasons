package com.einsteinmods.festiveseasons.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.einsteinmods.festiveseasons.core.SnowStyle;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FestiveSeasonsSettingsFileTest {
  @TempDir Path folder;

  /** Files written before tree stars, presents and bows were removed still hold their keys. */
  @Test
  void fileWithRemovedSettingsStillLoadsItsOtherValues() throws IOException {
    Path path = folder.resolve(FestiveSeasonsSettings.FILE_NAME);
    Files.writeString(
        path,
        """
        {
          "schemaVersion": 1,
          "treeStars": false,
          "treePresents": true,
          "garlands": false,
          "bows": false,
          "musicBox": false
        }
        """,
        StandardCharsets.UTF_8);

    FestiveSeasonsSettings settings =
        new JsonConfigFile<>(path, FestiveSeasonsSettings.class, FestiveSeasonsSettings.DEFAULTS)
            .load();

    assertFalse(settings.showsGarlands());
    assertFalse(settings.playsMusicBox());
    assertTrue(settings.showsSnowyLeaves());
    assertFalse(settings.showsTinsel());
  }

  /** Tinsel now starts off; a file that turned it on keeps it. */
  @Test
  void tinselStartsOffAndASavedChoiceIsKept() throws IOException {
    assertFalse(FestiveSeasonsSettings.DEFAULTS.showsTinsel());
    assertTrue(load("{\"schemaVersion\": 1, \"tinsel\": true}").showsTinsel());
  }

  /** Files written before the snow style existed get snowy leaves; the bells now start off. */
  @Test
  void olderFileTakesTheNewDefaults() throws IOException {
    FestiveSeasonsSettings settings = load("{\"schemaVersion\": 1, \"tinsel\": false}");

    assertEquals(SnowStyle.SNOWY_LEAVES, settings.snowStyleOrDefault());
    assertFalse(settings.playsSleighBells());
    assertFalse(settings.showsTinsel());
  }

  @Test
  void chosenSnowStyleAndBellsAreKept() throws IOException {
    FestiveSeasonsSettings settings =
        load("{\"schemaVersion\": 1, \"snowStyle\": \"CAP\", \"sleighBells\": true}");

    assertEquals(SnowStyle.CAP, settings.snowStyleOrDefault());
    assertTrue(settings.playsSleighBells());
  }

  private FestiveSeasonsSettings load(String json) throws IOException {
    Path path = folder.resolve(FestiveSeasonsSettings.FILE_NAME);
    Files.writeString(path, json, StandardCharsets.UTF_8);
    return new JsonConfigFile<>(path, FestiveSeasonsSettings.class, FestiveSeasonsSettings.DEFAULTS)
        .load();
  }
}
