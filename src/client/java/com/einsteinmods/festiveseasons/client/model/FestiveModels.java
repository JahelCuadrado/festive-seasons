package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.client.model.loading.v1.ExtraModelKey;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.fabricmc.fabric.api.client.model.loading.v1.UnbakedExtraModel;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Wraps the baked models of every leaves block, upper door half, glass block and pane, fence, wall,
 * stairs and single slab; swaps the cake, poppy and potted poppy blocks and the cookie, pumpkin
 * pie, cake and poppy items for their Christmas versions. Wrapping happens once per resource
 * reload; the wrappers check the current look themselves, so switching a feature only needs a chunk
 * rebuild, not a reload.
 */
public final class FestiveModels implements ModelLoadingPlugin {
  private static final Identifier POINSETTIA = FestiveSeasons.id("block/poinsettia");
  private static final Identifier POTTED_POINSETTIA = FestiveSeasons.id("block/potted_poinsettia");
  private static final List<Identifier> YULE_LOG_BITES =
      List.of(
          FestiveSeasons.id("block/yule_log"),
          FestiveSeasons.id("block/yule_log_slice1"),
          FestiveSeasons.id("block/yule_log_slice2"),
          FestiveSeasons.id("block/yule_log_slice3"),
          FestiveSeasons.id("block/yule_log_slice4"),
          FestiveSeasons.id("block/yule_log_slice5"),
          FestiveSeasons.id("block/yule_log_slice6"));

  /** Item id -> its Christmas item model and the setting that shows it. */
  private static final Map<Identifier, ItemSwap> ITEM_SWAPS =
      Map.of(
          Identifier.withDefaultNamespace("cookie"),
          new ItemSwap(FestiveSeasons.id("item/gingerbread_man"), FestiveSwap.CHRISTMAS_FOOD),
          Identifier.withDefaultNamespace("pumpkin_pie"),
          new ItemSwap(FestiveSeasons.id("item/christmas_pudding"), FestiveSwap.CHRISTMAS_FOOD),
          Identifier.withDefaultNamespace("cake"),
          new ItemSwap(FestiveSeasons.id("item/yule_log"), FestiveSwap.CHRISTMAS_FOOD),
          Identifier.withDefaultNamespace("poppy"),
          new ItemSwap(FestiveSeasons.id("item/poinsettia"), FestiveSwap.POINSETTIA));

  private static final ExtraModelKey<Unit> SWAPPED_MODELS =
      ExtraModelKey.create(() -> FestiveSeasons.MOD_ID + " swapped models");

  @Override
  public void initialize(Context context) {
    context.addModel(SWAPPED_MODELS, new SwappedModelDependencies());
    context.modifyBlockModelAfterBake().register(FestiveModels::wrap);
    context.modifyItemModelAfterBake().register(FestiveModels::wrapItem);
  }

  private static ItemModel wrapItem(ItemModel model, ModelModifier.AfterBakeItem.Context context) {
    ItemSwap swap = ITEM_SWAPS.get(context.itemId());
    if (swap == null) {
      return model;
    }
    ItemModel festive =
        new CuboidItemModelWrapper.Unbaked(swap.model(), Optional.empty(), List.of())
            .bake(context.bakingContext(), context.transformation());
    return new FestiveItemModel(model, festive, swap.swap());
  }

  private static BlockStateModel swapped(
      BlockStateModel vanilla, ModelBaker baker, Identifier festive, FestiveSwap swap) {
    BlockStateModel model =
        new SingleVariant(SimpleModelWrapper.bake(baker, festive, BlockModelRotation.IDENTITY));
    return new FestiveSwapModel(vanilla, model, swap);
  }

  private static BlockStateModel wrap(
      BlockStateModel model, ModelModifier.AfterBakeBlock.Context context) {
    BlockState state = context.state();
    Block block = state.getBlock();
    if (block == Blocks.CAKE) {
      Identifier festive = YULE_LOG_BITES.get(state.getValue(CakeBlock.BITES));
      return swapped(model, context.baker(), festive, FestiveSwap.CHRISTMAS_FOOD);
    }
    if (block == Blocks.POPPY) {
      return swapped(model, context.baker(), POINSETTIA, FestiveSwap.POINSETTIA);
    }
    if (block == Blocks.POTTED_POPPY) {
      return swapped(model, context.baker(), POTTED_POINSETTIA, FestiveSwap.POINSETTIA);
    }
    if (block instanceof LeavesBlock) {
      return new FestiveLeavesModel(model, state, context.baker().compute(FestiveSprites.KEY));
    }
    if (block instanceof DoorBlock && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) {
      return FestiveDoorModel.wrap(model, state, context.baker().compute(FestiveSprites.KEY));
    }
    if (FrostedGlassModel.isGlassBlock(block)) {
      return FrostedGlassModel.block(model, context.baker().compute(FestiveSprites.KEY));
    }
    if (FrostedGlassModel.isGlassPane(block)) {
      return FrostedGlassModel.pane(model, state, context.baker().compute(FestiveSprites.KEY));
    }
    if (block instanceof FenceBlock || block instanceof StairBlock) {
      // Garland inside, snow outside: the snow reads the top surface through the garland wrapper.
      FestiveSprites sprites = context.baker().compute(FestiveSprites.KEY);
      return SnowyTopModel.wrap(GarlandModel.wrap(model, state, sprites), sprites);
    }
    if (block instanceof WallBlock
        || (block instanceof SlabBlock && state.getValue(SlabBlock.TYPE) != SlabType.DOUBLE)) {
      return SnowyTopModel.wrap(model, context.baker().compute(FestiveSprites.KEY));
    }
    return model;
  }

  private record ItemSwap(Identifier model, FestiveSwap swap) {}

  /**
   * Marks the Christmas block and item models as dependencies, so the model loader resolves them;
   * the wrappers above bake them next to the vanilla models they replace.
   */
  private static final class SwappedModelDependencies implements UnbakedExtraModel<Unit> {
    @Override
    public void resolveDependencies(Resolver resolver) {
      YULE_LOG_BITES.forEach(resolver::markDependency);
      resolver.markDependency(POINSETTIA);
      resolver.markDependency(POTTED_POINSETTIA);
      ITEM_SWAPS.values().forEach(swap -> resolver.markDependency(swap.model()));
    }

    @Override
    public Unit bake(ModelBaker baker) {
      return Unit.INSTANCE;
    }
  }
}
