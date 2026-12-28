/* (c) https://github.com/MontiCore/monticore */
package observer;

import umlp.jsweet.extension.annotation.ObserverRegistrationParams;

class PanelTOP {

  String _name = "";

  boolean _open = false;

  String getName() {
    return _name;
  }

  boolean isOpen() {
    return _open;
  }

  int getSize() {
    return 0;
  }
}

public class InheritedStateVariables extends PanelTOP {

  @ObserverRegistrationParams
  String label() {
    return isOpen() ? getName() : "" + getSize();
  }
}
