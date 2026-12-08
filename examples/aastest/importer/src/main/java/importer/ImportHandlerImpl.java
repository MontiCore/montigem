package importer;

public class ImportHandlerImpl implements technicaldataaas.ImportHandler {
  @Override
  public void importFile(String fileName) throws Exception {
    TechnicalDataImporter.main(new String[] {fileName});
  }

  @Override
  public void getPath(String path) throws Exception {
    TechnicalDataImporter.path(path);
  }
}
