/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import de.se_rwth.commons.Names;

import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** What a run remembers of a GUI model, to find out in the next run if a change affects it. */
public class GuiModelRecord {

  /** e.g. ui.Box */
  protected String name = "";
  protected boolean isPage = false;
  protected String contentHash = "";
  /** Hash of what the other models can see, e.g. the parameters. */
  protected String symbolsHash = "";
  /** Names of the models, types and members that it looks for, in lower case, e.g. ui.leaf.text */
  protected final Set<String> usedSymbolNames = new TreeSet<>();
  protected final Set<Path> outputFiles = new TreeSet<>();
  /**
   * The hand-written and imported files that the generators look for, e.g. ui/Box.java, and where
   * they are, see {@link GuiRunFileHelper#findRealPaths}. Also contains files that do not exist.
   */
  protected final Map<String, String> realPathsOfSearchedFiles = new LinkedHashMap<>();

  /** Lower case, because Windows also finds ui/Box.gui for an import of ui.BOX. */
  public void addUsedSymbolName(String name) {
    // for ui.Box.title, the global scope also looks for the models ui.Box and ui
    for (String n = name.toLowerCase(Locale.ROOT); !n.isEmpty(); n = Names.getQualifier(n)) {
      usedSymbolNames.add(n);
    }
  }

  public boolean isUsingAny(Collection<String> names) {
    return names.stream().anyMatch(n -> usedSymbolNames.contains(n.toLowerCase(Locale.ROOT)));
  }
}
