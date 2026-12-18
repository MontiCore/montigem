package kitchencompanion;

import java.util.ArrayList;
import java.util.List;

/**
 * Filter predicates for the alphabet search.
 */
public class UserFilter {
  
  public static Boolean matchesUser(String letter, User user, KitchenCompanionRole role) {
    if (!hasRole(user, role)) {
      return false;
    }
    String prefix = normalize(letter);
    return prefix.isEmpty()
        || startsWith(user.getNickname(), prefix)
        || startsWith(user.getLastName(), prefix);
  }

  public static Boolean matchesOffer(String letter, Offer offer) {
    String prefix = normalize(letter);
    return prefix.isEmpty() || startsWith(offer.getName(), prefix);
  }
  
  public static String userInitials() {
    String initials = "";
    for (User user : KitchenCompanionManager.getUserList()) {
      initials = addInitial(initials, user.getName());
      initials = addInitial(initials, user.getLastName());
    }
    return initials;
  }

  public static String offerInitials() {
    String initials = "";
    for (Offer offer : KitchenCompanionManager.getOfferList()) {
      if (offer.isInStock()) {
        initials = addInitial(initials, offer.getName());
      }
    }
    return initials;
  }

  public static String visibleOfferInitials(User user) {
    String initials = "";
    for (Offer offer : KitchenCompanionManager.getOfferList()) {
      if (user.isOfferVisible(offer)) {
        initials = addInitial(initials, offer.getName());
      }
    }
    return initials;
  }

  public static Boolean hasInitial(String initials, String letter) {
    String prefix = normalize(letter);
    return initials != null && !prefix.isEmpty() && initials.contains(prefix.substring(0, 1));
  }

  private static String addInitial(String initials, String value) {
    if (value == null || value.isEmpty()) {
      return initials;
    }
    String initial = value.toLowerCase().substring(0, 1);
    return initials.contains(initial) ? initials : initials + initial;
  }

  public static List<User> inPanelOrder(List<User> users, KitchenCompanionRole role) {
    List<User> ordered = new ArrayList<>();
    if (users == null) {
      return ordered;
    }
    List<User> extras = new ArrayList<>();
    for (User user : users) {
      if (role == KitchenCompanionRole.USER && user.getRole() == KitchenCompanionRole.EXTRA) {
        extras.add(user);
      } else {
        ordered.add(user);
      }
    }
    ordered.addAll(extras);
    return ordered;
  }

  private static boolean hasRole(User user, KitchenCompanionRole role) {
    if (role == KitchenCompanionRole.USER) {
      return user.getRole() == KitchenCompanionRole.USER
          || user.getRole() == KitchenCompanionRole.ADMIN
          || user.getRole() == KitchenCompanionRole.EXTRA;
    }
    return user.getRole() == role;
  }

  private static String normalize(String letter) {
    if (letter == null) {
      return "";
    }
    return letter.toLowerCase();
  }

  private static boolean startsWith(String value, String lowerCasePrefix) {
    return value != null && value.toLowerCase().startsWith(lowerCasePrefix);
  }
}
