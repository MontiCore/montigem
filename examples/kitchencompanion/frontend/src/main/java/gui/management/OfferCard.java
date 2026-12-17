package gui.management;

import gui.base.Season;
import kitchencompanion.Money;
import kitchencompanion.Offer;
import kitchencompanion.Tally;

import java.util.function.Consumer;

public class OfferCard extends OfferCardTOP {
  @Override
  public Boolean isChristmasSeason() {
    return Season.isChristmasToday();
  }

  @Override
  public String offerTitle(Offer offer) {
    return offer.getName() + ": " + Money.format(offer.getPrice());
  }

  @Override
  public Consumer<Void> addTally(Offer offer) {
    return $ -> {
      getUser().addTally(offer);
      setTallyCount(offer);
      setCanRemove();
    };
  }

  public void setCanRemove() {
    this.setCanRemoveTally(getUser().canRemoveTally(isAdminRights(), getOffer()));
  }

  @Override
  public Consumer<Void> removeTally(Offer offer) {
    return $ -> {
      getUser().removeTally(isAdminRights(), offer);
      setTallyCount(offer);
      setCanRemove();
    };
  }

  public void setTallyCount(Offer offer) {
    int current = Tally.countFor(getUser().getTalliesList(), offer);
    int previous = Tally.countFor(getUser().getPrevTalliesList(), offer);
    if (previous > 0 && current > 0) {
      setCount(previous + " +" + current);
    } else {
      setCount("" + (previous + current));
    }
  }
}
