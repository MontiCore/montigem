/* (c) https://github.com/MontiCore/monticore */
package de.montigem.gradle.specific.cd;

import de.monticore.gradle.common.AToolAction;
import de.monticore.gradle.common.MCAllFilesTask;

import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Runs a config template of the CDGen tool (the decorator based generator of CD4Analysis) on UMLP models,
 * e.g. cd2python.Gem2Py for the python client.
 * The decorators and templates of the config template are added to the extraClasspathElements.
 */
public abstract class UMLPCDGenTask extends MCAllFilesTask {

  public UMLPCDGenTask() {
    super("UMLPCDGen", null);
  }

  @Override
  protected List<String> createArgList(Function<Path, String> handlePath) {
    List<String> args = super.createArgList(handlePath);
    args.add("--class2mc"); // UMLP models use java types
    return args;
  }

  @Override
  protected Consumer<String[]> getRunMethod() {
    return UMLPCDGenToolInvoker::run;
  }

  @Override
  protected Class<? extends AToolAction> getToolAction() {
    return UMLPCDGenAction.class;
  }
}
