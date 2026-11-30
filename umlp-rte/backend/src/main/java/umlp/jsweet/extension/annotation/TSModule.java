/* (c) https://github.com/MontiCore/monticore */
package umlp.jsweet.extension.annotation;

import java.lang.annotation.*;

/**
 * Tells how the annotated types are imported in the generated TypeScript code.
 * <p>
 * On a package (in its {@code package-info.java}), it applies to all types of the
 * package and of its subpackages, unless a type or a nearer package declares its own.
 * The annotated package (for an annotated type: its package) is the scope of the module.
 * <p>
 * Types outside the scope (consumers) import from {@link #value()}. Types within the scope
 * import each other as given by {@link #internal()}. Types whose file belongs to the current
 * build are always imported file-relatively, except for {@code ROOT_RELATIVE} imports within the
 * scope (thus, a library never imports from its own npm package).
 * <p>
 * A root-relative path is {@link #root()} followed by the path of the type relative to the
 * scope, e.g., {@code domain.commands.Club_setName} with scope {@code domain} and root
 * {@code @domain} is imported from {@code @domain/commands/Club_setName}.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ ElementType.PACKAGE, ElementType.TYPE })
@Documented
public @interface TSModule {
  /**
   * The module consumers import from, e.g. {@code @umlp/basic}, or {@code ""} for
   * root-relative paths per type.
   */
  String value() default "";

  /**
   * How the types within the scope import each other.
   */
  Style internal() default Style.FILE_RELATIVE;

  /**
   * The root of root-relative paths, which replaces the scope, e.g. {@code @domain}.
   * {@code ""} stands for the path of the scope, e.g. {@code domain} for scope {@code domain}.
   */
  String root() default "";

  enum Style {
    /** e.g. {@code './../Club'}, if the file of the type belongs to the current build */
    FILE_RELATIVE,
    /** e.g. {@code 'domain/Club'}, see {@link #root()} */
    ROOT_RELATIVE
  }
}
