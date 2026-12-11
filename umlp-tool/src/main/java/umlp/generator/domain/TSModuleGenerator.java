/* (c) https://github.com/MontiCore/monticore */
package umlp.generator.domain;

import de.monticore.cdbasis._ast.ASTCDCompilationUnit;
import de.monticore.generating.GeneratorEngine;
import de.monticore.generating.GeneratorSetup;
import de.monticore.generating.templateengine.reporting.Reporting;
import de.monticore.io.paths.MCPath;
import de.se_rwth.commons.Names;
import umlp.generator.AbstractDecorator;

import java.net.URL;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;

/**
 * Generates the {@code package-info.java} of the domain package, which declares the
 * {@code @TSModule} that tells JSweet how to import the domain classes.
 * <p>
 * How the domain classes import each other is configured by
 * {@link UMLPGeneratorConfig#getTSModuleInternal()} (option {@code -ts_module_internal}), e.g., by
 * the Gradle plugins: root-relatively in applications, file-relatively in modules.
 * <p>
 * A hand-written {@code package-info.java} of the domain package replaces the generated one,
 * e.g., for modules whose domain is imported from their npm package.
 */
public class TSModuleGenerator {

  public static final String TEMPLATE = "umlp.tsmodule.PackageInfo";

  public static final String PACKAGE_INFO = "package-info.java";

  protected final GeneratorEngine generatorEngine;

  protected final UMLPGeneratorConfig config;

  public TSModuleGenerator(GeneratorSetup generatorSetup, UMLPGeneratorConfig config) {
    this.generatorEngine = new GeneratorEngine(generatorSetup);
    this.config = config;
  }

  /**
   * Generates the {@code package-info.java} of the package of the domain classes of the given
   * class diagram, unless it is hand-written.
   */
  public void generate(ASTCDCompilationUnit cd, MCPath hwPath) {
    String packageName = AbstractDecorator.getPackageName(cd, AbstractDecorator.DEFAULT_PACKAGE);
    Path packageInfo = Paths.get(Names.getPathFromPackage(packageName), PACKAGE_INFO);
    if (existsHandwrittenFile(hwPath, packageInfo)) {
      return;
    }
    boolean rootRelative =
        config.getTSModuleInternal() == UMLPGeneratorConfig.TSModuleInternal.ROOT_RELATIVE;
    generatorEngine.generate(TEMPLATE, packageInfo, cd, packageName, rootRelative);
  }

  /**
   * Reports the existence check, such that adding or removing the hand-written file triggers
   * the generation again (incremental build).
   */
  protected boolean existsHandwrittenFile(MCPath hwPath, Path file) {
    Optional<URL> hwFile = hwPath.find(file.toString());
    hwFile.flatMap(MCPath::toPath).ifPresent(path -> Reporting.reportUseHandwrittenCodeFile(path, file));
    Reporting.reportHWCExistenceCheck(hwPath, file, hwFile);
    return hwFile.isPresent();
  }
}
