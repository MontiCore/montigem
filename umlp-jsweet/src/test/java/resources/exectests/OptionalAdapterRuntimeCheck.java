package resources.exectests;

import util.JSweetTest;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;

/**
 * see examples/jsweet-test's browser-driven OptionalAdapterTestE2ETest.java
 */
public class OptionalAdapterRuntimeCheck {

  @JSweetTest
  public static boolean isPresentWithValue() {
    return Optional.ofNullable("hello").isPresent();
  }

  @JSweetTest
  public static boolean isPresentWithoutValue() {
    Optional<String> opt = Optional.ofNullable(null);
    return opt.isPresent();
  }

  @JSweetTest
  public static boolean isEmptyWithValue() {
    return Optional.ofNullable("hello").isEmpty();
  }

  @JSweetTest
  public static boolean isEmptyWithoutValue() {
    Optional<String> opt = Optional.ofNullable(null);
    return opt.isEmpty();
  }

  @JSweetTest
  public static String getWithValue() {
    return Optional.of("hello").get();
  }

  @JSweetTest
  public static String orElseWithValue() {
    return Optional.ofNullable("hello").orElse("other");
  }

  @JSweetTest
  public static String orElseWithoutValue() {
    Optional<String> opt = Optional.ofNullable(null);
    return opt.orElse("other");
  }

  @JSweetTest
  public static String orElseGetWithValue() {
    return Optional.ofNullable("hello").orElseGet(() -> "otherGet");
  }

  @JSweetTest
  public static String orElseGetWithoutValue() {
    Optional<String> opt = Optional.ofNullable(null);
    return opt.orElseGet(() -> "otherGet");
  }

  @JSweetTest
  public static String mapWithValue() {
    Optional<String> opt = Optional.ofNullable("hello");
    Optional<Integer> mapped = opt.map(s -> s.length());
    return mapped.isPresent() ? String.valueOf(mapped.get()) : "empty";
  }

  @JSweetTest
  public static String mapWithoutValue() {
    Optional<String> opt = Optional.ofNullable(null);
    Optional<Integer> mapped = opt.map(s -> s.length());
    return mapped.isPresent() ? String.valueOf(mapped.get()) : "empty";
  }

  @JSweetTest
  public static String flatMapWithValue() {
    Optional<String> opt = Optional.ofNullable("hello");
    Optional<Integer> flatMapped = opt.flatMap(s -> Optional.of(s.length()));
    return flatMapped.isPresent() ? String.valueOf(flatMapped.get()) : "empty";
  }

  @JSweetTest
  public static String flatMapWithoutValue() {
    Optional<String> opt = Optional.ofNullable(null);
    Optional<Integer> flatMapped = opt.flatMap(s -> Optional.of(s.length()));
    return flatMapped.isPresent() ? String.valueOf(flatMapped.get()) : "empty";
  }

  @JSweetTest
  public static String filterPasses() {
    Optional<String> opt = Optional.ofNullable("hello");
    Optional<String> filtered = opt.filter(s -> s.length() > 3);
    return filtered.isPresent() ? filtered.get() : "empty";
  }

  @JSweetTest
  public static String filterRejects() {
    Optional<String> opt = Optional.ofNullable("abc");
    Optional<String> filtered = opt.filter(s -> s.length() > 3);
    return filtered.isPresent() ? filtered.get() : "empty";
  }

  @JSweetTest
  public static String ifPresentWithValue() {
    StringBuilder sb = new StringBuilder();
    Optional.ofNullable("hello").ifPresent(s -> sb.append("present: ").append(s));
    if (sb.length() == 0) {
      sb.append("not present");
    }
    return sb.toString();
  }

  @JSweetTest
  public static String ifPresentWithoutValue() {
    StringBuilder sb = new StringBuilder();
    Optional<String> opt = Optional.ofNullable(null);
    opt.ifPresent(s -> sb.append("present: ").append(s));
    if (sb.length() == 0) {
      sb.append("not present");
    }
    return sb.toString();
  }

