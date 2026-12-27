/* (c) https://github.com/MontiCore/monticore */
package umlp.jsweet.extension.imports;

import org.jsweet.transpiler.extension.PrinterAdapter;

import javax.lang.model.element.Element;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static umlp.jsweet.extension.util.GUIAdapterUtils.TS_MODULE_ANNOTATION;

/**
 * Looks up the {@code @TSModule} declarations, for the import adapters.
 */
public class TSModules {

  /** value of {@code TSModule.Style} for root-relative internal imports */
  protected static final String ROOT_RELATIVE = "ROOT_RELATIVE";

  /**
   * A {@code @TSModule} declaration.
   *
   * @param module               the module consumers import from, empty for root-relative paths
   * @param javaScope            the Java package whose types (including subpackages) belong to it
   * @param internalRootRelative whether the types within the scope import each other root-relatively
   * @param root                 the root of root-relative paths, empty for the path of the scope
   */
  public record Ref(String module, String javaScope, boolean internalRootRelative, String root) {

    /**
     * The root followed by the path of the type relative to the scope,
     * e.g., {@code domain/commands/Club_setName}.
     */
    public String getRootRelativePath(TypeElement type) {
      String rootPath = root.isEmpty() ? javaScope.replace('.', '/') : root;
      String qualifiedName = type.getQualifiedName().toString();
      String relativeName = javaScope.isEmpty()
          ? qualifiedName
          : qualifiedName.substring(javaScope.length() + 1);
      String relativePath = relativeName.replace('.', '/');
      return rootPath.isEmpty() ? relativePath : rootPath + "/" + relativePath;
    }
  }

  protected final PrinterAdapter adapter;

  protected final Map<PackageElement, Optional<Ref>> modulesByPackage = new HashMap<>();

  public TSModules(PrinterAdapter adapter) {
    this.adapter = adapter;
  }

  /**
   * The {@code @TSModule} of the type itself, or else of its nearest enclosing package.
   * The scope of a module declared on a type is the type's package.
   */
  public Optional<Ref> find(TypeElement type) {
    PackageElement typePackage = adapter.util().getParentElement(type, PackageElement.class);
    if (typePackage == null) {
      return Optional.empty();
    }
    if (adapter.getContext().hasAnnotationType(type, TS_MODULE_ANNOTATION)) {
      return Optional.of(createRef(type, typePackage.getQualifiedName().toString()));
    }
    return find(typePackage);
  }

  /**
   * The {@code @TSModule} of the package or of its nearest enclosing package.
   */
  public Optional<Ref> find(PackageElement typePackage) {
    return modulesByPackage.computeIfAbsent(typePackage, this::searchEnclosingPackages);
  }

  protected Optional<Ref> searchEnclosingPackages(PackageElement typePackage) {
    for (PackageElement pkg = typePackage; pkg != null; pkg = adapter.util().getParentPackage(pkg)) {
      if (adapter.getContext().hasAnnotationType(pkg, TS_MODULE_ANNOTATION)) {
        return Optional.of(createRef(pkg, pkg.getQualifiedName().toString()));
      }
    }
    return Optional.empty();
  }

  /**
   * @return whether the compilation unit currently printed belongs to the given module, i.e., its
   * package is in the scope of the module, or its package declares the same named module (e.g.,
   * the domain and the GUI components of a library both declare {@code @montigem/dashboard})
   */
  public boolean isInternal(Ref ref) {
    PackageElement importer = adapter.getCompilationUnit().getPackage();
    if (isInScope(importer.getQualifiedName().toString(), ref.javaScope())) {
      return true;
    }
    return !ref.module().isEmpty()
        && find(importer).filter(own -> own.module().equals(ref.module())).isPresent();
  }

  /**
   * @return whether the type is imported root-relatively from within its own module into the
   * compilation unit currently printed
   */
  public boolean isInternalRootRelative(TypeElement type) {
    return find(type).filter(ref -> ref.internalRootRelative() && isInternal(ref)).isPresent();
  }

  protected Ref createRef(Element annotated, String javaScope) {
    return new Ref(
        getProperty(annotated, "value", ""),
        javaScope,
        ROOT_RELATIVE.equals(getProperty(annotated, "internal", "")),
        getProperty(annotated, "root", ""));
  }

  /**
   * The value of the given property of the {@code @TSModule} of the element, as a string
   * (the constant's name for enum values). The property must be named: with several properties,
   * JSweet otherwise returns whichever value is set first.
   */
  protected String getProperty(Element annotated, String property, String defaultValue) {
    Object value = adapter.getContext().getAnnotationValue(
        annotated, TS_MODULE_ANNOTATION, property, Object.class, null);
    if (value == null) {
      return defaultValue;
    }
    if (value instanceof VariableElement enumConstant) {
      return enumConstant.getSimpleName().toString();
    }
    return value.toString();
  }

  /**
   * @return whether the package {@code pkg} is {@code scope} or nested in it
   */
  public static boolean isInScope(String pkg, String scope) {
    return pkg.equals(scope) || pkg.startsWith(scope + ".");
  }
}
