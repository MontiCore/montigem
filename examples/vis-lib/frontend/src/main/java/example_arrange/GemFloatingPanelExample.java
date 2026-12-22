/* (c) https://github.com/MontiCore/monticore */
package example_arrange;

import umlp.jsweet.extension.annotation.Component;

import java.util.function.Consumer;

@Component
public class GemFloatingPanelExample extends GemFloatingPanelExampleTOP {

  ////////////////////////////////////////////////////////
  /// 1. Transport: transportPanel, opened by the page ///
  ////////////////////////////////////////////////////////
  @Override
  public Consumer<Void> chooseTrain() {
    return $ -> this.choose("Train");
  }

  @Override
  public Consumer<Void> chooseBike() {
    return $ -> this.choose("Bike");
  }

  @Override
  public Consumer<Void> chooseCar() {
    return $ -> this.choose("Car");
  }

  /**
   * Stores the choice in `transport`, which decides what the panels show, and opens the panel with
   * `transportPanelOpen`: a click on another button has just closed the panel, so the page opens it again.
   */
  protected void choose(String transport) {
    this.setTransport(transport);
    this.setTransportPanelOpen(true);
    this.setStatus("You travel by " + transport.toLowerCase() + ". Next: book the journey in card 2.");
  }

  /** The button "Clear": `transport` is empty again, as at the beginning, and the page closes the panel. */
  @Override
  public Consumer<Void> clearTransport() {
    return $ -> {
      this.setTransport("");
      this.setTransportPanelOpen(false);
      this.setStatus("Nothing is chosen. Start with card 1: how do you travel?");
    };
  }

  /** The "Close" button of the panel: the page closes the panel with its variable `transportPanelOpen`. */
  @Override
  public Consumer<Void> closeTransportPanel() {
    return $ -> this.setTransportPanelOpen(false);
  }

  ///////////////////////////////////////////////////////////////////////////////////////
  /// 2. Booking and 3. Journey: journeyPanel, opened by a left click and by the page ///
  ///////////////////////////////////////////////////////////////////////////////////////
  /** The button "Book" in the card "2. Booking": the page opens the panel of "3. Journey" with `journeyPanelOpen`. */
  @Override
  public Consumer<Void> book() {
    return $ -> {
      this.setJourneyPanelOpen(true);
      this.setJourney("booked");
      this.setStatus("The journey is booked: see the panel in card 3.");
    };
  }

  /** The button "Start the journey" of the panel: the page closes the panel with `journeyPanelOpen`. */
  @Override
  public Consumer<Void> startJourney() {
    return $ -> {
      this.setJourneyPanelOpen(false);
      this.setJourney("started");
      this.setStatus("The journey has started. When you arrive, rate it in card 4.");
    };
  }

  /** The "Close" button of the panel: the page closes the panel with its variable `journeyPanelOpen`. */
  @Override
  public Consumer<Void> closeJourneyPanel() {
    return $ -> this.setJourneyPanelOpen(false);
  }

  /////////////////////////////////////////////////////////////////////////
  /// 4. Feedback: feedbackPanel, opened by a left and by a right click ///
  /////////////////////////////////////////////////////////////////////////
  /**
   * The panel has opened and says by which way of its `openOn`: `"leftClick"` or `"rightClick"`. The page stores
   * the rating that belongs to it in `rating`, which decides what the panel shows.
   */
  @Override
  public Consumer<String> onFeedbackPanelOpened() {
    return way -> {
      if ("rightClick".equals(way)) {
        this.setRating("disliked");
        this.setStatus("Right click: you did not like the journey.");
      } else {
        this.setRating("liked");
        this.setStatus("Left click: you liked the journey.");
      }
    };
  }

  /** The button "Take back" of the panel: `rating` is empty again, and the page closes the panel with `feedbackPanelOpen`. */
  @Override
  public Consumer<Void> takeBackRating() {
    return $ -> {
      this.setRating("");
      this.setFeedbackPanelOpen(false);
      this.setStatus("The rating is taken back.");
    };
  }

  //////////////////////////////////////////////////////////////////////////////////////
  /// Only to keep the page model short                                              ///
  /// Everything below has nothing to do with how a GemFloatingPanel is used.        ///
  /// The page model calls these methods to hide as much unrelated code as possible. ///
  //////////////////////////////////////////////////////////////////////////////////////
  protected static final String GREY = "#9ca3af";
  protected static final String BLUE = "#00549f";
  protected static final String GREEN = "#2e7d32";
  protected static final String RED = "#c62828";

