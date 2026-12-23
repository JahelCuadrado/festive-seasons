package com.einsteinmods.festiveseasons.client.mixin;

import com.einsteinmods.festiveseasons.client.entity.ChristmasSweaters;
import com.einsteinmods.festiveseasons.client.entity.Costume;
import com.einsteinmods.festiveseasons.client.entity.HalloweenCostumes;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Villagers wear their profession's Christmas sweater: {@code VillagerProfessionLayer#submit} draws
 * the biome clothes, then the profession clothes ({@code renderColoredCutoutModel(model, profession
 * texture, ..., -1, 2)}, the second call) and the level badge (third call). For an adult villager
 * wearing a sweater ({@link ChristmasSweaters#dressesVillager}) the second call gets the sweater
 * texture of that profession instead; the badge, the biome clothes, the order and the hat metadata
 * stay vanilla. At Halloween the same call gets the profession's costume instead ({@link
 * HalloweenCostumes#costumeOf}); the two looks never show together. Zombie villagers and babies are
 * untouched. Allocation-free.
 */
@Mixin(VillagerProfessionLayer.class)
abstract class VillagerProfessionLayerMixin {
  @ModifyArg(
      method =
          "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;FF)V",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/renderer/entity/layers/VillagerProfessionLayer;renderColoredCutoutModel(Lnet/minecraft/client/model/Model;Lnet/minecraft/resources/Identifier;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;II)V",
              ordinal = 1),
      index = 1)
  private Identifier festiveseasons$professionSweater(
      Model<?> model,
      Identifier texture,
      PoseStack poseStack,
      SubmitNodeCollector submitNodeCollector,
      int lightCoords,
      LivingEntityRenderState state,
      int color,
      int order) {
    if (ChristmasSweaters.dressesVillager(state)) {
      return ChristmasSweaters.professionSweater(state);
    }
    Costume costume = HalloweenCostumes.costumeOf(state);
    return costume != null ? costume.clothes() : texture;
  }
}
