package kitchencompanion;

import kitchencompanion.test_infrastructure.KitchenCompanionMockTestSetup;
import org.junit.jupiter.api.Test;
import umlp.test_rte.ClientSetup;

import java.util.Arrays;
import java.util.List;

import static kitchencompanion.KitchenCompanionTestData.offer;
import static kitchencompanion.KitchenCompanionTestData.tally;
import static kitchencompanion.KitchenCompanionTestData.user;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Filters behind the alphabet search of the kitchen and offer pages.
 */
public class UserFilterTest extends KitchenCompanionMockTestSetup {

  public UserFilterTest() {
    super(ClientSetup.of(0));
  }

  @Test
  public void emptyOrMissingLetterMatchesEveryUserOfTheRole() {
    User hanks = user("Tom", "Hanks", "THa", KitchenCompanionRole.VIP);

    assertTrue(UserFilter.matchesUser("", hanks, KitchenCompanionRole.VIP));
    assertTrue(UserFilter.matchesUser(null, hanks, KitchenCompanionRole.VIP));
    assertFalse(UserFilter.matchesUser("", hanks, KitchenCompanionRole.USER));
  }

  @Test
  public void letterMatchesNicknameOrLastNameIgnoringCase() {
    User hanks = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);

    assertTrue(UserFilter.matchesUser("T", hanks, KitchenCompanionRole.USER));
    assertTrue(UserFilter.matchesUser("h", hanks, KitchenCompanionRole.USER));
    assertFalse(UserFilter.matchesUser("O", hanks, KitchenCompanionRole.USER));
  }

  @Test
  public void userPanelAlsoListsAdmins() {
    User admin = user("Denzel", "Washington", "DWa", KitchenCompanionRole.ADMIN);

    assertTrue(UserFilter.matchesUser("", admin, KitchenCompanionRole.USER));
    assertTrue(UserFilter.matchesUser("", admin, KitchenCompanionRole.ADMIN));
  }

  @Test
  public void userPanelAlsoListsExtras() {
    User office = user("", "Office", "Office", KitchenCompanionRole.EXTRA);

    assertTrue(UserFilter.matchesUser("", office, KitchenCompanionRole.USER));
    assertTrue(UserFilter.matchesUser("O", office, KitchenCompanionRole.USER));
    assertFalse(UserFilter.matchesUser("", office, KitchenCompanionRole.HIWI));
  }

  // extras share the user panel but stay below the ordinary users, each group keeping its order
  @Test
  public void userPanelListsExtrasAfterTheOtherUsers() {
    User guest = user("", "Guest", "Guest", KitchenCompanionRole.EXTRA);
    User hanks = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    User office = user("", "Office", "Office", KitchenCompanionRole.EXTRA);
    User admin = user("Denzel", "Washington", "DWa", KitchenCompanionRole.ADMIN);
    List<User> displayOrder = Arrays.asList(guest, hanks, office, admin);

    assertEquals(Arrays.asList(hanks, admin, guest, office),
        UserFilter.inPanelOrder(displayOrder, KitchenCompanionRole.USER));
  }

  // the panel asks for its order before the user list has arrived from the backend
  @Test
  public void panelOrderOfMissingListIsEmpty() {
    assertTrue(UserFilter.inPanelOrder(null, KitchenCompanionRole.USER).isEmpty());
  }

  @Test
  public void otherPanelsKeepTheDisplayOrder() {
    User guest = user("", "Guest", "Guest", KitchenCompanionRole.EXTRA);
    User pugh = user("Florence", "Pugh", "FPu", KitchenCompanionRole.HIWI);
    List<User> displayOrder = Arrays.asList(guest, pugh);

    assertEquals(displayOrder, UserFilter.inPanelOrder(displayOrder, KitchenCompanionRole.HIWI));
  }

  @Test
  public void otherRolesOnlyMatchThemselves() {
    User vip = user("Meryl", "Streep", "MSt", KitchenCompanionRole.VIP);
    User hiwi = user("Florence", "Pugh", "FPu", KitchenCompanionRole.HIWI);
    User office = user("", "Office", "Office", KitchenCompanionRole.EXTRA);

    assertFalse(UserFilter.matchesUser("", vip, KitchenCompanionRole.USER));
    assertFalse(UserFilter.matchesUser("", vip, KitchenCompanionRole.HIWI));
    assertTrue(UserFilter.matchesUser("", hiwi, KitchenCompanionRole.HIWI));
    assertFalse(UserFilter.matchesUser("", hiwi, KitchenCompanionRole.USER));
    assertTrue(UserFilter.matchesUser("O", office, KitchenCompanionRole.EXTRA));
    assertFalse(UserFilter.matchesUser("O", office, KitchenCompanionRole.VIP));
  }

  @Test
  public void matchesOfferByNamePrefix() {
    Offer coffee = offer("Kaffee", 0.25);

    assertTrue(UserFilter.matchesOffer("", coffee));
    assertTrue(UserFilter.matchesOffer(null, coffee));
    assertTrue(UserFilter.matchesOffer("k", coffee));
    assertFalse(UserFilter.matchesOffer("W", coffee));
  }

  // the letter bar collects the first letters of all names in one pass instead of scanning every
  // user once per letter (26 passes), then only looks each letter up with hasInitial
  @Test
  public void userInitialsCoverFirstAndLastNamesOfAllUsersOnce() {
    user("Tom", "Hanks", "THa", KitchenCompanionRole.VIP);
    user("Meryl", "Streep", "MSt", KitchenCompanionRole.USER);
    user("tim", "Smith", "TSm", KitchenCompanionRole.USER);
    String initials = UserFilter.userInitials();

    // each initial once, independent of the order the users are listed in
    assertEquals("hmst", sortedChars(initials));
    assertTrue(UserFilter.hasInitial(initials, "T"));
    assertTrue(UserFilter.hasInitial(initials, "h"));
    assertTrue(UserFilter.hasInitial(initials, "S"));
    assertFalse(UserFilter.hasInitial(initials, "Q"));
  }

  @Test
  public void hasInitialIsFalseForMissingInitialsOrLetter() {
    assertFalse(UserFilter.hasInitial(null, "A"));
    assertFalse(UserFilter.hasInitial("abc", ""));
    assertFalse(UserFilter.hasInitial("abc", null));
  }

  @Test
  public void offerInitialsIgnoreOffersOutOfStock() {
    offer("Kaffee", 0.25, true, ProductType.DRINK);
    offer("Mate", 1.0, false, ProductType.DRINK);
    String initials = UserFilter.offerInitials();

    assertTrue(UserFilter.hasInitial(initials, "K"));
    assertFalse(UserFilter.hasInitial(initials, "M"));
    assertFalse(UserFilter.hasInitial(initials, "Z"));
  }

  @Test
  public void offerOutOfStockIsOnlyVisibleToUsersWhoTookItThisMonth() {
    Offer kaffee = offer("Kaffee", 0.25, true, ProductType.DRINK);
    Offer mate = offer("Mate", 1.0, false, ProductType.DRINK);
    User took = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    took.addPrevTallies(tally(mate, 2));
    User didNot = user("Chris", "Evans", "CEv", KitchenCompanionRole.USER);
    didNot.addPrevTallies(tally(mate, 0));

    assertTrue(took.isOfferVisible(kaffee));
    assertTrue(took.isOfferVisible(mate));
    assertTrue(didNot.isOfferVisible(kaffee));
    assertFalse(didNot.isOfferVisible(mate));
  }

  @Test
  public void tallyFromTheCurrentPurchaseAlsoKeepsTheOfferVisible() {
    Offer mate = offer("Mate", 1.0, false, ProductType.DRINK);
    User u = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    u.addTallies(tally(mate, 1));
    u.addPrevTallies(tally(mate, 0));

    assertTrue(u.isOfferVisible(mate));
  }

  @Test
  public void letterSearchEnablesALetterOnlyForOffersTheUserCanSee() {
    offer("Kaffee", 0.25, true, ProductType.DRINK);
    Offer mate = offer("Mate", 1.0, false, ProductType.DRINK);
    User took = user("Tom", "Hanks", "THa", KitchenCompanionRole.USER);
    took.addPrevTallies(tally(mate, 1));
    User didNot = user("Chris", "Evans", "CEv", KitchenCompanionRole.USER);

    assertTrue(UserFilter.hasInitial(UserFilter.visibleOfferInitials(took), "M"));
    assertFalse(UserFilter.hasInitial(UserFilter.visibleOfferInitials(didNot), "M"));
    assertTrue(UserFilter.hasInitial(UserFilter.visibleOfferInitials(didNot), "K"));
    assertFalse(UserFilter.hasInitial(UserFilter.visibleOfferInitials(took), "Z"));
  }

  private static String sortedChars(String value) {
    char[] chars = value.toCharArray();
    Arrays.sort(chars);
    return new String(chars);
  }
}
