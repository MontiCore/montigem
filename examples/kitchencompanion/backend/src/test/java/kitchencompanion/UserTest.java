package kitchencompanion;

import kitchencompanion.test_infrastructure.KitchenCompanionMockTestSetup;
import org.junit.jupiter.api.Test;
import umlp.test_rte.ClientSetup;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static kitchencompanion.KitchenCompanionTestData.offer;
import static kitchencompanion.KitchenCompanionTestData.stock;
import static kitchencompanion.KitchenCompanionTestData.tally;
import static kitchencompanion.KitchenCompanionTestData.user;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tally bookkeeping, validation and display helpers of {@link User}. The monthly billing is
 * covered separately in {@link UserEndMonthTest}.
 */
public class UserTest extends KitchenCompanionMockTestSetup {

  // doubles are compared with a tolerance, since e.g. 0.1 + 0.2 is not exactly 0.3
  private static final double DOUBLE_TOLERANCE = 1e-9;

  public UserTest() {
    super(ClientSetup.of(0));
  }

  // --- tallies ---------------------------------------------------------------------------------

  @Test
  public void addTallyIncrementsTheCurrentTallyOfThatOffer() {
    Offer coffee = offer("Kaffee", 0.25);
    Offer water = offer("Wasser", 0.75);
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.VIP);
    stock(u, coffee, water);

    u.addTally(coffee);
    u.addTally(coffee);

