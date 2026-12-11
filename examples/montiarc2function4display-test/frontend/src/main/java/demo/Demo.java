package demo;

import def.dom.FileList;
import def.dom.FileReader;
import def.dom.HTMLInputElement;
import montiarcvizexperiment.DemoApp;
import montiarcvizexperiment.MontiArcVizExperimentManager;
import montiarcvizexperiment.SourceFile;
import umlp.jsweet.extension.annotation.Component;

import java.util.function.Consumer;

import static def.dom.Globals.document;

@Component
public class Demo extends DemoTOP {
  private static final String DEMO_SRC = """
      package demo;

      component Main {
          port in int i1;
          component Inner {
              port in int i2;
          }

          Inner inner;

          i1 -> inner.i2;
      }""";
  public static final String DEMO_SRC_FILE = "Main.arc";

  @Override
  public void init() {
    super.init();
    var app = getApp();
    if (app.getSourceFileList().isEmpty()) {
      app.addSourceFile(createSourceFile(DEMO_SRC_FILE, DEMO_SRC));
    }
  }

  @Override
  public Consumer<Void> renderSrc() {
    return $ -> {
      var app = getApp();
      var renderDataBuilder = MontiArcVizExperimentManager
          .renderDataBuilder()
          .mainFunctionName(app.getMainFunctionNameInput()).src("");
      for (SourceFile sourceFile : app.getSourceFileList()) {
        renderDataBuilder.sourceFileAdd(createSourceFile(sourceFile.getName(),
                                                         sourceFile.getContent()));
      }
      var renderData = renderDataBuilder.build().orElseThrow();
      app.setRenderedFunction(renderData);
    };
  }

  public Consumer<Void> uploadSource() {
    return $ -> {
      var filePicker = (HTMLInputElement) document.createElement("input");
      filePicker.type = "file";
      filePicker.multiple = true;
      filePicker.accept = ".arc,.tags,.cd";
      filePicker.onchange = event -> {
        readFiles(getApp(), filePicker.files, 0);
        return false;
      };
      filePicker.click();
    };
  }

  private void readFiles(DemoApp app, FileList files, int index) {
    if (files == null || index >= files.length) {
      return;
    }
    var file = files.item(index);
    var reader = new FileReader();
    reader.onload = event -> {
      SourceFile sourceFile = createSourceFile(file.name, reader.result.toString());
      app.getSourceFileList().add(sourceFile);
      app.setUploadError("");
      readFiles(app, files, index + 1);
      return null;
    };
    reader.onerror = event -> {
      app.setUploadError("Could not read " + file.name + ".");
      readFiles(app, files, index + 1);
      return null;
    };
    reader.readAsText(file);
  }

  private SourceFile createSourceFile(String name, String content) {
    return MontiArcVizExperimentManager
        .sourceFileBuilder()
        .name(name)
        .content(content)
        .build()
        .orElseThrow();
  }

  public Consumer<Void> removeSourceFile(SourceFile sourceFile) {
    return $ -> {
      var app = getApp();
      if (app.isSourceRemovalAllowed()) {
        app.removeSourceFile(sourceFile);
      }
    };
  }

}
