/* (c) https://github.com/MontiCore/monticore */
package umlp.generator.gui;

import de.monticore.generating.GeneratorSetup;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;


public class JSweetConfigGeneratorTest {

  @Test
  public void testGenerate() throws IOException {
    GeneratorSetup gs = new GeneratorSetup();
    gs.setOutputDirectory(new File("target/generated-test-sources/jsweet/"));
    JSweetConfigGenerator generator = new JSweetConfigGenerator(gs);
    generator.generateWithDomain("target/generated-test-sources/jsweet/", true, Collections.emptyList());

    File json = new File("target/generated-test-sources/jsweet/jsweetconfig.json");
    assertTrue(json.exists());
    // the domain classes are imported as declared by the @TSModule of their package,
    // no domain-specific import adapter is needed
    String config = Files.readString(json.toPath());
    assertTrue(config.contains("umlp.jsweet.extension.UMLPAdapter"), config);
    assertFalse(config.contains("ImportAdapter"), config);
  }

}
