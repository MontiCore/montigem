/* (c) https://github.com/MontiCore/monticore */
package umlp.jsweet.extension.gui;

import org.apache.commons.lang3.StringUtils;
import org.jsweet.transpiler.extension.PrinterAdapter;
import umlp.jsweet.extension.imports.RelativePaths;
import umlp.jsweet.extension.util.GUIAdapterUtils;

import javax.lang.model.element.TypeElement;
import java.util.Optional;

/**
 * Imports the manager of the class diagram ({@code cdName}) of hand-written components and
 * directives, if its file belongs to the current build.
 */
public class ManagerImportAdapter extends PrinterAdapter {

  private final GUIAdapterUtils adapterUtils;

  private final RelativePaths relativePaths = new RelativePaths(this);

  public ManagerImportAdapter(PrinterAdapter parentAdapter) {
    super(parentAdapter);
    this.adapterUtils = new GUIAdapterUtils(this, types(), context, util());
  }

  @Override
  public boolean substituteType(TypeElement type) {
    // no type substitution, just adding manager to component classes
    if (adapterUtils.isHWCComponentOrDirective(type)) {
      String cdName = adapterUtils.getAnnotationPropertyValue(type, "cdName", String.class, "");
      if (!cdName.isEmpty()) {
        int lastDot;
        lastDot = cdName.lastIndexOf('.');
        String simpleName = (lastDot == -1) ? cdName : cdName.substring(lastDot + 1);
        String managerName = simpleName + "Manager";
        String managerQName = StringUtils.lowerCase(cdName) + "." + managerName;

        String typeQName = type.getQualifiedName().toString();
        lastDot = typeQName.lastIndexOf('.');
        String typeQ = (lastDot == -1) ? typeQName : typeQName.substring(0, lastDot);
        Optional<String> managerPath = relativePaths.getRelativePath(typeQ, managerQName);
        if (managerPath.isPresent()) {
          adapterUtils.importFromWithModule(managerName, managerPath.get());
        }
      }
    }
    return super.substituteType(type);
  }
}
