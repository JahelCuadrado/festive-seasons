package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBakedItemModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The item model of a cookie, pumpkin pie, cake or poppy, drawn as its festive version while the
 * setting is on (one wrapper per version: a cookie has a Christmas and a Halloween one). One
 * volatile read per update of these items only; the delegate adds its own identity to the render
 * state, so cached GUI icons follow the switch at once.
 */
final class FestiveItemModel extends WrapperBakedItemModel {
  private final ItemModel festive;
  private final FestiveSwap swap;

  FestiveItemModel(ItemModel vanilla, ItemModel festive, FestiveSwap swap) {
    super(vanilla);
    this.festive = festive;
    this.swap = swap;
  }

  @Override
  public void update(
      ItemStackRenderState state,
      ItemStack stack,
      ItemModelResolver resolver,
      ItemDisplayContext displayContext,
      @Nullable ClientLevel level,
      @Nullable ItemOwner itemOwner,
      int seed) {
    ItemModel current = swap.shows(FestiveSeasonsState.look()) ? festive : wrapped;
    current.update(state, stack, resolver, displayContext, level, itemOwner, seed);
  }
}
