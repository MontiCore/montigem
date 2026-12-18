/* (c) https://github.com/MontiCore/monticore */
package example_arrange;

import umlp.jsweet.extension.annotation.Component;

import java.util.function.Consumer;

@Component
public class GemTreeNodeExample extends GemTreeNodeExampleTOP {

  /** Click handler of a person's tree node: greets the person in the text above the tree. */
  @Override
  public Consumer<Void> sayHello(String name) {
    return $ -> this.setGreeting("Hello, " + name + "!");
  }
}
