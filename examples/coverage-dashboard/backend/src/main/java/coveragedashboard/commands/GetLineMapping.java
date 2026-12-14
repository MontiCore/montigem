package coveragedashboard.commands;

import coveragedashboard.CoverageDashboardManager;
import coveragedashboard.CoverageSourceFile;
import coveragedashboard.LineMapping;
import coveragedashboard.ingestion.SourceMapCoverageMapper;
import de.monticore.sourcemap.DecodedSourceMap;
import de.monticore.sourcemap.SourceMapDecoding;
import de.se_rwth.commons.logging.Log;
import jsweet.lang.Erased;
import umlp.backendrte.command.ListResult;
import umlp.jsweet.extension.annotation.BackendOnly;
import umlp.jsweet.extension.annotation.BackendOnlyModes;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public class GetLineMapping extends  GetLineMappingTOP{

  public GetLineMapping(long file){
    super(file);
  }

  @Override
  public ListResult<LineMapping, List<LineMapping>> doAction(){
    Optional<List<LineMapping>> result = getLineMapping(this.getFileGemId());
    if(result.isEmpty())
      return ListResult.error(
          getId(), LineMapping.class.getName());

    return ListResult.of(getId(), result.get(), LineMapping.class.getName());
  }

  @BackendOnly(BackendOnlyModes.THROW_ERROR)
  protected Optional<List<LineMapping>> getLineMapping(long fileGemId){
    Optional<CoverageSourceFile> sourceFileOpt =  CoverageDashboardManager.coverageSourceFileOpt(fileGemId);
    if(sourceFileOpt.isEmpty())
      return Optional.empty();
    CoverageSourceFile sourceFile = sourceFileOpt.get();
    try {
      java.nio.file.Path sourceMapPath = resolveSourceMapPath(sourceFile.getPhysicalPath());
      if(sourceMapPath == null || !java.nio.file.Files.exists(sourceMapPath)){
        // There is no source-map for this
        Log.warn("No source-map available for " + sourceFile.getPhysicalPath());
        return Optional.empty();
      }
      String sourceMapContent = java.nio.file.Files.readString(sourceMapPath);
      DecodedSourceMap sourceMap = SourceMapDecoding.parseSourceMapJson(
          sourceMapContent, sourceMapPath.getParent().toUri().toURL());

      List<de.monticore.sourcemap.DecodedMapping> mappings = SourceMapCoverageMapper.normalizeMappings(
          sourceMap, sourceMapContent, sourceFile.getName());

      // Lookup map for path to file
      Map<String, CoverageSourceFile> pathToFileMap = sourceFile.getGeneratedByList().stream()
          .collect(Collectors.toMap(file -> file.getPhysicalPath(), file-> file));

      List<LineMapping> mappingList = new ArrayList<>();

      for(de.monticore.sourcemap.DecodedMapping mapping : mappings){
        if (mapping.originalSource() == null || mapping.originalSource().url() == null)
          continue;

        String originalPath;
        if(mapping.originalSource().url().toString().startsWith("jar:"))
          originalPath = mapping.originalSource().url().toString().replace('\\', '/');
        else
          originalPath = java.nio.file.Path.of(java.net.URI.create(mapping.originalSource().url().toString().replace('\\', '/'))).normalize().toString();

       CoverageSourceFile originalFile = pathToFileMap.get(originalPath);
       if(originalFile != null){
         CoverageDashboardManager.lineMappingBuilder()
             .generatedLine(mapping.generatedLine())
             .sourceFileId(originalFile.getGemId())
             .sourceLine(mapping.originalLine())
             .build()
             .ifPresent(mappingList::add);
       }
      }
      return Optional.of(mappingList);
    }catch(IOException ex){
      Log.warn("Error while calculating line mapping: " + ex.getMessage());
      return Optional.empty();
    }
  }

  @Erased
  private java.nio.file.Path resolveSourceMapPath(String physicalPath) {
    if (physicalPath == null || physicalPath.isBlank()) {
      return null;
    }
    try {
      java.nio.file.Path standardMap = java.nio.file.Path.of(physicalPath + ".map");
      if (java.nio.file.Files.exists(standardMap)) {
        return standardMap;
      }
      if (physicalPath.contains("/gui2java2ts/") || physicalPath.contains("\\gui2java2ts\\")) {
        String gui2javaPath = physicalPath
            .replace("/gui2java2ts/", "/gui2java/")
            .replace("\\gui2java2ts\\", "\\gui2java\\");
        java.nio.file.Path splitMap = java.nio.file.Path.of(gui2javaPath + ".map");
        if (java.nio.file.Files.exists(splitMap)) {
          return splitMap;
        }
      }
    } catch (java.nio.file.InvalidPathException ignored) {
      return null;
    }
    return null;
  }
}
