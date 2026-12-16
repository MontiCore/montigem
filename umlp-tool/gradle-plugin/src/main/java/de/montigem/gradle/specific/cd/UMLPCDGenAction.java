/* (c) https://github.com/MontiCore/monticore */
package de.montigem.gradle.specific.cd;

import de.monticore.gradle.common.AToolAction;
import de.monticore.gradle.internal.isolation.CachedIsolation;

/**
 * (classpath isolated) execution of the UMLPCDGenTool for a Gradle WorkAction.
 */
public abstract class UMLPCDGenAction extends AToolAction {
  protected static final CachedIsolation.WithClassPath isolator = new CachedIsolation.WithClassPath();

  @Override
  protected void doRun(String[] args) {
    final String prefix = "[" + getParameters().getProgressName().get() + "] ";
    isolator.executeInClassloader(UMLPCDGenToolInvoker.class.getName(), "run",
        args, prefix, getParameters().getExtraClasspathElements());
  }
}
