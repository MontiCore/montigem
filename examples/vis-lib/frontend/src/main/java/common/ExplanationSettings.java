/* (c) https://github.com/MontiCore/monticore */
package common;

import jsweet.lang.Replace;

/**
 * Remembers in the browser's localStorage which explanation texts the user has hidden.
 *
 * There is a global setting ("hide all" / "show all", from the navigation bar) and a setting
 * per explanation (from the explanation itself), which overrides the global one. Changing the
 * global setting resets all per-explanation settings.
 *
 * Every change is announced with the window event {@value #CHANGED_EVENT}, so explanations
 * that are already shown update immediately (see MarkdownFile).
 */
public class ExplanationSettings {

  /** Window event sent after a setting changed. */
  public static final String CHANGED_EVENT = "vislib-explanations-changed";

  // Keys: 'vislib.explanations.allHidden' = 'true'/'false' and 'vislib.explanation.<path>' = 'hidden'/'shown'

  /** Whether the explanation with the given path is hidden. */
  @Replace("const own = localStorage.getItem('vislib.explanation.' + path); " +
           "if (own != null) return own === 'hidden'; " +
           "return localStorage.getItem('vislib.explanations.allHidden') === 'true';")
  public static boolean isHidden(String path) {
    return false;
  }

  /** Hides or shows the explanation with the given path. */
  @Replace("localStorage.setItem('vislib.explanation.' + path, hidden ? 'hidden' : 'shown'); " +
           "window.dispatchEvent(new Event('vislib-explanations-changed'));")
  public static void setHidden(String path, boolean hidden) {
    // replaced by the TypeScript above
  }

  /** Hides or shows all explanations and forgets the settings of the single explanations. */
  @Replace("Object.keys(localStorage).filter(k => k.startsWith('vislib.explanation.')).forEach(k => localStorage.removeItem(k)); " +
           "localStorage.setItem('vislib.explanations.allHidden', String(hidden)); " +
           "window.dispatchEvent(new Event('vislib-explanations-changed'));")
  public static void setAllHidden(boolean hidden) {
    // replaced by the TypeScript above
  }
}
