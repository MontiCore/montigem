package kitchencompanion;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Euro amounts are stored as doubles; {@link Money} rounds them to whole cents for storing,
 * comparing and display, so binary noise like 7.459999999999999 never reaches the user.
 */
public class MoneyTest {

  @Test
  public void formatUsesTwoDecimalsAndADecimalComma() {
    assertEquals("0,50€", Money.format(0.5));
    assertEquals("0,00€", Money.format(0));
    assertEquals("12,05€", Money.format(12.05));
    assertEquals("1234,00€", Money.format(1234));
  }

  @Test
  public void formatHidesFloatingPointNoise() {
    assertEquals("7,46€", Money.format(7.459999999999999));
    assertEquals("0,30€", Money.format(0.1 + 0.2));
    assertEquals("2,10€", Money.format(0.7 * 3));
  }

  @Test
  public void formatKeepsTheSignOfNegativeAmounts() {
    assertEquals("-1,50€", Money.format(-1.5));
    assertEquals("-0,05€", Money.format(-0.05));
  }

  @Test
  public void roundYieldsTheNearestWholeCent() {
    assertEquals(0.3, Money.round(0.1 + 0.2));
    assertEquals(7.46, Money.round(7.459999999999999));
    assertEquals(2.1, Money.round(0.7 * 3));
  }

  @Test
  public void toCentsMakesNoisyAmountsComparable() {
    // 0.1 + 0.2 > 0.3 as doubles, but both are 30 cents
    assertEquals(Money.toCents(0.3), Money.toCents(0.1 + 0.2));
    assertEquals(746, Money.toCents(7.459999999999999));
  }
}
