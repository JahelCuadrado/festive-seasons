package com.einsteinmods.festiveseasons.gametest;

import com.einsteinmods.festiveseasons.client.model.SnowSettling;
import com.einsteinmods.festiveseasons.client.model.SnowyTopModel;
import com.einsteinmods.festiveseasons.client.night.HalloweenNight;
import com.einsteinmods.festiveseasons.core.HolidayChoice;
import com.einsteinmods.festiveseasons.core.MobCostumes;
import com.einsteinmods.festiveseasons.core.SnowStyle;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Close-ups of what the user found wrong when playing (2026-12-22): snow on rails, the frost
 * floating over the glass, fences losing their lights when others join them, gates losing their
 * snow while they swing, and the Halloween mobs, webs, bats and spirits. Listed first, so the
 * models it checks at the title screen were baked at a cold start, before any world bound the tags.
 */
public final class CloseUpsClientGameTest implements FabricClientGameTest {
  private static final int SETTLE = 40;
  private static final int LONG_SETTLE = 100;
  private static final int VIEW_DISTANCE = 5;

  /** The middle of a gate's swing in Fancy World Animations (10 ticks), if it is installed. */
  private static final int MID_SWING = 4;

  /** High up, to see past the game's own chunks to Distant Horizons' terrain, if installed. */
  private static final String FAR_VIEW = "tp @p 0 10 0 0 25";

  private static final int FAR_SETTLE = 200;

  private static final AABB MOBS = new AABB(38, -64, 0, 80, -50, 24);

  /**
   * Mobs in the parade: each once with an id that gives a pumpkin and once with one that gives the
   * knife, which only zombies and skeletons wear.
   */
  private static final String[] DRESSED = {
    "zombie",
    "skeleton",
    "drowned",
    "husk",
    "stray",
    "wither_skeleton",
    "piglin",
    "enderman",
    "creeper"
  };

  @Override
  public void runTest(ClientGameTestContext context) {
    if (DemoGifsClientGameTest.recording()) {
      return;
    }
    context.runOnClient(minecraft -> SnowSettling.setWaitForTests(0));
    context.getInput().resizeWindow(1280, 720);
    context.runOnClient(CloseUpsClientGameTest::railsStayBare);
    context.runOnClient(minecraft -> minecraft.options.renderDistance().set(VIEW_DISTANCE));
    try (TestSingleplayerContext world = context.worldBuilder().create()) {
      TestServerContext server = world.getServer();
      server.runCommand("gamerule advance_time false");
      server.runCommand("gamerule spawn_mobs false");
      server.runCommand("gamemode spectator @p");
      server.runCommand("time set 6000");
      context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
      context.runOnClient(
          minecraft ->
              ShowcaseClientGameTest.showEveryFeature(
                  HolidayChoice.CHRISTMAS, true, SnowStyle.SNOWY_LEAVES));
      christmas(context, server);
      context.runOnClient(
          minecraft ->
              ShowcaseClientGameTest.showEveryFeature(
                  HolidayChoice.HALLOWEEN, true, SnowStyle.SNOWY_LEAVES));
      halloween(context, server);
      context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
    }
  }

  /** No rail model may be wrapped to take snow, whatever the tags held when it was baked. */
  private static void railsStayBare(Minecraft minecraft) {
    for (Block rail :
        List.of(Blocks.RAIL, Blocks.POWERED_RAIL, Blocks.DETECTOR_RAIL, Blocks.ACTIVATOR_RAIL)) {
      String model = model(minecraft, rail.defaultBlockState()).getClass().getSimpleName();
      if (model.startsWith("Snowy")) {
        throw new AssertionError(rail + " takes snow: " + model);
      }
    }
  }

  private static BlockStateModel model(Minecraft minecraft, BlockState state) {
    return minecraft.getModelManager().getBlockStateModelSet().get(state);
  }

