package kitchencompanion;

public final class Money {

  private Money() {
  }

  public static long toCents(double amount) {
    return Math.round(amount * 100);
  }

  public static double round(double amount) {
    return toCents(amount) / 100.0;
  }

  public static String format(double amount) {
    long cents = toCents(amount);
    String sign = cents < 0 ? "-" : "";
    long absCents = Math.abs(cents);
    long euros = (long) Math.floor(absCents / 100.0);
    long rest = absCents - euros * 100;
    String restText = rest < 10 ? "0" + rest : "" + rest;
    return sign + euros + "," + restText + "€";
  }
}
