package com.einsteinmods.festiveseasons.client.entity;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import net.minecraft.client.renderer.entity.state.LlamaRenderState;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;

/**
 * Halloween's counterpart of {@link SantaTrader}: the wandering trader as the Grim Reaper and his
 * llamas in black suits and torn blankets, all with their own faces. Only textures and two pieces
 * ({@link CostumePieceLayer}) change; trades and AI stay vanilla. The textures are drawn by {@code
 * reaper_*()} in make_textures.py.
 */
public final class ReaperTrader {
  public static final Identifier SKIN = FestiveSeasons.id("textures/entity/reaper/trader.png");
  public static final Identifier LLAMA = FestiveSeasons.id("textures/entity/reaper/llama.png");

  /** Client equipment asset {@code assets/festiveseasons/equipment/reaper_blanket.json}. */
  public static final ResourceKey<EquipmentAsset> BLANKET =
      ResourceKey.create(EquipmentAssets.ROOT_ID, FestiveSeasons.id("reaper_blanket"));

  private ReaperTrader() {}

  /** True while the wandering trader is drawn as the reaper. */
  public static boolean dressesTrader() {
    return FestiveSeasonsState.look().halloween().reaperTrader();
  }

  /** True for a wandering trader drawn as the reaper (villagers share his model and state). */
  public static boolean isReaper(VillagerRenderState state) {
    return state.entityType == EntityTypes.WANDERING_TRADER && dressesTrader();
  }

  /** True for an adult trader llama in the reaper's train (babies use other UVs). */
  public static boolean isDressed(LlamaRenderState state) {
    return state.isTraderLlama && !state.isBaby && dressesTrader();
  }
}