  @JSweetTest
  public static String ifPresentOrElseWithValue() {
    StringBuilder sb = new StringBuilder();
    Optional.ofNullable("hello").ifPresentOrElse(
        s -> sb.append("present: ").append(s), () -> sb.append("else empty"));
    return sb.toString();
  }

  @JSweetTest
  public static String ifPresentOrElseWithoutValue() {
    StringBuilder sb = new StringBuilder();
    Optional<String> opt = Optional.ofNullable(null);
    opt.ifPresentOrElse(s -> sb.append("present: ").append(s), () -> sb.append("else empty"));
    return sb.toString();
  }

  @JSweetTest
  public static String orWithValue() {
    Optional<String> opt = Optional.ofNullable("hello");
    return opt.or(() -> Optional.of("or fallback")).get();
  }

  @JSweetTest
  public static String orWithoutValue() {
    Optional<String> opt = Optional.ofNullable(null);
    return opt.or(() -> Optional.of("or fallback")).get();
  }

  @JSweetTest
  public static long streamCountWithValue() {
    return Optional.ofNullable("hello").stream().count();
  }

  @JSweetTest
  public static long streamCountWithoutValue() {
    Optional<String> opt = Optional.ofNullable(null);
    return opt.stream().count();
  }

  @JSweetTest
  public static String filterWithPredicateOfSupertype() {
    Predicate<OptionalRuntimeCheckAnimal> isRex = a -> a.name.equals("Rex");
    Optional<OptionalRuntimeCheckDog> dog = Optional.of(new OptionalRuntimeCheckDog());
    Optional<OptionalRuntimeCheckDog> rex = dog.filter(isRex);
    return rex.get().breed;
  }

  private static int evaluations = 0;

  private static Optional<String> counted(String value) {
    evaluations = evaluations + 1;
    return Optional.ofNullable(value);
  }

  @JSweetTest
  public static int targetIsEvaluatedOnce() {
    evaluations = 0;
    counted("a").orElse("other");
    counted("a").orElseGet(() -> "other");
    counted("a").map(s -> s + s);
    counted("a").flatMap(s -> Optional.of(s + s));
    counted("a").filter(s -> s.length() == 1);
    counted("a").or(() -> Optional.of("other"));
    counted("a").ifPresent(s -> {});
    counted("a").ifPresentOrElse(s -> {}, () -> {});
    return evaluations;
  }

  /** as in Java, the argument of orElse is evaluated even if it is not used */
  @JSweetTest
  public static int orElseArgumentIsEager() {
    evaluations = 0;
    Optional.of("a").orElse(counted("b").get());
    return evaluations;
  }

  @JSweetTest
  public static String awaitInTargetAndArguments() {
    String result = Optional.ofNullable(CompletableFuture.completedFuture("a").join())
        .orElse(CompletableFuture.completedFuture("b").join());
    result += Optional.ofNullable(CompletableFuture.completedFuture("c").join())
        .map(s -> s + CompletableFuture.completedFuture("d").join()).get();
    Optional<String> empty = Optional.ofNullable(null);
    result += empty.orElseGet(() -> CompletableFuture.completedFuture("e").join());
    return result;
  }

  @JSweetTest
  public static String filterWithAsyncPredicate() {
    Optional<String> kept = Optional.of("a").filter(s -> CompletableFuture.completedFuture(true).join());
    Optional<String> removed = Optional.of("a").filter(s -> CompletableFuture.completedFuture(false).join());
    return kept.isPresent() + "," + removed.isPresent();
  }

  @JSweetTest
  public static String falsyValuesArePresent() {
    return Optional.of(0).orElse(1) + "," + Optional.of(false).orElse(true) + ","
        + Optional.of("").orElse("other") + "," + Optional.of(0).orElseGet(() -> 1) + ","
        + Optional.of(0).map(i -> i + 1).get() + "," + Optional.of(0).filter(i -> i == 0).isPresent();
  }
}
