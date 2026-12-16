package gui.base;

import java.time.LocalDate;

public class Season {

  private static final int CHRISTMAS_EVE = 24;
  private static final int FAREWELL_FROM = 19;
  private static final int CHRISTMAS_END = 27;

  public static boolean isWinter(LocalDate date) {
    return date.getMonthValue() == 12 || date.getMonthValue() == 1;
  }

  public static boolean isChristmas(LocalDate date) {
    return date.getMonthValue() == 12 && date.getDayOfMonth() <= CHRISTMAS_END;
  }

  public static boolean hasChristmasLine(LocalDate date) {
    return date.getMonthValue() == 12 && date.getDayOfMonth() <= CHRISTMAS_EVE;
  }

  public static String christmasLine(LocalDate date) {
    int day = date.getDayOfMonth();
    if (day >= FAREWELL_FROM) {
      return "🎄 Merry Christmas!";
    }
    return "🎄 " + (CHRISTMAS_EVE - day) + " days until Christmas";
  }

  public static boolean isWinterToday() {
    return isWinter(LocalDate.now());
  }

  public static boolean isChristmasToday() {
    return isChristmas(LocalDate.now());
  }

  public static boolean hasChristmasLineToday() {
    return hasChristmasLine(LocalDate.now());
  }

  public static String christmasLineToday() {
    return christmasLine(LocalDate.now());
  }
}
