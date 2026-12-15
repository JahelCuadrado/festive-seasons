package com.einsteinmods.festiveseasons.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SantaFlightTest {
  /** A day the showcase uses; must stay a Santa night. */
  private static final long SHOWCASE_DAY = firstSantaDay();

  @Test
  void aboutOneNightInThree() {
    int nights = 30_000;
    int santaNights = 0;
    for (long day = 0; day < nights; day++) {
      if (SantaFlight.isSantaNight(day)) {
        santaNights++;
      }
    }
    double share = (double) santaNights / nights;
    assertTrue(share > 0.31 && share < 0.36, "share " + share);
  }

  @Test
  void sameDaySameAnswer() {
    for (long day = -50; day < 50; day++) {
      assertEquals(SantaFlight.isSantaNight(day), SantaFlight.isSantaNight(day));
    }
  }

  @Test
  void fliesOnlyInsideTheWindowOfASantaNight() {
    long dayStart = SHOWCASE_DAY * SantaFlight.TICKS_PER_DAY;
    assertEquals(
        SantaFlight.NOT_FLYING, SantaFlight.ticksIntoFlight(dayStart + SantaFlight.START_TICK - 1));
    assertEquals(0, SantaFlight.ticksIntoFlight(dayStart + SantaFlight.START_TICK));
    assertEquals(
        SantaFlight.CROSSING_TICKS / 2,
        SantaFlight.ticksIntoFlight(dayStart + SantaFlight.MIDDLE_TICK));
    assertEquals(
        SantaFlight.CROSSING_TICKS - 1,
        SantaFlight.ticksIntoFlight(
            dayStart + SantaFlight.START_TICK + SantaFlight.CROSSING_TICKS - 1));
    assertEquals(
        SantaFlight.NOT_FLYING,
        SantaFlight.ticksIntoFlight(
            dayStart + SantaFlight.START_TICK + SantaFlight.CROSSING_TICKS));
  }

  @Test
  void neverFliesOnOtherNights() {
    for (long day = 0; day < 100; day++) {
      if (!SantaFlight.isSantaNight(day)) {
        long middle = day * SantaFlight.TICKS_PER_DAY + SantaFlight.MIDDLE_TICK;
        assertEquals(SantaFlight.NOT_FLYING, SantaFlight.ticksIntoFlight(middle));
      }
    }
  }

  @Test
  void negativeDayTimesUseTheirOwnDay() {
    long day = -1;
    while (!SantaFlight.isSantaNight(day)) {
      day--;
    }
    long middle = day * SantaFlight.TICKS_PER_DAY + SantaFlight.MIDDLE_TICK;
    assertEquals(SantaFlight.CROSSING_TICKS / 2, SantaFlight.ticksIntoFlight(middle));
  }

  @Test
  void crossingLastsAboutTwelveSeconds() {
    int ticksPerSecond = 20;
    int seconds = SantaFlight.CROSSING_TICKS / ticksPerSecond;
    assertTrue(seconds >= 10 && seconds <= 15);
  }

  @Test
  void progressRunsFromZeroToOneAndPeaksInTheMiddle() {
    assertEquals(0.0F, SantaFlight.progress(0, 0.0F));
    assertEquals(0.5F, SantaFlight.progress(SantaFlight.CROSSING_TICKS / 2, 0.0F));
    assertEquals(1.0F, SantaFlight.progress(SantaFlight.CROSSING_TICKS - 1, 1.0F));
    assertEquals(0.0F, SantaFlight.visibility(0.0F));
    assertEquals(1.0F, SantaFlight.visibility(0.5F));
    assertEquals(0.0F, SantaFlight.visibility(1.0F));
  }

  @Test
  void legsCycleThroughEveryFrame() {
    boolean[] seen = new boolean[SantaFlight.LEG_FRAMES];
    for (int tick = 0; tick < SantaFlight.CROSSING_TICKS; tick++) {
      int frame = SantaFlight.legFrame(tick);
      assertTrue(frame >= 0 && frame < SantaFlight.LEG_FRAMES);
      seen[frame] = true;
    }
    for (boolean frameSeen : seen) {
      assertTrue(frameSeen);
    }
  }

  private static long firstSantaDay() {
    long day = 0;
    while (!SantaFlight.isSantaNight(day)) {
      day++;
    }
    return day;
  }
}
