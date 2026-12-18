package gui.management;

import gui.base.Season;
import kitchencompanion.User;
import kitchencompanion.UserFilter;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class AlphabetSearch extends AlphabetSearchTOP {
  private static final String[] ALPHABET = {
      "A", "B", "C", "D", "E", "F", "G",
      "H", "I", "J", "K", "L", "M", "N",
      "O", "P", "Q", "R", "S", "T", "U",
      "V", "W", "X", "Y", "Z"
  };
  private List<String> list;
  private int enabledLettersGeneration;

  @Override
  public List<String> getAlphabet() {
    if (list == null) {
      list = new ArrayList<>();
      for (String s : ALPHABET) {
        list.add(s);
      }
    }
    return list;
  }
  
  @Override
  public Consumer<Void> select(String str) {
    return $ -> report(str);
  }

  @Override
  public Consumer<Void> clearSelection() {
    return $ -> report("");
  }

  private void report(String letter) {
    if (getOnSelect() != null) {
      getOnSelect().accept(letter);
    }
  }


  @Override
  public void setUserOrOffer(Boolean val) {
    super.setUserOrOffer(val);
    updateEnabledLetters();
  }

  @Override
  public void setUser(User val) {
    super.setUser(val);
    updateEnabledLetters();
  }

  private void updateEnabledLetters() {
    int generation = ++enabledLettersGeneration;
    String letters = computeEnabledLetters();
    if (generation == enabledLettersGeneration) {
      setEnabledLetters(letters);
    }
  }

  private String computeEnabledLetters() {
    if (isUserOrOffer()) {
      return UserFilter.userInitials();
    }
    if (getUser() != null) {
      return UserFilter.visibleOfferInitials(getUser());
    }
    return UserFilter.offerInitials();
  }

  @Override
  public Boolean getDisabled(String str) {
    if (str.equals(getSelectedLetter())) {
      return true;
    }
    if (getEnabledLetters() == null) {
      return false;
    }
    return !UserFilter.hasInitial(getEnabledLetters(), str);
  }
  
  @Override
  public Boolean isDisabled() {
    return getSelectedLetter() == null || getSelectedLetter().isEmpty();
  }

  @Override
  public Boolean isWinterSeason() {
    return Season.isWinterToday();
  }
}
