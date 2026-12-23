package com.einsteinmods.festiveseasons.client.mixin;

import com.einsteinmods.festiveseasons.client.model.SnowRoofs;
import com.einsteinmods.festiveseasons.client.model.SnowSettling;
import com.einsteinmods.festiveseasons.client.model.SnowyTopModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tells {@link SnowSettling}, {@link SnowRoofs} and {@link SnowyTopModel} about each block change:
 * {@code ClientLevel#setBlocksDirty} is called by {@code Level#setBlock} once the chunk and its
 * heightmaps hold the new block, and {@code sendBlockUpdated} right after it. The handlers never
 * read {@code ci} (no allocation).
 */
@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
  @Inject(method = "setBlocksDirty", at = @At("TAIL"))
  private void festiveseasons$snowUnderRoof(
      BlockPos pos, BlockState oldState, BlockState newState, CallbackInfo ci) {
    SnowSettling.blockChanged((ClientLevel) (Object) this, pos, oldState, newState);
    SnowRoofs.blockChanged((ClientLevel) (Object) this, pos, oldState, newState);
    SnowyTopModel.gateChanging((ClientLevel) (Object) this, pos, newState);
  }

  @Inject(method = "sendBlockUpdated", at = @At("RETURN"))
  private void festiveseasons$gateChanged(
      BlockPos pos, BlockState old, BlockState current, int updateFlags, CallbackInfo ci) {
    SnowyTopModel.gateChanged();
  }
}
