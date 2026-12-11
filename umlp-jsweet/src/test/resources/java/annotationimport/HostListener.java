/* (c) https://github.com/MontiCore/monticore */
package annotationimport;

import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/**
 * Hand-written Java counterpart of Angular's HostListener decorator
 * (like examples/loading-test/frontend/src/main/java/test_gui/HostListener.java).
 * No TypeScript is generated for it, it is imported from @angular/core.
 */
@Target(value = { ElementType.METHOD })
@umlp.jsweet.extension.annotation.DecoratorNoObj()
@umlp.jsweet.extension.annotation.AnnotationModule("@angular/core")
public @interface HostListener {

  String eventName();

  String[] args() default {};
}