  private static void christmas(ClientGameTestContext context, TestServerContext server) {
    ShowcaseClientGameTest.shot(context, server, FAR_VIEW, "closeup_far_christmas", FAR_SETTLE);
    server.runCommand("tp @p 0 -58 0 0 25");
    context.waitTicks(LONG_SETTLE);
    server.runCommand("fill -4 -60 4 4 -60 4 rail[shape=east_west]");
    server.runCommand("fill -4 -60 6 4 -60 6 powered_rail[shape=east_west]");
    ShowcaseClientGameTest.shot(context, server, "tp @p 0 -58 0 0 35", "closeup_rails", SETTLE);

    // Windows: a block one, a pane one and stained panes, seen close, askew and from afar.
    server.runCommand("fill 10 -60 6 13 -58 6 glass");
    server.runCommand("fill 15 -60 6 18 -58 6 glass_pane[east=true,west=true]");
    server.runCommand("fill 20 -60 6 22 -58 6 blue_stained_glass_pane[east=true,west=true]");
    server.runCommand("fill 24 -60 6 26 -58 8 light_blue_stained_glass");
    ShowcaseClientGameTest.shot(context, server, "tp @p 14 -59 2 0 0", "closeup_glass", SETTLE);
    ShowcaseClientGameTest.shot(
        context, server, "tp @p 9 -59 4.8 -75 0", "closeup_glass_askew", SETTLE);
    ShowcaseClientGameTest.shot(
        context, server, "tp @p 24 -58 2 0 15", "closeup_glass_stained", SETTLE);
    ShowcaseClientGameTest.shot(
        context, server, "tp @p 18 -58 -34 0 0", "closeup_glass_far", SETTLE);

    // A fence first alone in its row, then joined from the sides, then with things beside it.
    server.runCommand("tp @p 34 -57 1 0 35");
    context.waitTicks(SETTLE);
    server.runCommand("fill 31 -60 6 37 -60 6 oak_fence");
    context.waitTicks(SETTLE);
    context.takeScreenshot("closeup_fences_row");
    ShowcaseClientGameTest.setBlock(server, 33, -60, 5, "oak_fence");
    server.runCommand("fill 35 -60 5 35 -60 7 oak_fence");
    ShowcaseClientGameTest.setBlock(server, 31, -60, 7, "oak_fence");
    ShowcaseClientGameTest.setBlock(server, 32, -60, 5, "short_grass");
    ShowcaseClientGameTest.setBlock(server, 37, -60, 5, "torch");
    // setblock tells the neighbours, so the row's fences grow their arms like when played.
    context.waitTicks(SETTLE);
    context.takeScreenshot("closeup_fences_joined");

    server.runCommand("tp @p 45.5 -58 2 0 30");
    context.waitTicks(SETTLE);
    server.runCommand("fill 43 -60 5 48 -60 5 oak_fence");
    ShowcaseClientGameTest.setBlock(server, 45, -60, 5, "oak_fence_gate[facing=south]");
    context.waitTicks(SETTLE);
    context.takeScreenshot("closeup_gate_closed");
    context.runOnClient(CloseUpsClientGameTest::swingingGateKeepsItsSnow);
    ShowcaseClientGameTest.setBlock(server, 45, -60, 5, "oak_fence_gate[facing=south,open=true]");
    context.waitTicks(MID_SWING);
    context.takeScreenshot("closeup_gate_opening");
    context.waitTicks(SETTLE);
    context.takeScreenshot("closeup_gate_open");
  }

  /** What an animation mod gets for the gate: with snow during its change, vanilla's otherwise. */
  private static void swingingGateKeepsItsSnow(Minecraft minecraft) {
    BlockPos pos = new BlockPos(45, -60, 5);
    BlockState gate = minecraft.level.getBlockState(pos);
    if (!(gate.getBlock() instanceof FenceGateBlock)) {
      throw new AssertionError("No gate at " + pos);
    }
    int bare = firstPartQuads(model(minecraft, gate));
    SnowyTopModel.gateChanging(minecraft.level, pos, gate);
    int snowy = firstPartQuads(model(minecraft, gate));
    SnowyTopModel.gateChanged();
    if (snowy <= bare || firstPartQuads(model(minecraft, gate)) != bare) {
      throw new AssertionError("Gate quads: bare " + bare + ", swinging " + snowy);
    }
  }

  private static int firstPartQuads(BlockStateModel model) {
    List<BlockStateModelPart> parts = new ArrayList<>();
    model.collectParts(RandomSource.create(1L), parts);
    BlockStateModelPart first = parts.getFirst();
    int quads = first.getQuads(null).size();
    for (Direction side : Direction.values()) {
      quads += first.getQuads(side).size();
    }
    return quads;
  }

