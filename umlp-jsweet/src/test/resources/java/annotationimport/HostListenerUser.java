/* (c) https://github.com/MontiCore/monticore */
package annotationimport;

/**
 * Uses the hand-written annotation HostListener, which lies in the same source directory.
 */
public class HostListenerUser {

  public String message = "";

  @HostListener(eventName = "document:mousemove", args = { "$event" })
  public void onMouseMove(Object event) {
    this.message = "mouse was moved";
  }
}
