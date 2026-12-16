package technicaldataaas.commands;


import de.se_rwth.commons.logging.Log;
import technicaldataaas.TechnicalDataImporter;
import umlp.backendrte.command.StatusResult;
import umlp.jsweet.extension.annotation.BackendOnly;
import umlp.jsweet.extension.annotation.BackendOnlyModes;

public class GetPath extends GetPathTOP {

  public GetPath(String path) {
    super(path);
  }

  @Override
  @BackendOnly(BackendOnlyModes.THROW_ERROR)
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
