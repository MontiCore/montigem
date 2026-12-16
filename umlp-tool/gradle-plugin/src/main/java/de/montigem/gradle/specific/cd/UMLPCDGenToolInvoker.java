/* (c) https://github.com/MontiCore/monticore */
package de.montigem.gradle.specific.cd;

import de.monticore.gradle.common.GradleLog;
import umlp.cdgen.UMLPCDGenTool;

public class UMLPCDGenToolInvoker {
  public static void run(String[] args) {
    GradleLog.init();
    UMLPCDGenTool.gradleMain(args);
  }
}
