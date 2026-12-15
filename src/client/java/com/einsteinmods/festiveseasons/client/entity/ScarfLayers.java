package com.einsteinmods.festiveseasons.client.entity;

import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.minecraft.client.model.animal.equine.HorseModel;
import net.minecraft.client.renderer.entity.CatRenderer;
import net.minecraft.client.renderer.entity.CreeperRenderer;
import net.minecraft.client.renderer.entity.DonkeyRenderer;
import net.minecraft.client.renderer.entity.GoatRenderer;
import net.minecraft.client.renderer.entity.HorseRenderer;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.IronGolemRenderer;
import net.minecraft.client.renderer.entity.LlamaRenderer;
import net.minecraft.client.renderer.entity.SnowGolemRenderer;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.client.renderer.entity.WanderingTraderRenderer;
import net.minecraft.client.renderer.entity.WolfRenderer;
import net.minecraft.client.renderer.entity.ZombieVillagerRenderer;
import net.minecraft.client.renderer.entity.state.EquineRenderState;
import net.minecraft.world.entity.EntityTypes;

/**
 * Adds the Christmas clothes layers when the renderers are built: scarves on iron golems, wolves
 * and cats, the snowman look on snow golems, Santa hats on villagers, zombie villagers, wandering
 * traders, zombies and skeletons, sweaters on villagers and creepers, antlers on the trader's
 * llamas and on goats, bells on horses, donkeys and mules. (Sheep sweaters are a texture swap in
 * {@code SheepWoolLayerMixin}.)
 */
public final class ScarfLayers {
  /** Submit order: after vanilla's collar layers (order 1), so the scarf covers the collar. */
  static final int ORDER = 2;

  /** Colour multiplier that keeps the texture's own colours. */
  static final int UNTINTED = -1;

  private ScarfLayers() {}

  public static void register() {
    LivingEntityRenderLayerRegistrationCallback.EVENT.register(
        (entityType, renderer, helper, context) -> {
          if (renderer instanceof IronGolemRenderer golem) {
            helper.register(new GolemScarfLayer(golem));
          } else if (renderer instanceof WolfRenderer wolf) {
            helper.register(new WolfScarfLayer(wolf));
          } else if (renderer instanceof CatRenderer cat) {
            helper.register(new CatScarfLayer(cat, context.getModelSet()));
          } else if (renderer instanceof SnowGolemRenderer snowGolem) {
            helper.register(new SnowGolemDressLayer(snowGolem::getModel));
          } else if (renderer instanceof VillagerRenderer villager) {
            helper.register(new VillagerSweaterLayer(villager));
            helper.register(SantaHatLayer.onVillagerHead(villager));
          } else if (renderer instanceof ZombieVillagerRenderer zombieVillager) {
            helper.register(SantaHatLayer.onVillagerHead(zombieVillager));
          } else if (renderer instanceof WanderingTraderRenderer trader) {
            helper.register(SantaHatLayer.onVillagerHead(trader));
          } else if (entityType == EntityTypes.TRADER_LLAMA
              && renderer instanceof LlamaRenderer traderLlama) {
            helper.register(new ReindeerLayer(traderLlama));
          } else if (renderer instanceof GoatRenderer goat) {
            helper.register(new GoatReindeerLayer(goat));
          } else if (renderer instanceof CreeperRenderer creeper) {
            helper.register(new CreeperSweaterLayer(creeper));
          } else if (renderer instanceof HorseRenderer horse) {
            // HorseModel animates EquineRenderState, so the layer is typed on that (see the snow
            // golem): Fabric only takes a layer whose state type is the model's own.
            helper.register(new HorseBellsLayer<EquineRenderState, HorseModel>(horse::getModel));
          } else if (renderer instanceof DonkeyRenderer<?> donkey) {
            helper.register(new HorseBellsLayer<>(donkey));
          } else if (SantaHatLayer.isHattedMonster(entityType)
              && renderer instanceof HumanoidMobRenderer<?, ?, ?> monster) {
            helper.register(SantaHatLayer.onHumanoidHead(monster));
          }
        });
  }
}
