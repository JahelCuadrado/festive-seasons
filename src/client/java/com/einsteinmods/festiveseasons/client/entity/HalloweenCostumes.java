package com.einsteinmods.festiveseasons.client.entity;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.VillagerDataHolderRenderState;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import org.jspecify.annotations.Nullable;

/**
 * The "villager costumes" look of Halloween: adult villagers with a vanilla profession wear that
 * profession's {@link Costume}, its clothes in place of the profession clothes ({@code
 * VillagerProfessionLayerMixin}) and its pieces with volume ({@link CostumeLayer}), with vanilla's
 * hat (and, under full masks, the nose) hidden ({@code VillagerModelMixin}). Unemployed villagers,
 * babies, zombie villagers and professions added by other mods stay vanilla.
 */
public final class HalloweenCostumes {
  /** Profession -> costume, an identity map on the interned registry keys, filled once. */
  private static final Map<ResourceKey<VillagerProfession>, Costume> COSTUMES =
      new IdentityHashMap<>();

  static {
    COSTUMES.put(VillagerProfession.ARMORER, Costume.SKELETON);
    COSTUMES.put(VillagerProfession.BUTCHER, Costume.VAMPIRE);
    COSTUMES.put(VillagerProfession.CARTOGRAPHER, Costume.PIRATE);
    COSTUMES.put(VillagerProfession.CLERIC, Costume.GHOST);
    COSTUMES.put(VillagerProfession.FARMER, Costume.PUMPKIN);
    COSTUMES.put(VillagerProfession.FISHERMAN, Costume.WITCH);
    COSTUMES.put(VillagerProfession.FLETCHER, Costume.BAT);
    COSTUMES.put(VillagerProfession.LEATHERWORKER, Costume.FRANKENSTEIN);
    COSTUMES.put(VillagerProfession.LIBRARIAN, Costume.WIZARD);
    COSTUMES.put(VillagerProfession.MASON, Costume.MUMMY);
    COSTUMES.put(VillagerProfession.SHEPHERD, Costume.WEREWOLF);
    COSTUMES.put(VillagerProfession.TOOLSMITH, Costume.ZOMBIE);
    COSTUMES.put(VillagerProfession.WEAPONSMITH, Costume.CREEPER);
    COSTUMES.put(VillagerProfession.NITWIT, Costume.BLACK_CAT);
  }

  private HalloweenCostumes() {}

  /**
   * The costume {@code state} wears, or null when it keeps vanilla's look (look off, not an adult
   * villager, a profession without a costume). Allocation-free.
   */
  public static @Nullable Costume costumeOf(LivingEntityRenderState state) {
    if (!FestiveSeasonsState.look().halloween().villagerCostumes()
        || state.entityType != EntityTypes.VILLAGER
        || state.isBaby
        || !(state instanceof VillagerDataHolderRenderState holder)) {
      return null;
    }
    VillagerData data = holder.getVillagerData();
    return data != null && data.profession() instanceof Holder.Reference<VillagerProfession> key
        ? COSTUMES.get(key.key())
        : null;
  }

  /** True when {@code costume} hides vanilla's nose (a mask over the whole face). */
  public static boolean hidesNose(Costume costume) {
    return CostumeShapes.hidesNose(costume);
  }
}