  private static void halloween(ClientGameTestContext context, TestServerContext server) {
    ShowcaseClientGameTest.shot(context, server, FAR_VIEW, "closeup_far_halloween", FAR_SETTLE);
    ShowcaseClientGameTest.shot(
        context, server, "tp @p 34 -58.6 2.5 0 15", "closeup_webs_joined", LONG_SETTLE);
    server.runCommand("fill 31 -60 5 37 -60 7 air");
    server.runCommand("fill 28 -60 6 40 -60 6 dark_oak_fence");
    ShowcaseClientGameTest.shot(
        context, server, "tp @p 34 -59.2 3 0 12", "closeup_webs", LONG_SETTLE);

    // Late enough that zombies and skeletons do not burn, with light left to see them.
    server.runCommand("time set 12800");
    server.runCommand("tp @p 56 -58 -4 0 8");
    context.waitTicks(LONG_SETTLE);
    int pumpkin = hashOf(MobCostumes.PUMPKIN);
    int knife = hashOf(MobCostumes.KNIFE);
    for (int index = 0; index < DRESSED.length; index++) {
      double x = 42.5 + index * 3;
      summonDressed(server, DRESSED[index], x, 5.5, pumpkin, index);
      summonDressed(server, DRESSED[index], x, 10.5, knife, index + DRESSED.length);
    }
    ShowcaseClientGameTest.summon(server, "iron_golem", 72.5, 5.5, "");
    ShowcaseClientGameTest.summon(
        server, "villager", 76.5, 5.5, ShowcaseClientGameTest.villager("nitwit", "plains"));
    ShowcaseClientGameTest.summon(
        server, "villager", 78.5, 5.5, ShowcaseClientGameTest.villager("cartographer", "plains"));
    context.waitTicks(SETTLE);
    context.runOnClient(minecraft -> ShowcaseClientGameTest.faceNorth(minecraft, MOBS));
    for (int group = 0; group < 3; group++) {
      double x = 45.5 + group * 9;
      ShowcaseClientGameTest.shot(
          context, server, "tp @p " + x + " -59 0.5 0 5", "closeup_pumpkins_" + group, SETTLE);
      ShowcaseClientGameTest.shot(
          context, server, "tp @p " + x + " -59 6.7 0 5", "closeup_knives_" + group, SETTLE);
    }
    ShowcaseClientGameTest.shot(
        context, server, "tp @p 72.5 -58.7 2.6 0 0", "closeup_golem", SETTLE);
    ShowcaseClientGameTest.shot(
        context, server, "tp @p 69.8 -58.7 3.6 -55 0", "closeup_golem_side", SETTLE);
    ShowcaseClientGameTest.shot(
        context, server, "tp @p 77.5 -59.7 3.2 0 0", "closeup_cat_pirate", SETTLE);

    server.runCommand("time set 18000");
    server.runCommand("tp @p 0 -60 -20 180 -10");
    context.waitTicks(LONG_SETTLE);
    context.runOnClient(
        minecraft -> {
          if (!HalloweenNight.sendSpirit(minecraft, minecraft.level, minecraft.player)) {
            throw new AssertionError("No spot for a spirit in an open field");
          }
        });
    context.waitTicks(SETTLE + 10);
    context.takeScreenshot("closeup_spirit");
    context.waitTicks(260);
    context.runOnClient(
        minecraft -> HalloweenNight.sendFlockPast(minecraft, minecraft.level, minecraft.player));
    for (int shot = 1; shot <= 6; shot++) {
      context.waitTicks(SETTLE);
      context.takeScreenshot("closeup_flock_" + shot);
    }
    context.waitTicks(LONG_SETTLE);
    context.runOnClient(
        minecraft -> HalloweenNight.sendLooseBats(minecraft, minecraft.level, minecraft.player));
    context.waitTicks(SETTLE * 3 + 20);
    context.takeScreenshot("closeup_loose_bats");
  }

  /** The smallest id hash whose mob wears {@code costume}. */
  private static int hashOf(MobCostumes costume) {
    int hash = 0;
    while (MobCostumes.of(hash, true) != costume) {
      hash++;
    }
    return hash;
  }

  /** A mob whose unique id hashes to {@code hash} ({@code UUID#hashCode}: all four ints xored). */
  private static void summonDressed(
      TestServerContext server, String type, double x, double z, int hash, int number) {
    ShowcaseClientGameTest.summon(
        server,
        type,
        x,
        z,
        ",PersistenceRequired:1b,IsImmuneToZombification:1b,UUID:[I;"
            + (number + 1)
            + ","
            + (number + 1)
            + ",0,"
            + hash
            + "]");
  }
}