  @Override
  public String transportIcon(String transport) {
    return iconOf(transport);
  }

  @Override
  public String transportColor(String transport) {
    return colorOf(transport);
  }

  @Override
  public String transportSummary(String transport) {
    return "1. Transport: " + (transport.isEmpty() ? "not chosen" : transport.toLowerCase());
  }

  @Override
  public String journeyIcon(String journey) {
    return "started".equals(journey) ? "play_arrow" : "confirmation_number";
  }

  @Override
  public String journeyColor(String journey) {
    switch (journey) {
      case "booked": return BLUE;
      case "started": return GREEN;
      default: return GREY;
    }
  }

  @Override
  public String journeySummary(String journey) {
    return "3. Journey: " + (journey.isEmpty() ? "not booked" : journey);
  }

  @Override
  public String ratingIcon(String rating) {
    switch (rating) {
      case "liked": return "thumb_up";
      case "disliked": return "thumb_down";
      default: return "thumbs_up_down";
    }
  }

  @Override
  public String ratingColor(String rating) {
    switch (rating) {
      case "liked": return GREEN;
      case "disliked": return RED;
      default: return GREY;
    }
  }

  @Override
  public String ratingSummary(String rating) {
    return "4. Feedback: " + (rating.isEmpty() ? "not rated" : rating);
  }

  @Override
  public String transportPanelOpenColor(Boolean open) {
    return dot(open);
  }

  @Override
  public String transportPanelOpenText(Boolean open) {
    return "transportPanelOpen = " + open;
  }

  @Override
  public String journeyPanelOpenColor(Boolean open) {
    return dot(open);
  }

  @Override
  public String journeyPanelOpenText(Boolean open) {
    return "journeyPanelOpen = " + open;
  }

  @Override
  public String feedbackPanelOpenColor(Boolean open) {
    return dot(open);
  }

  @Override
  public String feedbackPanelOpenText(Boolean open) {
    return "feedbackPanelOpen = " + open;
  }

  @Override
  public String transportStateColor(String transport) {
    return dot(!transport.isEmpty());
  }

  @Override
  public String transportStateText(String transport) {
    return "transport = \"" + transport + "\"";
  }

  @Override
  public String ratingStateColor(String rating) {
    return dot(!rating.isEmpty());
  }

  @Override
  public String ratingStateText(String rating) {
    return "rating = \"" + rating + "\"";
  }

  @Override
  public String transportContentIcon(String transport) {
    return iconOf(transport);
  }

  @Override
  public String transportContentColor(String transport) {
    return colorOf(transport);
  }

  @Override
  public String transportContentText(String transport) {
    switch (transport) {
      case "Train": return "By train: relaxed, on rails.";
      case "Bike": return "By bike: healthy, in the fresh air.";
      case "Car": return "By car: flexible, door to door.";
      default: return "Nothing chosen yet.";
    }
  }

  @Override
  public String journeyContentIcon(String transport) {
    return iconOf(transport);
  }

  @Override
  public String journeyContentColor(String transport) {
    return colorOf(transport);
  }

  @Override
  public String journeyContentText(String transport) {
    return transport.isEmpty() ? "No transport chosen yet: see card 1." : "Your journey by " + transport.toLowerCase() + ".";
  }

  @Override
  public String feedbackContentIcon(String rating) {
    return "disliked".equals(rating) ? "thumb_down" : "thumb_up";
  }

  @Override
  public String feedbackContentColor(String rating) {
    return "disliked".equals(rating) ? RED : GREEN;
  }

  @Override
  public String feedbackContentText(String rating) {
    return "disliked".equals(rating) ? "You did not like the journey." : "You liked the journey.";
  }

