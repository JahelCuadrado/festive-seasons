package com.einsteinmods.festiveseasons.client.menu;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import java.util.List;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;

/**
 * Festive splash texts for the title screen. English on purpose, like vanilla's splashes ({@code
 * texts/splashes.txt} is not translated either).
 */
public final class ChristmasSplashes {
  /** Vanilla's splash colour ({@code SplashManager#DEFAULT_STYLE}). */
  private static final Style SPLASH_STYLE = Style.EMPTY.withColor(0xFFFFFF00);

  private static final List<SplashRenderer> SPLASHES =
      List.of(
              "Merry Christmas!",
              "Ho ho ho!",
              "Let it snow!",
              "Jingle all the way!",
              "Deck the halls!",
              "Now with extra snow!",
              "Hot cocoa included!",
              "Mind the mistletoe!",
              "Gingerbread approved!",
              "Sleigh bells ring!",
              "Snowmen welcome!",
              "Season's greetings!",
              "Happy holidays!",
              "Fa la la la la!",
              "Northern lights tonight!",
              "Joy to the world!",
              "Winter wonderland!",
              "Wrapped with a bow!",
              "Peace on earth!",
              "Even creepers wear sweaters!",
              "A yule log, not a log block!",
              "Warm by the fire!",
              "Snow day!")
          .stream()
          .map(text -> new SplashRenderer(Component.literal(text).setStyle(SPLASH_STYLE)))
          .toList();

  private static final RandomSource RANDOM = RandomSource.create();

  private ChristmasSplashes() {}

  /** A random Christmas splash while the Christmas menu shows, else null (vanilla's pick). */
  public static @Nullable SplashRenderer pick() {
    if (!FestiveSeasonsState.look().christmasMenu()) {
      return null;
    }
    return SPLASHES.get(RANDOM.nextInt(SPLASHES.size()));
  }
}
