package gui.base;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Winter look from December to January, Christmas decoration until the 27th of December,
 * and the Christmas line with its countdown until Christmas Eve.
 */
public class SeasonTest {

  @Test
  public void christmasRunsFromTheFirstToTheTwentySeventhOfDecember() {
    assertTrue(Season.isChristmas(LocalDate.of(2026, 12, 1)));
    assertTrue(Season.isChristmas(LocalDate.of(2026, 12, 24)));
    assertTrue(Season.isChristmas(LocalDate.of(2026, 12, 27)));
  }

  @Test
  public void noChristmasOutsideThatWindow() {
    assertFalse(Season.isChristmas(LocalDate.of(2026, 11, 30)));
    assertFalse(Season.isChristmas(LocalDate.of(2026, 12, 28)));
    assertFalse(Season.isChristmas(LocalDate.of(2026, 12, 31)));
    assertFalse(Season.isChristmas(LocalDate.of(2027, 1, 1)));
  }

  @Test
  public void countsDownToChristmasEveUntilTheEighteenth() {
    assertEquals("🎄 23 days until Christmas", Season.christmasLine(LocalDate.of(2026, 12, 1)));
    assertEquals("🎄 6 days until Christmas", Season.christmasLine(LocalDate.of(2026, 12, 18)));
  }

  @Test
  public void wishesMerryChristmasFromTheNineteenth() {
    assertEquals("🎄 Merry Christmas!", Season.christmasLine(LocalDate.of(2026, 12, 19)));
    assertEquals("🎄 Merry Christmas!", Season.christmasLine(LocalDate.of(2026, 12, 27)));
  }

  @Test
  public void winterLastsFromDecemberToTheEndOfJanuary() {
    assertTrue(Season.isWinter(LocalDate.of(2026, 12, 1)));
    assertTrue(Season.isWinter(LocalDate.of(2026, 12, 31)));
    assertTrue(Season.isWinter(LocalDate.of(2027, 1, 31)));
    assertFalse(Season.isWinter(LocalDate.of(2026, 11, 30)));
    assertFalse(Season.isWinter(LocalDate.of(2027, 2, 1)));
  }

  @Test
  public void christmasLineEndsOnChristmasEve() {
    assertTrue(Season.hasChristmasLine(LocalDate.of(2026, 12, 1)));
    assertTrue(Season.hasChristmasLine(LocalDate.of(2026, 12, 24)));
    assertFalse(Season.hasChristmasLine(LocalDate.of(2026, 12, 25)));
    assertFalse(Season.hasChristmasLine(LocalDate.of(2027, 1, 10)));
  }
}