  @Override
  public String transportDescription() {
    return "**Opens**\n\n" +
        "- when the page sets `transportPanelOpen` to true (`isOpen = transportPanelOpen`). " +
        "The three buttons above do that; the panel opens where you clicked\n" +
        "- not with a click on the card itself (`openOn = [\"page\"]`)\n\n" +
        "**Closes**\n\n" +
        "- when the page sets `transportPanelOpen` to false: the Close button of the panel\n" +
        "- with a click on this card next to the panel (`closeOnComponentClick`). " +
        "A click on another button closes the panel and opens it for that choice\n" +
        "- with the Escape key\n\n" +
        "**Moves**\n\n" +
        "- not at all (`draggable = false`): the header shows no hand\n\n" +
        "**Page variables**\n\n" +
        "- `transportPanelOpen` is passed as `isOpen`. The page sets it to open and close the panel. " +
        "When the user closes the panel, the panel writes false back, so the page needs no handler for that\n" +
        "- `transport` is not passed to the panel. The buttons store their choice in it, " +
        "and the content of the panel has one part for each value. \"Clear\" empties it again and closes the panel";
  }

  @Override
  public String bookingDescription() {
    return "This card has no panel. Its button **Book** belongs to the card \"3. Journey - Opened by a left click " +
        "and by the page\": it books the journey and opens the panel of that card.\n\n" +
        "- **Book** sets the page variable `journeyPanelOpen` to true, and the panel opens (`\"page\"` in `openOn`)\n" +
        "- the button is not part of the card \"3. Journey\", so the panel opens where that card was " +
        "clicked last, or in its upper left corner\n" +
        "- a click on this card does not close the panel of \"3. Journey\" (`closeOnOutsideClick = false`)";
  }

  @Override
  public String journeyDescription() {
    return "**Opens**\n\n" +
        "- with a left click anywhere on this card, at the mouse pointer (`\"leftClick\"` in `openOn`)\n" +
        "- when the page sets `journeyPanelOpen` to true (`\"page\"` in `openOn`, `isOpen = journeyPanelOpen`). " +
        "The button \"Book\" in the card \"2. Booking\" does that\n\n" +
        "**Closes**\n\n" +
        "- when the page sets `journeyPanelOpen` to false: the buttons of the panel\n" +
        "- with a click on this card next to the panel (`closeOnComponentClick`)\n" +
        "- with the Escape key\n" +
        "- not with a click elsewhere on the page (`closeOnOutsideClick = false`)\n\n" +
        "**Moves**\n\n" +
        "- when you drag it at its header (`draggable = true`), but only inside this card (`keepInside = true`)\n\n" +
        "**Page variable**\n\n" +
        "- `journeyPanelOpen` is passed as `isOpen`. The page sets it, and the panel writes it back " +
        "when it opens by a click and when the user closes it";
  }

  @Override
  public String feedbackDescription() {
    return "**Opens**\n\n" +
        "- with a left click anywhere on this card, at the mouse pointer (`\"leftClick\"` in `openOn`)\n" +
        "- with a right click anywhere on this card (`\"rightClick\"` in `openOn`). " +
        "The context menu of the browser is not shown on this card\n\n" +
        "**Closes**\n\n" +
        "- with a left or right click on this card next to the panel (`closeOnComponentClick`). " +
        "That click only closes the panel; the next click opens it again\n" +
        "- when the page sets `feedbackPanelOpen` to false: the button \"Take back\" of the panel\n" +
        "- with the Escape key\n" +
        "- not with a click elsewhere on the page (`closeOnOutsideClick = false`)\n\n" +
        "**Moves**\n\n" +
        "- when you drag it at its header (`draggable = true`), also out of this card (`keepInside = false`)\n\n" +
        "**Page variables**\n\n" +
        "- `feedbackPanelOpen` is passed as `isOpen`. The page never opens the panel with it. The panel writes it " +
        "when it opens and closes, so the page always knows whether the panel is shown\n" +
        "- `rating` is not passed to the panel. The panel calls `opened` with the way it was opened, " +
        "`\"leftClick\"` or `\"rightClick\"`; the handler of the page stores \"liked\" or \"disliked\" in it, " +
        "and the content of the panel has one part for each value";
  }

  protected String iconOf(String transport) {
    switch (transport) {
      case "Train": return "train";
      case "Bike": return "directions_bike";
      case "Car": return "directions_car";
      default: return "help_outline";
    }
  }

  protected String colorOf(String transport) {
    switch (transport) {
      case "Train": return BLUE;
      case "Bike": return GREEN;
      case "Car": return RED;
      default: return GREY;
    }
  }

  protected String dot(boolean set) {
    return set ? GREEN : GREY;
  }
}
