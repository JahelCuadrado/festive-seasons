package com.einsteinmods.festiveseasons.client.entity;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import net.minecraft.client.renderer.entity.state.LlamaRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;

/**
 * The "Santa and reindeer" look: the wandering trader's Santa Claus skin, his llamas' reindeer skin
 * and the harness that replaces their blue trader carpet. Only textures change; the entities, their
 * trades and their AI stay vanilla.
 */
public final class SantaTrader {
  /** Drawn on {@code VillagerModel}'s UVs by {@code santa_trader()} in make_textures.py. */
  public static final Identifier SKIN = FestiveSeasons.id("textures/entity/santa/santa_trader.png");

  /** Drawn on {@code LlamaModel}'s UVs by {@code reindeer()} in make_textures.py. */
  public static final Identifier REINDEER = FestiveSeasons.id("textures/entity/santa/reindeer.png");

  /**
   * Client equipment asset {@code assets/festiveseasons/equipment/reindeer_harness.json}, drawn on
   * the llama decor model in place of vanilla's {@code trader_llama} carpet.
   */
  public static final ResourceKey<EquipmentAsset> HARNESS =
      ResourceKey.create(EquipmentAssets.ROOT_ID, FestiveSeasons.id("reindeer_harness"));

  private SantaTrader() {}

  /** True while the wandering trader is drawn as Santa Claus. */
  public static boolean dressesTrader() {
    return FestiveSeasonsState.look().santaTrader();
  }

  /** True for an adult trader llama drawn as a reindeer (babies use other UVs). */
  public static boolean isReindeer(LlamaRenderState state) {
    return state.isTraderLlama && !state.isBaby && FestiveSeasonsState.look().santaTrader();
  }
}
