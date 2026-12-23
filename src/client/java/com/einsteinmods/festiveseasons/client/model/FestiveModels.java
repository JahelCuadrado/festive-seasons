package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.core.PumpkinFaces;
import com.mojang.math.Quadrant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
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
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Wraps the baked models of every leaves block, upper door half, glass block and pane, fence, wall,
 * stairs and single slab, snowy plant and every other block with a top ({@link SnowyFaceModel});
 * swaps the cake, poppy and potted poppy blocks and the cookie, pumpkin pie, cake and poppy items
 * for their Christmas versions; gives carved pumpkins and jack o'lanterns varied Halloween faces
 * and some fences Halloween cobwebs. Wrapping happens once per resource reload; the wrappers check
 * the current look themselves, so switching a feature only needs a chunk rebuild, not a reload.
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
  private static final List<Identifier> CARVED_PUMPKIN_FACES = pumpkinFaces("carved_pumpkin");
  private static final List<Identifier> JACK_O_LANTERN_FACES = pumpkinFaces("jack_o_lantern");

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

  private static List<Identifier> pumpkinFaces(String name) {
    return IntStream.rangeClosed(1, PumpkinFaces.OWN_FACES)
        .mapToObj(number -> FestiveSeasons.id("block/" + name + "_" + number))
        .toList();
  }

  /**
   * Bakes our faces turned like vanilla's blockstate turns its own ({@code carved_pumpkin.json}:
   * north unturned, then y 90 / 180 / 270 for east / south / west).
   */
  private static BlockStateModel pumpkin(
      BlockStateModel vanilla, BlockState state, ModelBaker baker, List<Identifier> faces) {
    Direction facing = state.getValue(CarvedPumpkinBlock.FACING);
    Quadrant turn =
        switch (facing) {
          case EAST -> Quadrant.R90;
          case SOUTH -> Quadrant.R180;
          case WEST -> Quadrant.R270;
          default -> Quadrant.R0;
        };
    BlockModelRotation rotation =
        BlockModelRotation.get(Quadrant.fromXYZAngles(Quadrant.R0, turn, Quadrant.R0));
    List<BlockStateModel> baked =
        faces.stream()
            .<BlockStateModel>map(
                face -> new SingleVariant(SimpleModelWrapper.bake(baker, face, rotation)))
            .toList();
    return new PumpkinFacesModel(vanilla, baked);
  }

  private static BlockStateModel wrap(
      BlockStateModel model, ModelModifier.AfterBakeBlock.Context context) {
    BlockState state = context.state();
    Block block = state.getBlock();
    if (block == Blocks.CAKE) {
      Identifier festive = YULE_LOG_BITES.get(state.getValue(CakeBlock.BITES));
      return swapped(model, context.baker(), festive, FestiveSwap.CHRISTMAS_FOOD);
    }
    // Pumpkins and glass get their own look inside and snow on top outside, like any block.
    if (block == Blocks.CARVED_PUMPKIN) {
      return snowyTop(pumpkin(model, state, context.baker(), CARVED_PUMPKIN_FACES), context);
    }
    if (block == Blocks.JACK_O_LANTERN) {
      return snowyTop(pumpkin(model, state, context.baker(), JACK_O_LANTERN_FACES), context);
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
      return snowyTop(
          FrostedGlassModel.block(model, context.baker().compute(FestiveSprites.KEY)), context);
    }
    if (FrostedGlassModel.isGlassPane(block)) {
      return FrostedGlassModel.pane(model, state, context.baker().compute(FestiveSprites.KEY));
    }
    if (block instanceof FenceBlock) {
      // Cobweb and garland inside, snow outside: the snow reads the top surface through them.
      FestiveSprites sprites = context.baker().compute(FestiveSprites.KEY);
      BlockStateModel webbed = FenceCobwebModel.wrap(model, state, sprites);
      return SnowyTopModel.wrap(GarlandModel.wrap(webbed, state, sprites), sprites);
    }
    if (block instanceof StairBlock) {
      // Garland inside, snow outside: the snow reads the top surface through the garland wrapper.
      FestiveSprites sprites = context.baker().compute(FestiveSprites.KEY);
      BlockStateModel hung = PaperGarlandModel.wrap(model, state, sprites);
      return SnowyTopModel.wrap(GarlandModel.wrap(hung, state, sprites), sprites);
    }
    if (SnowyPlantModel.paints(state)) {
      return SnowyPlantModel.wrap(model, context.baker().compute(FestiveSprites.KEY));
    }
    if (block instanceof FenceGateBlock) {
      Direction.Axis across = state.getValue(FenceGateBlock.FACING).getClockWise().getAxis();
      return SnowyTopModel.wrapGate(model, context.baker().compute(FestiveSprites.KEY), across);
    }
    if (block instanceof WallBlock
        || (block instanceof SlabBlock && state.getValue(SlabBlock.TYPE) != SlabType.DOUBLE)) {
      return SnowyTopModel.wrap(model, context.baker().compute(FestiveSprites.KEY));
    }
    // Any other block with a top: snow on it where the sky (or only trees) is above.
    return snowyTop(model, context);
  }

  private static BlockStateModel snowyTop(
      BlockStateModel model, ModelModifier.AfterBakeBlock.Context context) {
    return SnowyFaceModel.wrap(model, context.state(), context.baker().compute(FestiveSprites.KEY));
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
      CARVED_PUMPKIN_FACES.forEach(resolver::markDependency);
      JACK_O_LANTERN_FACES.forEach(resolver::markDependency);
      ITEM_SWAPS.values().forEach(swap -> resolver.markDependency(swap.model()));
    }

    @Override
    public Unit bake(ModelBaker baker) {
      return Unit.INSTANCE;
    }
  }
}
