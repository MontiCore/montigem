package technicaldataaas.commands;

import de.se_rwth.commons.logging.Log;
import technicaldataaas.ImportHandler;
import umlp.backendrte.command.StatusResult;

public class CallImporter extends CallImporterTOP {

  public CallImporter(String path) {
    super(path);
  }

  @Override
  public StatusResult doAction() {
    try {
      ImportHandler handler = (ImportHandler) Class
          .forName("importer.ImportHandlerImpl")
          .getDeclaredConstructor().newInstance();
      handler.importFile(getPath());
    } catch (Exception e) {
      Log.warn("Importer error with message " + e.getMessage());
      return StatusResult.error(getId());
    }
    return StatusResult.ok(getId());
  }
}
