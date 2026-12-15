package com.einsteinmods.festiveseasons.client.mixin;

import com.einsteinmods.festiveseasons.client.chest.FestiveChests;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Christmas chests all season, in several wrappings. Vanilla shows its Christmas chest only on
 * 24-26 December ({@code ChestRenderer#xmasTextures} → {@code SpecialDates#isExtendedChristmas}),
 * read once when the renderer is built; the flag passed to {@code getChestMaterial} is widened here
 * so the setting applies at once. Copper and ender chests are decided before that flag and stay
 * vanilla.
 */
@Mixin(ChestRenderer.class)
abstract class ChestRendererMixin {
  @ModifyArg(
      method = "extractRenderState",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/renderer/blockentity/ChestRenderer;getChestMaterial(Lnet/minecraft/world/level/block/entity/BlockEntity;Z)Lnet/minecraft/client/renderer/blockentity/state/ChestRenderState$ChestMaterialType;"),
      index = 1)
  private boolean festiveseasons$festiveChests(boolean vanillaChristmas) {
    return FestiveChests.festive(vanillaChristmas);
  }

  @WrapOperation(
      method =
          "submit(Lnet/minecraft/client/renderer/blockentity/state/ChestRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/renderer/Sheets;chooseSprite(Lnet/minecraft/client/renderer/blockentity/state/ChestRenderState$ChestMaterialType;Lnet/minecraft/world/level/block/state/properties/ChestType;)Lnet/minecraft/client/resources/model/sprite/SpriteId;"))
  private SpriteId festiveseasons$wrapping(
      ChestRenderState.ChestMaterialType material,
      ChestType type,
      Operation<SpriteId> original,
      ChestRenderState state) {
    return FestiveChests.sprite(material, type, state);
  }
}
