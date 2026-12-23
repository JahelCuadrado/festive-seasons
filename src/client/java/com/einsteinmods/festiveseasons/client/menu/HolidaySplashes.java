package com.einsteinmods.festiveseasons.client.menu;

import com.einsteinmods.festiveseasons.client.FestiveLook;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;

/**
 * Festive splash texts for the title screen. English on purpose, like vanilla's splashes ({@code
 * texts/splashes.txt} is not translated either).
 */
public final class HolidaySplashes {
  /** Vanilla's splash colour ({@code SplashManager#DEFAULT_STYLE}). */
  private static final Style SPLASH_STYLE = Style.EMPTY.withColor(0xFFFFFF00);

  private static final List<SplashRenderer> CHRISTMAS =
      splashes(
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
          "Snow day!");

  private static final List<SplashRenderer> HALLOWEEN =
      splashes(
          "Happy Halloween!",
          "Trick or treat!",
          "Boo!",
          "Spooky season!",
          "Now with extra cobwebs!",
          "Bats included!",
          "Don't look behind you!",
          "Something is watching from the leaves!",
          "The trader brought a scythe!",
          "It's only a costume!",
          "Which witch is which?",
          "Creepers need no costume!",
          "Eat, drink and be scary!",
          "Fangs a lot!",
          "Red moon tonight!",
          "Mind the coffin lid!",
          "Skeletons in the closet!",
          "Ghosts welcome!",
          "Every pumpkin has a face!",
          "The dog has eight legs!",
          "Beware of the black cat!",
          "Broom parking only!",
          "Carve responsibly!");

  private static final RandomSource RANDOM = RandomSource.create();

  private HolidaySplashes() {}

  private static List<SplashRenderer> splashes(String... texts) {
    return Stream.of(texts)
        .map(text -> new SplashRenderer(Component.literal(text).setStyle(SPLASH_STYLE)))
        .toList();
  }

  /** A random splash of the holiday whose menu shows, else null (vanilla's pick). */
  public static @Nullable SplashRenderer pick() {
    FestiveLook look = FestiveSeasonsState.look();
    if (look.christmasMenu()) {
      return random(CHRISTMAS);
    }
    return look.halloween().halloweenMenu() ? random(HALLOWEEN) : null;
  }

  private static SplashRenderer random(List<SplashRenderer> splashes) {
    return splashes.get(RANDOM.nextInt(splashes.size()));
  }
}
