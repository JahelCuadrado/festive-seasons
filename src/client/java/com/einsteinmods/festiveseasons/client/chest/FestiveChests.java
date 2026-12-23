package com.einsteinmods.festiveseasons.client.chest;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.core.ChestVariants;
import java.util.List;
import net.minecraft.client.renderer.MultiblockChestResources;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.ChestType;

/**
 * Christmas chests in several wrappings (vanilla's own Christmas chest plus the mod's) and
 * Halloween's coffin. Each Christmas chest picks one from its position; both halves of a double
 * chest pick from the same pair, so they always match. Called once per chest per frame from {@code
 * ChestRenderer#submit}: two packed-long offsets and one hash, no allocation.
 */
public final class FestiveChests {
  private static final List<MultiblockChestResources<SpriteId>> WRAPPINGS =
      List.of(
          Sheets.CHEST_CHRISTMAS,
          wrapping("festive_green"),
          wrapping("festive_blue"),
          wrapping("festive_red"),
          wrapping("festive_gold"),
          wrapping("festive_purple"),
          wrapping("festive_snow"),
          wrapping("festive_pink"),
          wrapping("festive_teal"),
          wrapping("festive_silver"),
          wrapping("festive_orange"),
          wrapping("festive_navy"),
          wrapping("festive_lime"));

  private static final MultiblockChestResources<SpriteId> COFFIN = wrapping("halloween_coffin");

  private FestiveChests() {}

  /** True when chests should use their Christmas look ({@code ChestRenderer#xmasTextures}). */
  public static boolean festive(boolean vanillaChristmas) {
    return vanillaChristmas || FestiveSeasonsState.look().festiveChests();
  }

  /**
   * The sprite for a chest: a festive wrapping for Christmas chests, a coffin for plain ones at
   * Halloween, vanilla's otherwise. Trapped chests keep their own look, to be told apart.
   */
  public static SpriteId sprite(
      ChestRenderState.ChestMaterialType material, ChestType type, ChestRenderState state) {
    if (material == ChestRenderState.ChestMaterialType.REGULAR
        && FestiveSeasonsState.look().halloween().coffinChests()) {
      return COFFIN.select(type);
    }
    if (material != ChestRenderState.ChestMaterialType.CHRISTMAS
        || !FestiveSeasonsState.look().festiveChests()) {
      return Sheets.chooseSprite(material, type);
    }
    long position = state.blockPos.asLong();
    long partner = position;
    if (type != ChestType.SINGLE) {
      Direction connected =
          type == ChestType.LEFT ? state.facing.getClockWise() : state.facing.getCounterClockWise();
      partner = BlockPos.offset(position, connected);
    }
    return WRAPPINGS.get(ChestVariants.pick(position, partner, WRAPPINGS.size())).select(type);
  }

  private static MultiblockChestResources<SpriteId> wrapping(String name) {
    return new MultiblockChestResources<>(
        sprite(name), sprite(name + "_left"), sprite(name + "_right"));
  }

  private static SpriteId sprite(String name) {
    return new SpriteId(Sheets.CHEST_SHEET, FestiveSeasons.id("entity/chest/" + name));
  }
}