    assertEquals(2, Tally.countFor(u.getTalliesList(), coffee));
    assertEquals(0, Tally.countFor(u.getTalliesList(), water));
    assertEquals(0, Tally.countFor(u.getPrevTalliesList(), coffee));
  }

  @Test
  public void sumCoversCurrentAndPreviousTallies() {
    Offer coffee = offer("Kaffee", 0.25);
    Offer mate = offer("Mate", 1.0);
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.VIP);
    u.addTallies(tally(coffee, 2));
    u.addPrevTallies(tally(coffee, 4));
    u.addPrevTallies(tally(mate, 1));

    assertEquals(0.5 + 1.0 + 1.0, u.getSum(), DOUBLE_TOLERANCE);
    assertEquals(u.calculateSum(), u.getSum(), DOUBLE_TOLERANCE);
  }

  @Test
  public void userCanOnlyRemoveTalliesAboveZero() {
    Offer coffee = offer("Kaffee", 0.25);
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    stock(u, coffee);

    assertFalse(u.canRemoveTally(false, coffee));
    u.removeTally(false, coffee);
    assertEquals(0, Tally.countFor(u.getTalliesList(), coffee));

    u.addTally(coffee);
    assertTrue(u.canRemoveTally(false, coffee));
    u.removeTally(false, coffee);
    assertEquals(0, Tally.countFor(u.getTalliesList(), coffee));
  }

  @Test
  public void adminCanRemoveTallyBelowZeroToCorrectAlreadyBookedOrders() {
    Offer coffee = offer("Kaffee", 0.25);
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    u.addTallies(tally(coffee, 0));
    u.addPrevTallies(tally(coffee, 1));

    assertTrue(u.canRemoveTally(true, coffee));
    u.removeTally(true, coffee);

    assertEquals(-1, Tally.countFor(u.getTalliesList(), coffee));
  }

  @Test
  public void adminCannotRemoveTallyOnceNothingIsBookedAnyMore() {
    Offer coffee = offer("Kaffee", 0.25);
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    stock(u, coffee);

    // nothing booked this month: removing would make the bill negative
    assertFalse(u.canRemoveTally(true, coffee));
    u.removeTally(true, coffee);

    assertEquals(0, Tally.countFor(u.getTalliesList(), coffee));
  }

  @Test
  public void tallyCannotBeRemovedForAnOfferTheUserHasNoTallyFor() {
    Offer coffee = offer("Kaffee", 0.25);
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);

    assertFalse(u.canRemoveTally(true, coffee));
    assertFalse(u.canRemoveTally(false, coffee));
  }

  @Test
  public void endPurchaseMovesCurrentTalliesIntoPreviousTallies() {
    Offer coffee = offer("Kaffee", 0.25);
    Offer water = offer("Wasser", 0.75);
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    u.addTallies(tally(coffee, 2));
    u.addTallies(tally(water, 1));
    u.addPrevTallies(tally(coffee, 3));
    u.addPrevTallies(tally(water, 0));

    u.endPurchase();

    assertEquals(5, Tally.countFor(u.getPrevTalliesList(), coffee));
    assertEquals(1, Tally.countFor(u.getPrevTalliesList(), water));
    assertEquals(0, Tally.countFor(u.getTalliesList(), coffee));
    assertEquals(0, Tally.countFor(u.getTalliesList(), water));
  }

  @Test
  public void endPurchaseDoesNotChangeTheSum() {
    Offer coffee = offer("Kaffee", 0.25);
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    u.addTallies(tally(coffee, 2));
    u.addPrevTallies(tally(coffee, 3));
    double before = u.getSum();

    u.endPurchase();

    assertEquals(before, u.getSum(), DOUBLE_TOLERANCE);
  }

  // endPurchase runs whenever a user page is opened or left; every count write is a command to the
  // backend and a refresh on every client, so a visit without purchases must not write anything
  @Test
  public void endPurchaseWritesNothingWhenNothingWasTaken() {
    Offer coffee = offer("Kaffee", 0.25);
    Offer water = offer("Wasser", 0.75);
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    u.addTallies(tally(coffee, 0));
    u.addTallies(tally(water, 0));
    u.addPrevTallies(tally(coffee, 3));
    u.addPrevTallies(tally(water, 1));
    AtomicInteger writes = countCountWrites(u);

    u.endPurchase();

    assertEquals(0, writes.get());
    assertEquals(3, Tally.countFor(u.getPrevTalliesList(), coffee));
    assertEquals(1, Tally.countFor(u.getPrevTalliesList(), water));
  }

  @Test
  public void endPurchaseOnlyWritesTheOffersThatWereTaken() {
    Offer coffee = offer("Kaffee", 0.25);
    Offer water = offer("Wasser", 0.75);
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    u.addTallies(tally(coffee, 2));
    u.addTallies(tally(water, 0));
    u.addPrevTallies(tally(coffee, 3));
    u.addPrevTallies(tally(water, 1));
    AtomicInteger writes = countCountWrites(u);

    u.endPurchase();

    // previous coffee tally += 2, current coffee tally = 0
    assertEquals(2, writes.get());
    assertEquals(5, Tally.countFor(u.getPrevTalliesList(), coffee));
    assertEquals(0, Tally.countFor(u.getTalliesList(), coffee));
  }

  // an admin may lower the current count below zero to correct earlier purchases
  @Test
  public void endPurchaseAppliesNegativeAdminCorrections() {
    Offer coffee = offer("Kaffee", 0.25);
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    u.addTallies(tally(coffee, -1));
    u.addPrevTallies(tally(coffee, 3));

    u.endPurchase();

    assertEquals(2, Tally.countFor(u.getPrevTalliesList(), coffee));
    assertEquals(0, Tally.countFor(u.getTalliesList(), coffee));
  }

  private static AtomicInteger countCountWrites(User u) {
    AtomicInteger writes = new AtomicInteger();
    TallyObserver counter = new TallyObserver() {
      @Override
      public void notifySetCount(Tally tally, Integer oldValue, Integer o) {
        writes.incrementAndGet();
      }
    };
    for (Tally t : u.getTalliesList()) {
      t.addObserver(counter);
    }
    for (Tally t : u.getPrevTalliesList()) {
      t.addObserver(counter);
    }
    return writes;
  }

  @Test
  public void fillTalliesAddsMissingInStockOffersOnce() {
    Offer coffee = offer("Kaffee", 0.25);
    Offer peanuts = offer("Erdnüsse", 1.0, true, ProductType.SNACK);
    Offer soldOut = offer("Mate", 1.0, false, ProductType.DRINK);
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    u.addTallies(tally(coffee, 2));
    u.addPrevTallies(tally(coffee, 3));

    u.fillTallies();
    u.fillTallies();

    assertEquals(2, u.getTalliesList().size());
    assertEquals(2, u.getPrevTalliesList().size());
    // existing counts are kept
    assertEquals(2, Tally.countFor(u.getTalliesList(), coffee));
    assertEquals(3, Tally.countFor(u.getPrevTalliesList(), coffee));
    // the new offer starts at zero, the sold out one is not added
    assertEquals(0, Tally.countFor(u.getTalliesList(), peanuts));
    assertFalse(Tally.offersOf(u.getTalliesList()).contains(soldOut));
    assertFalse(Tally.offersOf(u.getPrevTalliesList()).contains(soldOut));
  }

  @Test
  public void hasOrderedTalliesOnlyLooksAtPreviousTallies() {
    Offer coffee = offer("Kaffee", 0.25);
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    stock(u, coffee);
    assertFalse(u.hasOrderedTallies());

    u.addTally(coffee);
    assertFalse(u.hasOrderedTallies());

    u.endPurchase();
    assertTrue(u.hasOrderedTallies());
  }

  // before the first month end there is no previous order: count, then type, then name
  @Test
  public void sortPrevTalliesUsesTheStandardOrderBeforeTheFirstMonthEnd() {
    Offer water = offer("Wasser", 0.75, true, ProductType.DRINK);
    Offer coffee = offer("Kaffee", 0.25, true, ProductType.DRINK);
    Offer noodles = offer("Instant Nudeln", 0.4, true, ProductType.SNACK);
    Offer peanuts = offer("Erdnüsse", 1.0, true, ProductType.SNACK);
    Offer mate = offer("Mate", 1.0, true, ProductType.DRINK);
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    u.addPrevTallies(tally(noodles, 0));
    u.addPrevTallies(tally(water, 0));
    u.addPrevTallies(tally(peanuts, 3));
    u.addPrevTallies(tally(coffee, 0));
    u.addPrevTallies(tally(mate, 3));

    u.sortPrevTallies();

    assertEquals(List.of(mate, peanuts, coffee, water, noodles),
        Tally.offersOf(u.getPrevTalliesList()));
  }

  // after a month end, offers not bought keep their position
  @Test
  public void sortPrevTalliesKeepsOffersNotBoughtInPlaceAfterAMonthEnd() {
    Offer water = offer("Wasser", 0.75, true, ProductType.DRINK);
    Offer coffee = offer("Kaffee", 0.25, true, ProductType.DRINK);
    Offer noodles = offer("Instant Nudeln", 0.4, true, ProductType.SNACK);
    Offer peanuts = offer("Erdnüsse", 1.0, true, ProductType.SNACK);
    Offer mate = offer("Mate", 1.0, true, ProductType.DRINK);
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    u.addReceipt(KitchenCompanionManager.receiptBuilder()
        .sum(0.).pastBalance(0.).debt(0.).amountPaid(0.)
        .confirmed(true).paid(true).date(LocalDate.now().minusMonths(1))
        .build().get());
    u.addPrevTallies(tally(noodles, 0));
    u.addPrevTallies(tally(water, 0));
    u.addPrevTallies(tally(peanuts, 3));
    u.addPrevTallies(tally(coffee, 0));
    u.addPrevTallies(tally(mate, 3));

    u.sortPrevTallies();

    assertEquals(List.of(mate, peanuts, noodles, water, coffee),
        Tally.offersOf(u.getPrevTalliesList()));
  }

  // last month A B C E D (5 4 3 2 1), standard order E D C B A
  @Test
  public void monthEndKeepsTheOrderAndNewPurchasesMoveAhead() {
    Offer a = offer("A", 1.0, true, ProductType.DRINK);
    Offer b = offer("B", 1.0, true, ProductType.DRINK);
    Offer c = offer("C", 1.0, true, ProductType.DRINK);
    Offer d = offer("D", 1.0, true, ProductType.DRINK);
    Offer e = offer("E", 1.0, true, ProductType.DRINK);
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    stock(u, e, d, c, b, a);
    buy(u, a, 5);
    buy(u, b, 4);
    buy(u, c, 3);
    buy(u, e, 2);
    buy(u, d, 1);

    u.endMonth();
    u.sortPrevTallies();
    assertEquals(List.of(a, b, c, e, d), Tally.offersOf(u.getPrevTalliesList()));

    buy(u, d, 1);
    assertEquals(List.of(d, a, b, c, e), Tally.offersOf(u.getPrevTalliesList()));

    // equal counts fall back to type and name
    buy(u, b, 1);
    assertEquals(List.of(b, d, a, c, e), Tally.offersOf(u.getPrevTalliesList()));

    buy(u, d, 1);
    assertEquals(List.of(d, b, a, c, e), Tally.offersOf(u.getPrevTalliesList()));

    u.endMonth();
    u.sortPrevTallies();
    assertEquals(List.of(d, b, a, c, e), Tally.offersOf(u.getPrevTalliesList()));
  }

  @Test
  public void newOffersAreAppendedAfterLastMonthsOrder() {
    Offer coffee = offer("Kaffee", 0.25, true, ProductType.DRINK);
    Offer mate = offer("Mate", 1.0, true, ProductType.DRINK);
    Offer water = offer("Wasser", 0.75, true, ProductType.DRINK);
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    stock(u, coffee, mate);
    buy(u, mate, 2);
    u.endMonth();

    stock(u, water);
    u.sortPrevTallies();

    assertEquals(List.of(mate, coffee, water), Tally.offersOf(u.getPrevTalliesList()));
  }

  // data written before this change was re-sorted to the standard order after the month end
  @Test
  public void restoreLastMonthOrderUsesTheLatestReceipt() {
    Offer coffee = offer("Kaffee", 0.25, true, ProductType.DRINK);
    Offer mate = offer("Mate", 1.0, true, ProductType.DRINK);
    Offer water = offer("Wasser", 0.75, true, ProductType.DRINK);
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    stock(u, coffee, mate);
    buy(u, mate, 2);
    buy(u, coffee, 1);
    u.endMonth();
    List<Tally> prev = u.getPrevTalliesList();
    Tally first = prev.get(0);
    prev.set(0, prev.get(1));
    prev.set(1, first);
    stock(u, water);
    assertEquals(List.of(coffee, mate, water), Tally.offersOf(u.getPrevTalliesList()));

    u.restoreLastMonthOrder();

    assertEquals(List.of(mate, coffee, water), Tally.offersOf(u.getPrevTalliesList()));
  }

  // a second tally for the same offer must neither vanish nor push another tally out of the list
  @Test
  public void restoreLastMonthOrderKeepsEveryTallyOnce() {
    Offer coffee = offer("Kaffee", 0.25, true, ProductType.DRINK);
    Offer mate = offer("Mate", 1.0, true, ProductType.DRINK);
    Offer water = offer("Wasser", 0.75, true, ProductType.DRINK);
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    stock(u, coffee, mate);
    buy(u, mate, 2);
    buy(u, coffee, 1);
    u.endMonth();
    List<Tally> prev = u.getPrevTalliesList();
    Tally duplicate = tally(coffee, 0);
    Tally first = prev.get(0);
    prev.set(0, prev.get(1));
    prev.set(1, first);
    prev.add(1, duplicate);
    u.addPrevTallies(tally(water, 0));
    List<Long> idsBefore = new ArrayList<>();
    for (Tally t : u.getPrevTalliesList()) {
      idsBefore.add(t.getGemId());
    }

    u.restoreLastMonthOrder();

    List<Long> idsAfter = new ArrayList<>();
    for (Tally t : u.getPrevTalliesList()) {
      idsAfter.add(t.getGemId());
    }
    assertEquals(idsBefore.size(), idsAfter.size());
    assertTrue(idsAfter.containsAll(idsBefore));
    assertEquals(mate, u.getPrevTallies(0).getOffer());
  }

  @Test
  public void restoreLastMonthOrderLeavesThisMonthsPurchasesAlone() {
    Offer coffee = offer("Kaffee", 0.25, true, ProductType.DRINK);
    Offer mate = offer("Mate", 1.0, true, ProductType.DRINK);
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    stock(u, coffee, mate);
    buy(u, mate, 1);
    u.endMonth();
    buy(u, coffee, 1);
    assertEquals(List.of(coffee, mate), Tally.offersOf(u.getPrevTalliesList()));

    u.restoreLastMonthOrder();

    assertEquals(List.of(coffee, mate), Tally.offersOf(u.getPrevTalliesList()));
  }

  // one visit on the offer page: take the offers, leave the page, open it again
  private static void buy(User u, Offer offer, int times) {
    for (int i = 0; i < times; i++) {
      u.addTally(offer);
    }
    u.endPurchase();
    u.sortPrevTallies();
  }

  // every changed list position is a write to the backend; an already sorted list needs none
  @Test
  public void sortPrevTalliesWritesNothingWhenAlreadySorted() {
    Offer coffee = offer("Kaffee", 0.25, true, ProductType.DRINK);
    Offer water = offer("Wasser", 0.75, true, ProductType.DRINK);
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    u.addPrevTallies(tally(water, 2));
    u.addPrevTallies(tally(coffee, 0));
    AtomicInteger writes = new AtomicInteger();
    u.addObserver(new UserObserver() {
      @Override
      public void notifySetPrevTallies(User user, int idx, long oldValue, long o) {
        writes.incrementAndGet();
      }
    });

    u.sortPrevTallies();

    assertEquals(0, writes.get());
    assertEquals(List.of(water, coffee), Tally.offersOf(u.getPrevTalliesList()));
  }

  // --- receipts --------------------------------------------------------------------------------

  @Test
  public void userWithoutReceiptsCountsAsPaid() {
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);

    assertTrue(u.isPaid());
    assertEquals(0.0, u.getPastSum(), DOUBLE_TOLERANCE);
  }

  @Test
  public void newestReceiptDecidesPaymentStatusAndPastSum() {
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    u.addReceipt(receipt(2.0, true));
    u.addReceipt(receipt(3.5, false));

    assertEquals(2, u.getReceiptsList().size());
    assertFalse(u.isPaid());
    assertEquals(3.5, u.getPastSum(), DOUBLE_TOLERANCE);
  }

  private static Receipt receipt(double sum, boolean paid) {
    return KitchenCompanionManager.receiptBuilder()
        .sum(sum)
        .pastBalance(0.0)
        .debt(0.0)
        .amountPaid(0.0)
        .confirmed(paid)
        .paid(paid)
        .date(java.time.LocalDate.of(2026, 1, 1))
        .build()
        .get();
  }

  // --- validation ------------------------------------------------------------------------------

  @Test
  public void validUser() {
    User u = user("Tom", "Hanks", "THa", "hanks@example.com", 0.0, KitchenCompanionRole.USER);

    assertTrue(u.isEmailValid());
    assertTrue(u.isValid());
  }

  @Test
  public void userWithMissingNamesIsInvalid() {
    User u = user("Tom", "Hanks", "THa", "hanks@example.com", 0.0, KitchenCompanionRole.USER);

    u.setName("");
    assertFalse(u.isValid());
    u.setName("Tom");

    u.setLastName("");
    assertFalse(u.isValid());
    u.setLastName("Hanks");

    u.setNickname("");
    assertFalse(u.isValid());
  }

  @Test
  public void userWithInvalidEmailIsInvalid() {
    User u = user("Tom", "Hanks", "THa", "hanks@example.com", 0.0, KitchenCompanionRole.USER);
    u.setEmail("hanks.example.com");

    assertFalse(u.isValid());
  }

  @Test
  public void emailValidation() {
    User u = user("Tom", "Hanks", "THa", "hanks@example.com", 0.0, KitchenCompanionRole.USER);
    for (String valid : List.of("a@b.c", "tom.hanks@mail.example.com")) {
      u.setEmail(valid);
      assertTrue(u.isEmailValid(), valid);
    }
    for (String invalid : List.of("", "hanks", "hanks@", "@example.com", "hanks@example",
        "hanks@.example.com", "hanks@example.com.", "a@b@example.com")) {
      u.setEmail(invalid);
      assertFalse(u.isEmailValid(), invalid);
    }
  }

  // --- display ---------------------------------------------------------------------------------

  @Test
  public void formattedNameIsLastNameCommaFirstName() {
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);

    assertEquals("Hanks, Tom", u.getFormattedName());
  }

  @Test
  public void formattedNameOmitsTheCommaWhenOneNameIsEmpty() {
    User office = user("", "Office", "Office", KitchenCompanionRole.EXTRA);

    assertEquals("Office", office.getFormattedName());
  }

  @Test
  public void sortForDisplayPutsVipsFirstThenSortsByLastAndFirstName() {
    User evans = user("Chris", "Evans", "CEv", KitchenCompanionRole.USER);
    User streep = user("Meryl", "Streep", "MSt", KitchenCompanionRole.VIP);
    User emmaStone = user("Emma", "Stone", "ESt", KitchenCompanionRole.ADMIN);
    User hanks = user("Tom", "Hanks", "THa", KitchenCompanionRole.VIP);
    User alanStone = user("alan", "stone", "ASt", KitchenCompanionRole.USER);
    List<User> users = new ArrayList<>(List.of(evans, streep, emmaStone, hanks, alanStone));

    User.sortForDisplay(users);

    assertEquals(List.of(hanks, streep, evans, alanStone, emmaStone), users);
  }
}
