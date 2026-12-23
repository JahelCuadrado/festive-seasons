package com.einsteinmods.festiveseasons.client.compat;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.client.model.SnowyDimension;
import com.einsteinmods.festiveseasons.client.model.SnowySpriteSource;
import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.block.IDhApiBlockStateWrapper;
import com.seibel.distanthorizons.api.interfaces.render.IDhApiRenderProxy;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBlockColorOverrideEvent;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBlockStateWrapperCreatedEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiEventParam;
import java.util.Set;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Snow on Distant Horizons' far terrain, so the snow does not stop where the game's own chunks end.
 * Distant Horizons draws each far block in one colour, sides included, so a white rock turns a
 * whole mountain white. Only ground ({@link #GROUND}) and leaves are blended towards snow, and only
 * up to {@link #MAX_SHARE} of today's cover ({@link SnowySpriteSource#coverage}), so far terrain
 * looks snowy but keeps its relief (user's choice, 2026-12-21, after all-white far terrain looked
 * wrong). Rock, sand, water and the rest keep their colour.
 *
 * <p>Distant Horizons only fires {@code DhApiBlockColorOverrideEvent} for block states that opted
 * in when their wrapper was made ({@code allowApiColorOverride}, false by default; checked in its
 * {@code ClientBlockStateColorCache#getColor} and {@code BlockStateWrapper}, 3.3.4): {@link OptIn}
 * opts in only the ground and leaf states, once per state. Without it this class never ran.
 *
 * <p>Uses Distant Horizons' own API ({@code DhApiBlockColorOverrideEvent}); this class is only
 * loaded when that mod is present. Cost: a few integer operations per block colour Distant Horizons
 * works out, on its own worker threads while it builds far terrain, never per frame. It keeps the
 * colours of terrain it already built, so when the amount of snow changes (Halloween after
 * Christmas, a setting) {@link #refresh} has it build them again; per tick that is one comparison.
 */
public final class DistantSnow extends DhApiBlockColorOverrideEvent {
  /** Snow colour far away: the middle of the near snow's tones ({@code SnowyLeafColour}). */
  private static final int SNOW_RED = 0xEE;

  private static final int SNOW_GREEN = 0xF4;
  private static final int SNOW_BLUE = 0xF8;

  /** Share of the near snow's white the far terrain reaches at full cover. */
  private static final float MAX_SHARE = 0.6F;

  /** Ground blocks that turn white far away, besides leaves. */
  private static final Set<Block> GROUND =
      Set.of(
          Blocks.GRASS_BLOCK,
          Blocks.PODZOL,
          Blocks.MYCELIUM,
          Blocks.DIRT,
          Blocks.COARSE_DIRT,
          Blocks.ROOTED_DIRT,
          Blocks.DIRT_PATH,
          Blocks.MOSS_BLOCK);

  /** Snow share the far terrain was last coloured with; -1 before the first tick. */
  private static float shown = -1.0F;

  private DistantSnow() {}

  /** Client tick: rebuilds the far terrain when the amount of snow is no longer the one drawn. */
  public static void refresh() {
    float share = share();
    if (share == shown) {
      return;
    }
    boolean first = shown < 0.0F;
    shown = share;
    IDhApiRenderProxy renderer = DhApi.Delayed.renderProxy;
    if (!first && renderer != null) {
      renderer.clearRenderDataCache();
    }
  }

  /** How far today's far terrain goes towards snow, 0..1. */
  private static float share() {
    return FestiveSeasonsState.look().snowyRoofs()
        ? SnowySpriteSource.coverage() * MAX_SHARE
        : 0.0F;
  }

  /** Hooks into Distant Horizons. Call once at client start, only if it is loaded. */
  public static void register() {
    DhApi.events.bind(DhApiBlockStateWrapperCreatedEvent.class, new OptIn());
    DhApi.events.bind(DhApiBlockColorOverrideEvent.class, new DistantSnow());
  }

  /** Asks Distant Horizons to fire the colour event for ground and leaf states only. */
  private static final class OptIn extends DhApiBlockStateWrapperCreatedEvent {
    @Override
    public void blockStateWrapperCreated(DhApiEventParam<EventParam> event) {
      IDhApiBlockStateWrapper wrapper = event.value.getBlockStateWrapper();
      if (wrapper.getWrappedMcObject() instanceof BlockState state
          && (GROUND.contains(state.getBlock()) || state.is(BlockTags.LEAVES))) {
        event.value.setAllowApiColorOverride(true);
      }
    }
  }

  @Override
  public void onBlockColorOverridden(DhApiEventParam<EventParam> event) {
    EventParam block = event.value;
    if (!FestiveSeasonsState.look().snowyRoofs()
        || !(block.getLevelWrapper().getWrappedMcObject() instanceof Level level)
        || !SnowyDimension.is(level.dimensionType())) {
      return;
    }
    float cover = share();
    block.setColor(
        block.getAlpha(),
        blend(block.getRed(), SNOW_RED, cover),
        blend(block.getGreen(), SNOW_GREEN, cover),
        blend(block.getBlue(), SNOW_BLUE, cover));
  }

  private static int blend(int from, int to, float amount) {
    return Math.round(from + (to - from) * amount);
  }
}
