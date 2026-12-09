/* (c) https://github.com/MontiCore/monticore */
package common;

import jsweet.lang.Replace;
import umlp.jsweet.extension.annotation.Component;

import java.util.function.Consumer;

/**
 * Loads the Markdown file named by {@code path} from {@code assets/source-code} (see the
 * Gradle task copySourceCodeToAssets) and hands its text to the GemMarkdown of the model.
 * A missing file is not an error: {@code found} stays false and nothing is shown.
 *
 * If the text is {@code hideable}, {@code hidden} follows the user's choice stored by
 * {@link ExplanationSettings}.
 */
@Component
public class MarkdownFile extends MarkdownFileTOP {

  /** The path whose file was requested last, so that a path is fetched only once. */
  private String loadedPath;

  @Override
  public void init() {
    super.init();
    listenForSettings();
    load();
  }

  @Override
  public void destroy() {
    stopListening();
    super.destroy();
  }

  // The path is often computed by the parent (e.g. ExamplePage) and only arrives after
  // init(), through this setter.
  @Override
  public void setPath(String val) {
    super.setPath(val);
    load();
  }

  @Override
  public void setHideable(Boolean val) {
    super.setHideable(val);
    readHidden();
  }

  @Override
  public Consumer<Void> hideExplanation() {
    return $ -> ExplanationSettings.setHidden(this.getPath(), true);
  }

  @Override
  public Consumer<Void> showExplanation() {
    return $ -> ExplanationSettings.setHidden(this.getPath(), false);
  }

  private void load() {
    String path = getPath();
    if (path == null || path.isEmpty() || path.equals(loadedPath)) {
      return;
    }
    loadedPath = path;
    setFound(false);
    readHidden();
    fetchMarkdown("assets/source-code/" + path);
  }

  /** Takes over the stored setting; called on load and whenever a setting changes. */
  private void readHidden() {
    String path = getPath();
    if (Boolean.TRUE.equals(isHideable()) && path != null && !path.isEmpty()) {
      setHidden(ExplanationSettings.isHidden(path));
    }
  }

  // Changes from the navigation bar (CHANGED_EVENT) and from other browser tabs ('storage').
  @Replace("(<any>this).__onSettingsChanged = () => this.readHidden(); " +
           "window.addEventListener('vislib-explanations-changed', (<any>this).__onSettingsChanged); " +
           "window.addEventListener('storage', (<any>this).__onSettingsChanged);")
  private void listenForSettings() {
    // replaced by the TypeScript above
  }

  @Replace("window.removeEventListener('vislib-explanations-changed', (<any>this).__onSettingsChanged); " +
           "window.removeEventListener('storage', (<any>this).__onSettingsChanged);")
  private void stopListening() {
    // replaced by the TypeScript above
  }

  // The dev server answers unknown paths with index.html (SPA fallback), so an HTML
  // answer means the file does not exist.
  @Replace("fetch(url).then(res => res.ok ? res.text() : null).then(text => { " +
           "  if (text == null) return; " +
           "  var t = text.trim(); " +
           "  if (t.startsWith('<!DOCTYPE html') || t.startsWith('<!doctype html') || t.startsWith('<html') || t.includes('<app-root>')) return; " +
           "  this.setContent(text); " +
           "  this.setFound(true); " +
           "}).catch(err => console.warn('MarkdownFile: could not load ' + url, err))")
  private void fetchMarkdown(String url) {
    // replaced by the TypeScript above
  }
}
