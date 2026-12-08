package technicaldataaas.commands;


import de.se_rwth.commons.logging.Log;
import technicaldataaas.ImportHandler;
import umlp.backendrte.command.StatusResult;

public class GetPath extends GetPathTOP {

  public GetPath(String path) {
    super(path);
  }

  @Override
  public StatusResult doAction() {
    try {
      ImportHandler handler = (ImportHandler) Class
          .forName("importer.ImportHandlerImpl")
          .getDeclaredConstructor().newInstance();
      handler.getPath(getPath());
    } catch (Exception e) {
      Log.warn("Path error with message " + e.getMessage());
      return StatusResult.error(getId());
    }
    return StatusResult.ok(getId());
  }
}
