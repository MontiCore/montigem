/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import de.monticore.io.FileReaderWriter;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Records what a GUI model uses and which files are written for it.
 * MontiCore accesses all files through a static {@link FileReaderWriter}. From {@link #start} to
 * {@link #close}, it is replaced by a class that also records. The names that a model looks for in
 * other models are recorded by its {@link LookupRecordingArtifactScope}.
 */
public class GuiRunRecorder implements AutoCloseable {

  protected final GuiRunFileHelper fileHelper;
  protected GuiModelRecord currentModel = new GuiModelRecord();
  protected final FileRecorder fileRecorder = new FileRecorder();

  protected GuiRunRecorder(GuiRunFileHelper fileHelper) {
    this.fileHelper = fileHelper;
  }

  /** Must be called before the first model is loaded. */
  public static GuiRunRecorder start(GuiRunFileHelper fileHelper) {
    GuiRunRecorder recorder = new GuiRunRecorder(fileHelper);
    recorder.fileRecorder.install();
    return recorder;
  }

  /** Restores what was there before {@link #start}. */
  @Override
  public void close() {
    fileRecorder.uninstall();
  }

  /** From now on, everything is recorded for this model. */
  public void recordFor(GuiModelRecord model) {
    currentModel = model;
    fileHelper.clearSearchCaches();
  }

  protected class FileRecorder extends FileReaderWriter {
    protected final FileReaderWriter previous = getFileReaderWriter();

    protected void install() {
      init(this);
    }

    protected void uninstall() {
      init(previous);
    }

    @Override
    protected void _storeInFile(Path path, String content) {
      currentModel.outputFiles.add(path.toAbsolutePath().normalize());
      super._storeInFile(path, content);
    }

    /** The generators look for a hand-written file such as ui/Box.java with this method. */
    @Override
    protected Optional<URL> _getResource(ClassLoader entry, String name) {
      try {
        // the symbol table also looks for models and classes here, but we compare their symbols
        if (!name.endsWith(".gui") && !name.endsWith(".class")) {
          currentModel.realPathsOfSearchedFiles.put(name, fileHelper.findRealPaths(name));
        }
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
      return super._getResource(entry, name);
    }
  }
}
