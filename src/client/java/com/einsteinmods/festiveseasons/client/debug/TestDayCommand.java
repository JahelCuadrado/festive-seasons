package com.einsteinmods.festiveseasons.client.debug;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.client.night.HalloweenNight;
import com.einsteinmods.festiveseasons.client.sound.DistantSounds;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import java.time.Month;
import java.time.MonthDay;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.function.Function;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Test-only client command {@code /festive day <month> <day> [function]} and {@code /festive day
 * today [function]}, and {@code /festive flock|bats|spirit|eyes|howl|crow|bells} for the Halloween
 * night visitors. With a day, the whole mod goes by that date (Halloween, Christmas, snow level)
 * instead of the computer's, then the optional data pack function runs (the guided tour of the test
 * world: one click changes the date and moves on). Registered only when the JVM runs with {@code
 * -Dfestiveseasons.testCommands=true} (test instances); players never see it. Client commands also
 * run from chat clicks: Fabric's command API intercepts {@code
 * ClientPacketListener#sendUnattendedCommand}.
 */
public final class TestDayCommand {
  /** JVM flag that turns the test commands on. */
  private static final String FLAG = "festiveseasons.testCommands";

  private static final String MONTH = "month";
  private static final String DAY = "day";
  private static final String FUNCTION = "function";
  private static final int MONTHS = 12;
  private static final int LONGEST_MONTH = 31;
  private static final Pattern FUNCTION_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

  private TestDayCommand() {}

  /** Registers the command if the JVM flag is set; otherwise does nothing. */
  public static void registerIfEnabled() {
    if (!Boolean.getBoolean(FLAG)) {
      return;
    }
    ClientCommandRegistrationCallback.EVENT.register(
        (dispatcher, context) ->
            dispatcher.register(
                ClientCommands.literal("festive")
                    .then(visitor("flock", HalloweenNight::sendFlockPast))
                    .then(visitor("bats", HalloweenNight::sendLooseBats))
                    .then(visitor("spirit", HalloweenNight::sendSpirit))
                    .then(visitor("eyes", HalloweenNight::sendEyes))
                    .then(visitor("howl", (minecraft, l, p) -> DistantSounds.howl(minecraft)))
                    .then(visitor("crow", (minecraft, l, p) -> DistantSounds.caw(minecraft)))
                    .then(visitor("bells", (minecraft, l, p) -> DistantSounds.ringBells(minecraft)))
                    .then(
                        ClientCommands.literal("day")
                            .then(withFunction(ClientCommands.literal("today"), c -> null))
                            .then(
                                ClientCommands.argument(
                                        MONTH, IntegerArgumentType.integer(1, MONTHS))
                                    .then(
                                        withFunction(
                                            ClientCommands.argument(
                                                DAY, IntegerArgumentType.integer(1, LONGEST_MONTH)),
                                            TestDayCommand::chosenDay))))));
  }

  /** {@code /festive <name>}: sends that night visitor at once instead of waiting minutes. */
  private static LiteralArgumentBuilder<FabricClientCommandSource> visitor(
      String name, Visitor visitor) {
    return ClientCommands.literal(name)
        .executes(
            c -> {
              FabricClientCommandSource source = c.getSource();
              visitor.send(source.getClient(), source.getLevel(), source.getPlayer());
              return 1;
            });
  }

  @FunctionalInterface
  private interface Visitor {
    void send(Minecraft minecraft, ClientLevel level, LocalPlayer player);
  }

  /** {@code node} runs with the day {@code day} reads, alone or followed by a function id. */
  private static <T extends ArgumentBuilder<FabricClientCommandSource, T>> T withFunction(
      T node, Function<CommandContext<FabricClientCommandSource>, @Nullable MonthDay> day) {
    return node.executes(c -> apply(c, day.apply(c), null))
        .then(
            ClientCommands.argument(FUNCTION, StringArgumentType.greedyString())
                .executes(c -> apply(c, day.apply(c), StringArgumentType.getString(c, FUNCTION))));
  }

  /** The chosen date; a day past the end of its month counts as the last one. */
  private static MonthDay chosenDay(CommandContext<FabricClientCommandSource> context) {
    Month month = Month.of(IntegerArgumentType.getInteger(context, MONTH));
    int day = IntegerArgumentType.getInteger(context, DAY);
    return MonthDay.of(month, Math.min(day, month.maxLength()));
  }

  private static int apply(
      CommandContext<FabricClientCommandSource> context,
      @Nullable MonthDay day,
      @Nullable String function) {
    FabricClientCommandSource source = context.getSource();
    if (function != null && !FUNCTION_ID.matcher(function).matches()) {
      source.sendError(Component.literal("Not a function id: " + function));
      return 0;
    }
    FestiveSeasonsState.setTestDay(day);
    MonthDay today = FestiveSeasonsState.today();
    source.sendFeedback(
        Component.literal(
            (day == null ? "Real date: " : "Test date: ")
                + today.getDayOfMonth()
                + " "
                + today.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH)));
    if (function != null) {
      source.getPlayer().connection.sendCommand("function " + function);
    }
    return 1;
  }
}
