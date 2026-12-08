package technicaldataaas;

public interface ImportHandler {
  void importFile(String fileName) throws Exception;
  void getPath(String path) throws Exception;
}
