package com.einsteinmods.festiveseasons.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class NightVisitorsTest {
  @Test
  void delaysStayInTheirRange() {
    assertEquals(NightVisitors.BAT_MIN_DELAY, NightVisitors.delay(0.0, 2_400, 6_000));
    assertEquals(NightVisitors.BAT_MAX_DELAY, NightVisitors.delay(0.999_999_999, 2_400, 6_000));
    assertEquals(NightVisitors.BAT_MAX_DELAY, NightVisitors.delay(1.0, 2_400, 6_000));
    int middle = NightVisitors.delay(0.5, 2_400, 6_000);
    assertTrue(middle > 4_000 && middle < 4_400, "middle: " + middle);
  }

  @Test
  void fadeRisesHoldsAndFalls() {
    assertEquals(0.0F, NightVisitors.fade(0, 100, 20));
    assertEquals(0.5F, NightVisitors.fade(10, 100, 20));
    assertEquals(1.0F, NightVisitors.fade(50, 100, 20));
    assertEquals(0.5F, NightVisitors.fade(90, 100, 20));
    assertEquals(0.0F, NightVisitors.fade(100, 100, 20));
  }

  @Test
  void batsAndSpiritsComeOftenEnoughToBeSeen() {
    int ticksPerMinute = 20 * 60;
    assertTrue(NightVisitors.LOOSE_BAT_MAX_DELAY <= ticksPerMinute);
    assertTrue(NightVisitors.SPIRIT_MAX_DELAY <= 4 * ticksPerMinute);
    // But not all the time: a night (about 9 minutes dark) brings a handful of spirits at most.
    assertTrue(NightVisitors.SPIRIT_MIN_DELAY >= ticksPerMinute);
  }

  @Test
  void batsShrinkAwayInsteadOfPoppingOut() {
    float previous = 1.0F;
    for (int age = 200; age <= 300; age++) {
      float size = NightVisitors.fade(age, 300, 100);
      assertTrue(size <= previous && previous - size < 0.02F, "age " + age);
      previous = size;
    }
    assertEquals(0.0F, previous);
  }

  @Test
  void eyesOpenBlinkAndShut() {
    assertEquals(NightVisitors.EYES_SHUT, NightVisitors.eyelids(0, 200, 0));
    assertEquals(NightVisitors.EYES_HALF, NightVisitors.eyelids(1, 200, 20));
    assertEquals(NightVisitors.EYES_HALF, NightVisitors.eyelids(199, 200, 0));
    assertEquals(NightVisitors.EYES_SHUT, NightVisitors.eyelids(200, 200, 0));
    int open = 0;
    int shut = 0;
    for (int age = 4; age <= 196; age++) {
      int lids = NightVisitors.eyelids(age, 200, 7);
      open += lids == NightVisitors.EYES_OPEN ? 1 : 0;
      shut += lids == NightVisitors.EYES_SHUT ? 1 : 0;
    }
    assertTrue(open > 150, "mostly open: " + open);
    assertTrue(shut >= 4 && shut <= 10, "a few blinks: " + shut);
  }
}
