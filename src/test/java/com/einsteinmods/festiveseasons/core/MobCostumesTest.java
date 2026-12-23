package com.einsteinmods.festiveseasons.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class MobCostumesTest {
  private static final int MOBS = 40_000;

  @Test
  void theSameMobAlwaysWearsTheSame() {
    for (int hash = -50; hash < 50; hash++) {
      assertEquals(MobCostumes.of(hash, true), MobCostumes.of(hash, true));
    }
  }

  @Test
  void halfWearNothingAndTheRestShareTheCostumes() {
    Random random = new Random(1);
    int[] counts = new int[MobCostumes.values().length];
    for (int i = 0; i < MOBS; i++) {
      counts[MobCostumes.of(random.nextInt(), true).ordinal()]++;
    }
    assertShare(0.5, counts[MobCostumes.NONE.ordinal()]);
    assertShare(0.25, counts[MobCostumes.PUMPKIN.ordinal()]);
    assertShare(0.25, counts[MobCostumes.KNIFE.ordinal()]);
  }

  @Test
  void withoutKnivesOnlyThePumpkinsRemain() {
    for (int hash = -500; hash < 500; hash++) {
      MobCostumes withKnives = MobCostumes.of(hash, true);
      MobCostumes expected = withKnives == MobCostumes.KNIFE ? MobCostumes.NONE : withKnives;
      assertEquals(expected, MobCostumes.of(hash, false));
    }
  }

  private static void assertShare(double expected, int count) {
    double share = count / (double) MOBS;
    assertTrue(Math.abs(share - expected) < 0.02, "share: " + share);
  }
}
