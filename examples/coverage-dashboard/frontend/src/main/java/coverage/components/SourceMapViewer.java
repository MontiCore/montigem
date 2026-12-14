package coverage.components;

import coveragedashboard.CoverageDashboardManager;
import coveragedashboard.CoverageSourceFile;
import coveragedashboard.commands.GetFileContent;
import coveragedashboard.LineMapping;
import coveragedashboard.commands.GetLineMapping;
import mc.fenix.editor.monacoeditortypes.InlineDecoration;
import mc.fenix.editor.monacoeditortypes.LineClickEvent;
import mc.fenix.editor.monacoeditortypes.Range;
import mc.fenix.input.gemdropdowninputtypes.Option;
import umlp.backendrte.command.CommandManager;
import umlp.backendrte.command.CommandResult;
import umlp.jsweet.extension.annotation.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;


@Component
public class SourceMapViewer extends SourceMapViewerTOP{

  private Map<Integer, Map<Long, Integer>> _lineMapping;
  private List<Option> _currentSourceFileOptions;
  private List<InlineDecoration> _baseSourceDecorations;
  private long _currentSelectedSourceFile;
  private int _lastHighlightedLine;

  public SourceMapViewer(){
    super();
    this._lineMapping = new HashMap<>();
    this._currentSelectedSourceFile = -1;
    this._lastHighlightedLine = -2;
    this._currentSourceFileOptions = new ArrayList<>();
    this._baseSourceDecorations = new ArrayList<>();
    this.setMappingStatus("");
    this.updateEditors();
    this.setJumpSourceFileLine(0);
  }

  @Override
  public void setTargetFile(Optional<CoverageSourceFile> file){
    super.setTargetFile(file);
    this.updateEditors();
  }

  @Override
  public String getSourceLanguage(Optional<CoverageSourceFile> targetFile){
    return "java";
  }


  @Override
  public Consumer<Object> onTargetClick(){
    return (Object o)-> {
      if(o instanceof LineClickEvent) {
        // cast via instance of can not be transpiled via JSweet...
        LineClickEvent lineClickEvent = (LineClickEvent) o;

        // Check the mapping
        int clickedLine = lineClickEvent.getLineNumber();
        Map<Long, Integer> location = this._lineMapping != null ? this._lineMapping.get(clickedLine) : null;
        if(location != null && !location.isEmpty()){
          // Check if the correct file is currently loaded
          for(long fileId : location.keySet()) {
            if (this._currentSelectedSourceFile != fileId) {
              // We need to update our source-file
              this.setSelectedSourceFile(Long.toString(fileId));
            }
            int mappedLine = location.get(fileId);
            this.setJumpSourceFileLine(mappedLine);
            this.applySourceDecorations(mappedLine);
            Optional<CoverageSourceFile> srcOpt = CoverageDashboardManager.coverageSourceFileOpt(fileId);
            String srcName = srcOpt.isPresent() ? srcOpt.get().getName() + ":" : "L";
            this.setMappingStatus("L" + clickedLine + " → " + srcName + mappedLine);
          }
        } else {
          this.applySourceDecorations(-1);
          this.setMappingStatus("L" + clickedLine + " → No source mapping");
        }
      }
    };
  }

  @Override
  public String getTargetLanguage(Optional<CoverageSourceFile> targetFile) {
    return "typescript";
    /*
    int dotIndex = targetFile.getPath().lastIndexOf('.');
    String extension;
    if (dotIndex > 0 && dotIndex < targetFile.getPath().length() - 1)
      extension = targetFile.getPath().substring(dotIndex + 1);
    else
      return "java";

    switch(extension){
      case ".js":
      case ".jsx":
        return "javascript";
      case "ts":
      case "tsx":
        return "typescript";
      case ".java":
      case ".jav":
        return "java";
      default:
        return "java";
    }
    */

  }

  @Override
  public Consumer<Void> openViewSources(){
    return $ ->
      {
        // set the currently selected source-file as the new target file
        if(this.getOpenSource() != null && this._currentSelectedSourceFile != -1){
          Optional<CoverageSourceFile> newTargetOpt = CoverageDashboardManager
              .coverageSourceFileOpt(this._currentSelectedSourceFile);
          if(newTargetOpt.isPresent()){
            this.getOpenSource().accept(newTargetOpt.get());
          }
        }
      };
  }

