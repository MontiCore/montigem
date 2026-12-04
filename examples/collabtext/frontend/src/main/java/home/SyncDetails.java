package home;

import def.dom.Element;
import def.dom.HTMLButtonElement;
import def.dom.KeyboardEvent;
import umlp.jsweet.extension.annotation.Component;

import java.util.function.Consumer;

import static def.dom.Globals.document;
import static def.dom.Globals.window;

@Component(styleUrls = {"...config.styleUrls"})
public class SyncDetails extends SyncDetailsTOP {

  @Override
  public Consumer<Void> openDetails() {
    return event -> setDialogOpen(true);
  }

  @Override
  public Consumer<Void> closeDetails() {
    return event -> setDialogOpen(false);
  }

  @Override
  public void setDialogOpen(Boolean open) {
    boolean changed = Boolean.TRUE.equals(open) != Boolean.TRUE.equals(isDialogOpen());
    super.setDialogOpen(open);
    if (changed) {
      window.requestAnimationFrame(time -> {
        if (Boolean.TRUE.equals(isDialogOpen())) {
          focusDialog();
        } else {
          HTMLButtonElement opener = (HTMLButtonElement) document.querySelector(".moreInfoButton button");
          if (opener != null) {
            opener.focus();
          }
        }
      });
    }
  }

  private void focusDialog() {
    Element panel = document.querySelector(".collabSyncPanel");
    if (panel == null) {
      return;
    }
    Element title = panel.querySelector(".syncTitle");
    HTMLButtonElement close = (HTMLButtonElement) panel.querySelector(".closeDetailsButton button");
    title.setAttribute("id", "sync-details-title");
    panel.setAttribute("role", "dialog");
    panel.setAttribute("aria-modal", "true");
    panel.setAttribute("aria-labelledby", "sync-details-title");
    panel.addEventListener("keydown", event -> {
      String key = ((KeyboardEvent) event).key;
      if ("Escape".equals(key)) {
        event.preventDefault();
        close.click();
      } else if ("Tab".equals(key)) {
        event.preventDefault();
        close.focus();
      }
    });
    close.focus();
  }
}
