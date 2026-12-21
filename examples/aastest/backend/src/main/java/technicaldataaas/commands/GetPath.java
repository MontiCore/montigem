package technicaldataaas.commands;


import de.se_rwth.commons.logging.Log;
import technicaldataaas.TechnicalDataImporter;
import umlp.backendrte.command.StatusResult;

public class GetPath extends GetPathTOP {

  public GetPath(String path) {
    super(path);
  }

  @Override
  public StatusResult doAction() {
    try {
      TechnicalDataImporter.path(getPath());
    } catch (Exception e) {
      Log.warn("Path error with message " + e.getMessage());
      return StatusResult.error(getId());
    }
    return StatusResult.ok(getId());
  }
}
