/* (c) https://github.com/MontiCore/monticore */
package umlp.jsweet.extension.imports;

import org.jsweet.JSweetConfig;
import org.jsweet.transpiler.ModuleImportDescriptor;
import org.jsweet.transpiler.extension.PrinterAdapter;
import org.jsweet.transpiler.model.CompilationUnitElement;
import org.jsweet.transpiler.model.ImportElement;
import umlp.jsweet.extension.common.AbstractAdapter;

import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import java.util.Optional;

import static umlp.jsweet.extension.util.GUIAdapterUtils.AMODULE_ANNOTATION;

/**
 * Decides from where types are imported. The module of a type is declared by {@code @TSModule},
 * either on the type or on one of its enclosing packages (in a {@code package-info.java}), e.g.,
 * {@code @TSModule("@umlp/basic")} on {@code mc.fenix.basic}. In this order:
 * <ol>
 *   <li>Annotation types are imported from their {@code @AnnotationModule}.</li>
 *   <li>{@code @Erased} types are transpiled by no build, so the other adapters (and JSweet)
 *   decide, i.e., they are not imported.</li>
 *   <li>Types imported from within their own module, which declares
 *   {@code internal = ROOT_RELATIVE}, are imported root-relatively.</li>
 *   <li>Types whose file belongs to the current build (see {@link RelativePaths}) are imported
 *   file-relatively, also from outside their module: a library never imports from its own npm
 *   package, even in classes outside its annotated packages. So are types of the importer's own
 *   module, also if another build of the module transpiles them (e.g., the domain of a library,
 *   imported by its GUI components). A module comprises the packages that declare its name.</li>
 *   <li>Other types with a {@code @TSModule} are imported from the module, or root-relatively if
 *   the module has no name.</li>
 *   <li>Otherwise, the other adapters (and JSweet) decide.</li>
 * </ol>
 */
public class TSModuleImportAdapter extends AbstractAdapter {

  protected final TSModules tsModules = new TSModules(this);

  protected final RelativePaths relativePaths = new RelativePaths(this);

  public TSModuleImportAdapter(PrinterAdapter parentAdapter) {
    super(parentAdapter);
    // print imported types by their simple name; generic types are left to JSweet,
    // as a type mapping replaces the type including its type arguments
    addTypeMapping(
        (TypeMirror type) -> {
          Element element = types().asElement(type);
          if (element instanceof TypeElement typeElement
              && typeElement.getTypeParameters().isEmpty()
              && findExternalTSModule(typeElement).isPresent()) {
            return typeElement.getSimpleName().toString();
          }
          return null;
        }
    );
  }

  @Override
  public String needsImport(ImportElement importElement, String qualifiedName) {
    TypeElement importedType = importElement.getImportedType();
    if (importedType != null && tsModules.find(importedType)
        .filter(ref -> !tsModules.isInternal(ref) || ref.internalRootRelative()).isPresent()) {
      return getRootRelativeName(importedType);
    }
    return super.needsImport(importElement, qualifiedName);
  }

  @Override
  public ModuleImportDescriptor getModuleImportDescriptor(
      CompilationUnitElement currentCompilationUnit, String importedName,
      TypeElement importedClass) {
    // 1., 2., 3., 5. and 6.
    ModuleImportDescriptor declared =
        getDeclaredModuleImportDescriptor(currentCompilationUnit, importedName, importedClass);
    // 4. (overrides 5. and 6.)
    if ((belongsToThisBuild(importedClass) || isInternalFileRelative(importedClass))
        && !tsModules.isInternalRootRelative(importedClass)) {
      Optional<String> path = relativePaths.find(
          currentCompilationUnit.getPackage().getQualifiedName().toString(),
          importedClass.getQualifiedName().toString());
      if (path.isPresent()) {
        return new ModuleImportDescriptor(false,
            (PackageElement) importedClass.getEnclosingElement(), importedName,
            path.get(), importedClass);
      }
    }
    return declared;
  }

  /**
   * The import as declared by {@code @AnnotationModule} or {@code @TSModule}, else as decided by
   * the other adapters.
   */
  protected ModuleImportDescriptor getDeclaredModuleImportDescriptor(
      CompilationUnitElement currentCompilationUnit, String importedName,
      TypeElement importedClass) {
    if (getContext().hasAnnotationType(importedClass, AMODULE_ANNOTATION)) {
      // Similar to @Module, just for annotations
      return new ModuleImportDescriptor(false,
          (PackageElement) importedClass.getEnclosingElement(), importedName,
          getContext().getAnnotationValue(importedClass, AMODULE_ANNOTATION, String.class, "##missing##"), importedClass);
    }
    Optional<TSModules.Ref> tsModule = tsModules.find(importedClass);
    if (tsModule.isPresent() && !isErased(importedClass)) {
      TSModules.Ref ref = tsModule.get();
      boolean internal = tsModules.isInternal(ref);
      if (!internal && !ref.module().isEmpty()) {
        return new ModuleImportDescriptor(false,
            (PackageElement) importedClass.getEnclosingElement(), importedName,
            ref.module(), importedClass);
      }
      if (!internal || ref.internalRootRelative()) {
        // root-relative paths point to the transpiled type itself; types that are not
        // transpiled (e.g., erased ones) are not imported, as decided by the other adapters
        if (super.getModuleImportDescriptor(currentCompilationUnit, importedName, importedClass) == null) {
          return null;
        }
        return new ModuleImportDescriptor(false,
            (PackageElement) importedClass.getEnclosingElement(), importedName,
            ref.getRootRelativePath(importedClass), importedClass);
      }
    }
    return super.getModuleImportDescriptor(currentCompilationUnit, importedName, importedClass);
  }

  /**
   * Whether the type is transpiled with the current sources. Erased classes (e.g., backend-only
   * helpers) and classes excluded from the sources (e.g., *ServerApplication) are not transpiled,
   * thus there is nothing to import. Neither are annotations (see {@code @AnnotationModule}).
   * Sources excluded from transpilation (e.g., the domain sources in the GUI build, which only
   * resolve the types) are transpiled by another build.
   */
  protected boolean belongsToThisBuild(TypeElement type) {
    return util().isSourceElement(type)
        && !getContext().isExcludedSourcePath(util().getSourceFilePath(type))
        && type.getKind() != ElementKind.ANNOTATION_TYPE
        && !isErased(type);
  }

  /**
   * Whether the type belongs to the module of the compilation unit currently printed, whose types
   * import each other file-relatively, also if the type is transpiled by another build of the
   * module (e.g., the domain of a library, imported by its GUI components). Erased types are
   * transpiled by no build of the module.
   */
  protected boolean isInternalFileRelative(TypeElement type) {
    return !isErased(type) && tsModules.find(type)
        .filter(ref -> !ref.internalRootRelative() && tsModules.isInternal(ref))
        .isPresent();
  }

  /**
   * Whether the type is {@code @Erased}, i.e., not transpiled at all.
   */
  protected boolean isErased(TypeElement type) {
    return getContext().hasAnnotationType(type, JSweetConfig.ANNOTATION_ERASED);
  }

  /**
   * The {@code @TSModule} of the given type, unless the type belongs to the same module as the
   * compilation unit currently printed.
   */
  protected Optional<TSModules.Ref> findExternalTSModule(TypeElement type) {
    return tsModules.find(type).filter(ref -> !tsModules.isInternal(ref));
  }
}
