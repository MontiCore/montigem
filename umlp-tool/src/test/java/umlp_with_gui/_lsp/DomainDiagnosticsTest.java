package umlp_with_gui._lsp;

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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Opening a valid class diagram after indexing reported
 * - unresolvable primitive types in initial values, since nested opens of the UMLP context
 *   (e.g., by the class2mc resolver) left the UMLP mill unset,
 * - every command of a singleton as already existing, since the CoCo checker was reused,
 * - "Missing tag" for each singleton, since the LSP does not store the singleton tags and
 *   TagLookUp.isSingleton warned whenever tag and stereotype differed.
 */
public class DomainDiagnosticsTest {
  protected static final Path PROJECT = Path.of("src/test/resources/lsp/domain").toAbsolutePath();
  protected static final Path MODEL = PROJECT.resolve("domain/Domain.umlp");

  @BeforeEach
  public void init() {
    LogStub.init();
    LogStub.clearPrints();
    Log.clearFindings();
  }

  @Test
  public void validDomainHasNoDiagnostics() throws Exception {
    AsyncUtilWithSyncExec.init(); // Run everything synchronous for test
    UMLPWithGUILanguageAggrServer languageServer =
        new UMLPWithGUILanguageAggrServer(new ProjectLayoutBuilder().resources(PROJECT).build());
    languageServer.initialize(new InitializeParams());
    MockLanguageClient client = new MockLanguageClient();
    languageServer.connect(client);

    String uri = MODEL.toUri().toString();
    languageServer.getTextDocumentService().didOpen(new DidOpenTextDocumentParams(
        new TextDocumentItem(uri, "umlp", 1, Files.readString(MODEL))));

    List<Diagnostic> diagnostics = Optional.ofNullable(client.getDiagnostics().get(uri))
        .map(PublishDiagnosticsParams::getDiagnostics)
        .orElse(List.of());
    assertEquals(List.of(), diagnostics.stream().map(Diagnostic::getMessage).collect(Collectors.toList()));
  }
}
