package gui.management;

import kitchencompanion.Offer;
import kitchencompanion.Tally;
import kitchencompanion.User;
import kitchencompanion.UserFilter;

import java.util.List;
import java.util.function.Consumer;

public class OfferOverview extends OfferOverviewTOP {

  @Override
  public void init() {
    super.init();
    getUser().fillTallies();
    getUser().endPurchase();
    getUser().sortPrevTallies();
  }

  @Override
  public Boolean search(Offer offer) {
    return UserFilter.matchesOffer(getSearchLetter(), offer) && getUser().isOfferVisible(offer);
  }
  
  @Override
  public Consumer<Void> tallyChanged() {
    return $ -> setConfirmMode(hasCurrentPurchase());
  }

  private boolean hasCurrentPurchase() {
    for (Tally t : getUser().getTalliesList()) {
      if (t.getCount() > 0) {
        return true;
      }
    }
    return false;
  }

  @Override
  public Consumer<String> selectLetter() {
    return letter -> setSearchLetter(letter);
  }

  @Override
  public List<Offer> getOfferList(User user) {
    if (user.hasOrderedTallies() || user.getReceiptsList().isEmpty()) {
      return Tally.offersInStockFirst(user.getPrevTalliesList());
    }
    return Tally.offersInStockFirst(user.getReceiptsList().get(0).getPastTalliesList());
  }

  @Override
  public String getTargetAddress(User user) {
    return "/gui/management/Subtotal/" + user.getGemId();
  }

  public Boolean isInStock(Offer offer) {
    return offer.isInStock();
  }

  @Override
  public void destroy() {
    if (getUser() != null) {
      getUser().endPurchase();
    }
    super.destroy();
  }

  @Override
  public Boolean isRemovable(Offer offer) {
    return getUser() != null && getUser().canRemoveTally(false, offer);
  }

  @Override
  public String getTallyCount(Offer offer) {
    return String.valueOf(Tally.countFor(getUser().getPrevTalliesList(), offer));
  }
}
