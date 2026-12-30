/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import de.monticore.io.FileReaderWriter;
import de.monticore.symbols.basicsymbols._symboltable.FunctionSymbol;
import de.monticore.symbols.basicsymbols._symboltable.TypeSymbol;
import de.monticore.symbols.basicsymbols._symboltable.VariableSymbol;
import de.monticore.symboltable.modifiers.AccessModifier;
import de.monticore.types.check.SymTypeExpression;
import de.monticore.types.check.SymTypeOfFunction;
import de.monticore.types3.util.OOWithinTypeBasicSymbolsResolver;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Records what a GUI model uses and which files are written for it.
 * MontiCore accesses all files through a static {@link FileReaderWriter}, and the type check finds
 * all members through a static resolver. From {@link #start} to {@link #close}, both are replaced
 * by classes that also record. The names that a model looks for in other models are recorded by its
 * {@link LookupRecordingArtifactScope}.
 */
public class GuiRunRecorder implements AutoCloseable {

  protected final GuiRunFileHelper fileHelper;
  protected GuiModelRecord currentModel = new GuiModelRecord();
  protected final MemberRecorder memberRecorder = new MemberRecorder();
  protected final FileRecorder fileRecorder = new FileRecorder();

  protected GuiRunRecorder(GuiRunFileHelper fileHelper) {
    this.fileHelper = fileHelper;
  }

  /** Must be called before the first model is loaded. */
  public static GuiRunRecorder start(GuiRunFileHelper fileHelper) {
    GuiRunRecorder recorder = new GuiRunRecorder(fileHelper);
    recorder.memberRecorder.install();
    recorder.fileRecorder.install();
    return recorder;
  }

  /** Restores what was there before {@link #start}. */
  @Override
  public void close() {
    fileRecorder.uninstall();
    memberRecorder.uninstall();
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

  /**
   * For p.name, the type check looks for name in the scope of the class Person, not in the scope
   * of the model. So {@link LookupRecordingArtifactScope} does not notice it.
   */
  protected class MemberRecorder extends OOWithinTypeBasicSymbolsResolver {
    protected final OOWithinTypeBasicSymbolsResolver previous = getDelegate();

    protected void install() {
      setDelegate(this);
    }

    protected void uninstall() {
      setDelegate(previous);
    }

    protected void recordMember(SymTypeExpression type, String name) {
      if (type.hasTypeInfo()) {
        currentModel.addUsedSymbolName(type.getTypeInfo().getFullName() + "." + name);
      }
    }

    @Override
    protected Optional<SymTypeExpression> resolveVariableRecursive(
        SymTypeExpression type, String name, AccessModifier modifier,
        Predicate<VariableSymbol> predicate) {
      recordMember(type, name);
      return super.resolveVariableRecursive(type, name, modifier, predicate);
    }

    @Override
    protected List<SymTypeOfFunction> resolveFunctionsRecursive(
        SymTypeExpression type, String name, AccessModifier modifier,
        Predicate<FunctionSymbol> predicate) {
      recordMember(type, name);
      return super.resolveFunctionsRecursive(type, name, modifier, predicate);
    }

    @Override
    protected Optional<SymTypeExpression> resolveTypeRecursive(
        SymTypeExpression type, String name, AccessModifier modifier,
        Predicate<TypeSymbol> predicate) {
      recordMember(type, name);
      return super.resolveTypeRecursive(type, name, modifier, predicate);
    }
  }
}
