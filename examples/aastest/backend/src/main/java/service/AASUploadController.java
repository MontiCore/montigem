package service;

import de.se_rwth.commons.logging.Log;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import technicaldataaas.TechnicalDataImporter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Receives the file of the GemFileInput on the start page and imports it. */
@RestController
public class AASUploadController {

  private static final List<String> FILE_TYPES = List.of(".aasx", ".json", ".xml");

  // GemFileInput expects JSON on success and shows "Upload failed!" for an empty body
  @PutMapping("/upload")
  public ResponseEntity<Boolean> upload(@RequestParam("file") MultipartFile file) throws IOException {
    String name = String.valueOf(file.getOriginalFilename()).toLowerCase(Locale.ROOT);
    Optional<String> type = FILE_TYPES.stream().filter(name::endsWith).findFirst();
    if (type.isEmpty()) {
      return ResponseEntity.badRequest().build();
    }

    // the importer picks the deserializer by the file extension
    Path tmp = Files.createTempFile("aas", type.get());
    try {
      file.transferTo(tmp);
      TechnicalDataImporter.main(new String[]{tmp.toString()});
      return ResponseEntity.ok(true);
    } catch (Exception e) {
      Log.warn("Importer error with message " + e.getMessage(), e);
      return ResponseEntity.unprocessableEntity().build();
    } finally {
      Files.deleteIfExists(tmp);
    }
  }
}
