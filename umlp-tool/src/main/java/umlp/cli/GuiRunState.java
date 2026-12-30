/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** What a run of the GUI generators leaves for the next run, see {@link GuiRunStateFile}. */
public class GuiRunState {

  protected String otherInputsHash = "";
  protected String outputsHash = "";
  protected DomainSymbolHashes domainHashes = new DomainSymbolHashes();
  protected final Map<Path, GuiModelRecord> models = new LinkedHashMap<>();
  /** For the files that exist once for all models, e.g. the routes. */
  protected GuiModelRecord configuration = new GuiModelRecord();
}
