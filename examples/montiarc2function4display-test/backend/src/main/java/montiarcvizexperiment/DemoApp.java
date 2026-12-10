package montiarcvizexperiment;

public class DemoApp extends DemoAppTOP {

  @Override
  public boolean isSourceRemovalAllowed() {
    return getSourceFileList().size() > 1;
  }
}