  @Override
  public void setSelectedSourceFile(String value){
    super.setSelectedSourceFile(value);
    if(value == null || value.isEmpty()){
      this._currentSelectedSourceFile = -1;
      this._lastHighlightedLine = -2;
      this._baseSourceDecorations = new ArrayList<>();
      this.setSourceDecoration(new ArrayList<>());
      return;
    }
    try {
      long targetId = Long.parseLong(value);
      if (!(targetId >= 0)) {
        this._currentSelectedSourceFile = -1;
        this._lastHighlightedLine = -2;
        this._baseSourceDecorations = new ArrayList<>();
        this.setSourceDecoration(new ArrayList<>());
        return;
      }
      if(targetId != this._currentSelectedSourceFile){
        // new source-file, update editor
        this.setSourceContent(CommandManager.executeCommand(new GetFileContent(targetId)).asSimpleResult().get());
        CoverageSourceFile targetFile = CoverageDashboardManager.getCoverageSourceFileSure(targetId);
        this._baseSourceDecorations = SourceViewerUtil.calculateDecoration(targetFile);
        this._lastHighlightedLine = -2;
        this.applySourceDecorations(-1);
      }
      this._currentSelectedSourceFile = targetId;
    }catch(NumberFormatException ex){
      this._currentSelectedSourceFile = -1;
      this._lastHighlightedLine = -2;
      this._baseSourceDecorations = new ArrayList<>();
      this.setSourceDecoration(new ArrayList<>());
    }

  }


  private void applySourceDecorations(int highlightedLine){
    if (highlightedLine == this._lastHighlightedLine) {
      return;
    }
    this._lastHighlightedLine = highlightedLine;
    List<InlineDecoration> combined = new ArrayList<>();
    combined.addAll(this._baseSourceDecorations);
    if (highlightedLine > 0) {
      Range range = new Range(highlightedLine, 1, highlightedLine + 1, 1);
      combined.add(new InlineDecoration(range, "mapped-line-highlight"));
    }
    this.setSourceDecoration(combined);
  }

  // New target-file
  private void updateEditors(){
    this.setMappingStatus("");
    if(this.getTargetFile().isEmpty()){
      this.setTargetFileName("");
      this.setSourceContent("");
      this.setTargetContent("");
      this.setTargetDecoration(new ArrayList<>());
      this._baseSourceDecorations = new ArrayList<>();
      this.setSourceDecoration(new ArrayList<>());
      this.resetSourceDropdown();
      this.setViewSourcesDisabled(true);
      return;
    }
    CoverageSourceFile targetFile = this.getTargetFile().get();
    this.setTargetFileName(targetFile.getName());
    this.setTargetContent(CommandManager.executeCommand(new GetFileContent(targetFile.getGemId())).asSimpleResult().get());
    // Check if this file has generated by info

    if(targetFile.getGeneratedByList().isEmpty()){
      this.setSourceContent("No source-file available.");
      this.resetSourceDropdown();
      this.setViewSourcesDisabled(true);
    }else{
      this._currentSourceFileOptions.clear();
      this.setViewSourcesDisabled(false);
      for(CoverageSourceFile sourceFile : targetFile.getGeneratedByList()){
          this._currentSourceFileOptions.add(new Option(Long.toString(sourceFile.getGemId()), sourceFile.getName()));
      }
      // Get first, set as selected, this triggers rest
      this.setSourceFileOptions(this._currentSourceFileOptions);
      Option selected = this.getSourceFileOptions().get(0);
      this.setSelectedSourceFile(selected.getValue());
    }

    this.setTargetDecoration(SourceViewerUtil.calculateDecoration(targetFile));

    this._lineMapping = new HashMap<>();
    if(!targetFile.getGeneratedByList().isEmpty()){
      CommandResult<LineMapping> commandResult = CommandManager.executeCommand(new GetLineMapping(targetFile.getGemId()));
      if(commandResult.isListResult() && commandResult.isSuccessful()){
        for(LineMapping mapping : commandResult.asListResult().get()){
          Integer generatedLine = mapping.getGeneratedLine();
          Map<Long, Integer> tmpMap = this._lineMapping.get(generatedLine);
          if(tmpMap == null){
            tmpMap = new HashMap<>();
            this._lineMapping.put(generatedLine, tmpMap);
          }
          tmpMap.put(mapping.getSourceFileId(), mapping.getSourceLine());
        }
      }
    }
  }

  private void resetSourceDropdown(){
    this._currentSelectedSourceFile = -1;
    this._currentSourceFileOptions.clear();
    this.setSourceFileOptions(this._currentSourceFileOptions);
    this.setSelectedSourceFile(null);
    this.setViewSourcesDisabled(true);
  }


}
