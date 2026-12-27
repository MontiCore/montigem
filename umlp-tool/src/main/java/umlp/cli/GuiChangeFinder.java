/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Compares the current run with the previous one, to find the GUI models that must be generated.
 * A model is generated again
 * <ul>
 *   <li>if its file changed,</li>
 *   <li>if the symbols of a model that it uses changed, e.g. a parameter of ui.Box,</li>
 *   <li>if a member of the domain that it uses changed, e.g. Person.name,</li>
 *   <li>if a hand-written file that belongs to it was added or removed, e.g. ui/Box.java.</li>
 * </ul>
 * What a model uses is known from the previous run. That is enough: as long as neither the model
 * nor anything that it uses changes, it uses the same.
 */
public class GuiChangeFinder {

  protected final GuiRunState previousState;
  protected final GuiRunState currentState;
  protected final GuiRunFileHelper fileHelper;

  public GuiChangeFinder(GuiRunState previousState, GuiRunState currentState,
                         GuiRunFileHelper fileHelper) {
    this.previousState = previousState;
    this.currentState = currentState;
    this.fileHelper = fileHelper;
  }

  /**
   * If false, all models must be generated. It is false
   * <ul>
   *   <li>if there is no previous run,</li>
   *   <li>if an option or an input that belongs to no single model changed, e.g. import.map,</li>
   *   <li>if a type of the domain was removed or changed itself, not only its members,</li>
   *   <li>if an output of the previous run was changed or deleted.</li>
   * </ul>
   */
  public boolean isPreviousRunUsable() {
    return previousState.otherInputsHash.equals(currentState.otherInputsHash)
        && previousState.outputsHash.equals(currentState.outputsHash)
        && !currentState.domainHashes.isAnyTypeChanged(previousState.domainHashes);
  }

  /**
   * The first step, before any model is loaded: finds the models that are affected themselves, e.g.
   * ui.Box if its file changed. For each of them, {@link #findModelsAffectedBy} then finds the
   * models that use it, e.g. app.Home if it contains a ui.Box.
   */
  public List<Path> findChangedModels() throws IOException {
    Set<String> changedNames =
        currentState.domainHashes.findChangedNames(previousState.domainHashes);
    previousState.models.forEach((path, model) -> {
      if (!currentState.models.containsKey(path)) {
        changedNames.add(model.name); // the model was removed
      }
    });
    List<Path> result = new ArrayList<>();
    for (Path path : currentState.models.keySet()) {
      GuiModelRecord before = previousState.models.get(path);
      if (before == null || !before.contentHash.equals(currentState.models.get(path).contentHash)
          || before.isUsingAny(changedNames) || isAnySearchedFileChanged(before)) {
        result.add(path);
      }
    }
    return result;
  }

  /** @return the models that use this one, if its symbols are not the same as before */
  public List<Path> findModelsAffectedBy(Path model) {
    if (!isSymbolsChanged(model)) {
      return List.of();
    }
    Set<String> names = new TreeSet<>(Set.of(currentState.models.get(model).name));
    if (previousState.models.containsKey(model)) {
      names.add(previousState.models.get(model).name);
    }
    return currentState.models.keySet().stream().filter(previousState.models::containsKey)
        .filter(path -> previousState.models.get(path).isUsingAny(names)).toList();
  }

  protected boolean isSymbolsChanged(Path model) {
    GuiModelRecord before = previousState.models.get(model);
    return before == null || !before.symbolsHash.equals(currentState.models.get(model).symbolsHash);
  }

  /** If true, the files that exist once for all models must be generated, e.g. the routes. */
  public boolean isConfigurationChanged() throws IOException {
    // the order counts, because the routes are generated in the order of the models
    return !listNames(previousState).equals(listNames(currentState))
        || isAnySearchedFileChanged(previousState.configuration)
        || currentState.models.keySet().stream().filter(this::isSymbolsChanged)
        .anyMatch(path -> currentState.models.get(path).isPage
            || !previousState.models.containsKey(path)
            || previousState.models.get(path).isPage);
  }

  protected List<String> listNames(GuiRunState state) {
    return state.models.values().stream().map(model -> model.name).toList();
  }

  protected boolean isAnySearchedFileChanged(GuiModelRecord before) throws IOException {
    for (Map.Entry<String, String> search : before.realPathsOfSearchedFiles.entrySet()) {
      if (!search.getValue().equals(fileHelper.findRealPaths(search.getKey()))) {
        return true;
      }
    }
    return false;
  }
}
