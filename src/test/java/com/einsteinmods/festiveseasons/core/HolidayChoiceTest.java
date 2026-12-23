package com.einsteinmods.festiveseasons.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.Month;
import java.time.MonthDay;
import org.junit.jupiter.api.Test;

class HolidayChoiceTest {
  @Test
  void automaticShowsHalloweenFromFifteenthOfOctoberToFifthOfNovember() {
    HolidayChoice automatic = HolidayChoice.AUTOMATIC;
    assertNull(automatic.holidayOn(MonthDay.of(Month.OCTOBER, 14)));
    assertEquals(Holiday.HALLOWEEN, automatic.holidayOn(MonthDay.of(Month.OCTOBER, 15)));
    assertEquals(Holiday.HALLOWEEN, automatic.holidayOn(MonthDay.of(Month.OCTOBER, 31)));
    assertEquals(Holiday.HALLOWEEN, automatic.holidayOn(MonthDay.of(Month.NOVEMBER, 5)));
    assertNull(automatic.holidayOn(MonthDay.of(Month.NOVEMBER, 6)));
  }

  @Test
  void automaticShowsChristmasFromFirstOfDecemberToSixthOfJanuary() {
    HolidayChoice automatic = HolidayChoice.AUTOMATIC;
    assertNull(automatic.holidayOn(MonthDay.of(Month.NOVEMBER, 30)));
    assertEquals(Holiday.CHRISTMAS, automatic.holidayOn(MonthDay.of(Month.DECEMBER, 1)));
    assertEquals(Holiday.CHRISTMAS, automatic.holidayOn(MonthDay.of(Month.DECEMBER, 31)));
    assertEquals(Holiday.CHRISTMAS, automatic.holidayOn(MonthDay.of(Month.JANUARY, 1)));
    assertEquals(Holiday.CHRISTMAS, automatic.holidayOn(MonthDay.of(Month.JANUARY, 6)));
    assertNull(automatic.holidayOn(MonthDay.of(Month.JANUARY, 7)));
  }

  @Test
  void automaticShowsNothingOutsideTheHolidays() {
    assertNull(HolidayChoice.AUTOMATIC.holidayOn(MonthDay.of(Month.JULY, 15)));
  }

  @Test
  void aChosenHolidayShowsAllYear() {
    MonthDay summer = MonthDay.of(Month.JULY, 15);
    assertEquals(Holiday.CHRISTMAS, HolidayChoice.CHRISTMAS.holidayOn(summer));
    assertEquals(Holiday.HALLOWEEN, HolidayChoice.HALLOWEEN.holidayOn(summer));
    assertEquals(
        Holiday.HALLOWEEN, HolidayChoice.HALLOWEEN.holidayOn(MonthDay.of(Month.DECEMBER, 25)));
  }

  @Test
  void noneShowsNothingEvenOnAHoliday() {
    assertNull(HolidayChoice.NONE.holidayOn(MonthDay.of(Month.DECEMBER, 25)));
    assertNull(HolidayChoice.NONE.holidayOn(MonthDay.of(Month.OCTOBER, 31)));
  }
}
