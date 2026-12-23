package com.einsteinmods.festiveseasons.client.mixin;

import com.einsteinmods.festiveseasons.client.entity.ReaperTrader;
import com.einsteinmods.festiveseasons.client.entity.SantaTrader;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.layers.LlamaDecorLayer;
import net.minecraft.client.renderer.entity.state.LlamaRenderState;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.equipment.EquipmentAsset;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Reindeer wear a red harness with gold bells instead of the blue trader carpet: in {@code
 * LlamaDecorLayer#submit}, the branch for trader llamas without a carpet reads {@code
 * EquipmentAssets.TRADER_LLAMA}; that read is swapped for the mod's client equipment asset. A
 * carpet the llama really wears still wins (that branch comes first); babies keep {@code
 * TRADER_LLAMA_BABY}.
 */
@Mixin(LlamaDecorLayer.class)
abstract class LlamaDecorLayerMixin {
  @ModifyExpressionValue(
      method =
          "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/LlamaRenderState;FF)V",
      at =
          @At(
              value = "FIELD",
              target =
                  "Lnet/minecraft/world/item/equipment/EquipmentAssets;TRADER_LLAMA:Lnet/minecraft/resources/ResourceKey;",
              opcode = Opcodes.GETSTATIC))
  private ResourceKey<EquipmentAsset> festiveseasons$reindeerHarness(
      ResourceKey<EquipmentAsset> original, @Local(argsOnly = true) LlamaRenderState state) {
    return SantaTrader.isReindeer(state)
        ? SantaTrader.HARNESS
        : ReaperTrader.isDressed(state) ? ReaperTrader.BLANKET : original;
  }
}
