package com.einsteinmods.festiveseasons.client.entity;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.SheepRenderState;
import net.minecraft.client.renderer.entity.state.VillagerDataHolderRenderState;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.DyeColor;

/**
 * The "Christmas sweaters" look: knitted sweaters drawn by {@code tools/make_textures.py} on
 * vanilla UVs. White sheep get theirs in place of the wool texture ({@code SheepWoolLayerMixin}),
 * villagers with a profession in place of their profession clothes ({@code
 * VillagerProfessionLayerMixin}; one sweater per profession, in its outfit's colours with its
 * symbol), unemployed villagers over their biome clothes ({@link VillagerSweaterLayer}), creepers
 * over the body ({@link CreeperSweaterLayer}).
 */
public final class ChristmasSweaters {
  /** {@code SheepFurModel} UVs, {@code sheep_sweater()}. */
  public static final Identifier SHEEP = FestiveSeasons.id("textures/entity/sweater/sheep.png");

  /**
   * {@code VillagerModel} UVs, {@code villager_sweater()}: the red sweater of unemployed villagers,
   * nitwits and professions added by other mods.
   */
  static final Identifier VILLAGER = FestiveSeasons.id("textures/entity/sweater/villager.png");

  /** {@code CreeperModel} UVs, {@code creeper_sweater()}. */
  static final Identifier CREEPER = FestiveSeasons.id("textures/entity/sweater/creeper.png");

  /**
   * Submit order of the unemployed villager's sweater: after the biome clothes ({@code
   * VillagerProfessionLayer} order 1), in the slot of the profession clothes it has none of.
   */
  static final int VILLAGER_ORDER = 2;

  /**
   * Vanilla professions with a sweater of their own ({@code profession_sweater()}), looked up by
   * the interned registry key: an identity map, filled once, read without allocation.
   */
  private static final Map<ResourceKey<VillagerProfession>, Identifier> PROFESSION_SWEATERS =
      professionSweaters(
          List.of(
              VillagerProfession.ARMORER,
              VillagerProfession.BUTCHER,
              VillagerProfession.CARTOGRAPHER,
              VillagerProfession.CLERIC,
              VillagerProfession.FARMER,
              VillagerProfession.FISHERMAN,
              VillagerProfession.FLETCHER,
              VillagerProfession.LEATHERWORKER,
              VillagerProfession.LIBRARIAN,
              VillagerProfession.MASON,
              VillagerProfession.SHEPHERD,
              VillagerProfession.TOOLSMITH,
              VillagerProfession.WEAPONSMITH));

  private ChristmasSweaters() {}

  private static Map<ResourceKey<VillagerProfession>, Identifier> professionSweaters(
      List<ResourceKey<VillagerProfession>> professions) {
    Map<ResourceKey<VillagerProfession>, Identifier> sweaters = new IdentityHashMap<>();
    for (ResourceKey<VillagerProfession> profession : professions) {
      sweaters.put(
          profession,
          FestiveSeasons.id(
              "textures/entity/sweater/villager/" + profession.identifier().getPath() + ".png"));
    }
    return sweaters;
  }

  /**
   * True for an adult sheep with undyed (white) wool, not the rainbow "jeb_" sheep: its wool is
   * drawn as the sweater. Sheared sheep draw no wool at all, so they stay vanilla.
   */
  public static boolean dressesSheep(SheepRenderState state) {
    return state.woolColor == DyeColor.WHITE
        && !state.isJebSheep
        && !state.isBaby
        && FestiveSeasonsState.look().christmasSweaters();
  }

  /** True for an adult villager (not a zombie villager or the wandering trader). */
  public static boolean dressesVillager(LivingEntityRenderState state) {
    return state.entityType == EntityTypes.VILLAGER
        && !state.isBaby
        && FestiveSeasonsState.look().christmasSweaters();
  }

  /**
   * The sweater drawn in place of the profession clothes of {@code state}: its profession's own, or
   * the red one for nitwits and professions added by other mods. Allocation-free.
   */
  public static Identifier professionSweater(LivingEntityRenderState state) {
    Identifier sweater =
        state instanceof VillagerDataHolderRenderState holder
            ? PROFESSION_SWEATERS.get(professionKey(holder.getVillagerData()))
            : null;
    return sweater != null ? sweater : VILLAGER;
  }

  /** True when the villager has no profession: it has no clothes for a sweater to replace. */
  static boolean isUnemployed(VillagerDataHolderRenderState state) {
    VillagerData data = state.getVillagerData();
    return data != null && data.profession().is(VillagerProfession.NONE);
  }

  private static ResourceKey<VillagerProfession> professionKey(VillagerData data) {
    return data != null && data.profession() instanceof Holder.Reference<VillagerProfession> key
        ? key.key()
        : null;
  }
}
