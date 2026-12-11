package umlp_with_gui._lsp;

import de.mclsg.lsp.FileExtensionAlreadyRegisteredException;
import de.mclsg.lsp.modelpath.multiproject.ProjectLayoutBuilder;
import de.mclsg.lsp.util.AsyncUtilWithSyncExec;
import de.se_rwth.commons.logging.Log;
import de.se_rwth.commons.logging.LogStub;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DidOpenTextDocumentParams;
import org.eclipse.lsp4j.InitializeParams;
import org.eclipse.lsp4j.PublishDiagnosticsParams;
import org.eclipse.lsp4j.TextDocumentItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import umlp_with_gui._lsp.language_aggregation.UMLPWithGUILanguageAggrServer;
import umlp_with_gui._lsp.mock.MockLanguageClient;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TypeCheck3 is global, and indexing the UMLP models replaces the GUIDSL type check with the
 * CD4Code one. The GUI CoCos then failed with 0x7C001 on @iterate.
 */
public class TypeCheckSwitchTest {
  protected static final Path PROJECT = Path.of("src/test/resources/lsp/typecheck").toAbsolutePath();
  protected static final Path MODEL = PROJECT.resolve("typecheck/HierarchicalList.gui");

  @BeforeEach
  public void init() {
    LogStub.init();
    LogStub.clearPrints();
    Log.clearFindings();
  }

  @Test
  public void guiCoCosUseGUIDSLTypeCheckAfterIndexingUMLP() throws Exception {
    List<Diagnostic> diagnostics = openModel(Files.readString(MODEL));

    assertEquals(List.of(), diagnostics.stream().map(Diagnostic::getMessage).collect(Collectors.toList()));
  }

  @Test
  public void guiCoCosStillReportUnknownFields() throws Exception {
    List<Diagnostic> diagnostics = openModel(Files.readString(MODEL).replace("p.name", "p.nam"));

    assertEquals(1, diagnostics.size());
    assertTrue(diagnostics.get(0).getMessage().contains(".nam"), diagnostics.get(0).getMessage());
  }

  protected List<Diagnostic> openModel(String content) throws FileExtensionAlreadyRegisteredException, IOException {
    AsyncUtilWithSyncExec.init(); // Run everything synchronous for test
    UMLPWithGUILanguageAggrServer languageServer =
        new UMLPWithGUILanguageAggrServer(new ProjectLayoutBuilder().resources(PROJECT).build());
    languageServer.initialize(new InitializeParams());
    MockLanguageClient client = new MockLanguageClient();
    languageServer.connect(client);

    String uri = MODEL.toUri().toString();
    languageServer.getTextDocumentService().didOpen(new DidOpenTextDocumentParams(
        new TextDocumentItem(uri, "gui", 1, content)));

    return Optional.ofNullable(client.getDiagnostics().get(uri))
        .map(PublishDiagnosticsParams::getDiagnostics)
        .orElse(List.of());
  }
}
