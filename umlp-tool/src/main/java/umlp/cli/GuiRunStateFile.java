/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Stores a {@link GuiRunState} in a text file. Each line starts with its kind and has tabs between
 * its values, e.g. <code>output  C:/app/build/ui/Box.java</code>. The last line is a hash of the
 * others, so that a damaged file is recognized.
 */
public class GuiRunStateFile {

  public static void save(GuiRunState state, Path file) throws IOException {
    List<String> lines = new ArrayList<>();
    lines.add(String.join("\t", "run", state.otherInputsHash, state.outputsHash));
    state.domainHashes.types.forEach(
        (name, hash) -> lines.add(String.join("\t", "type", name, hash)));
    state.domainHashes.members.forEach(
        (name, hash) -> lines.add(String.join("\t", "member", name, hash)));
    state.models.forEach((path, model) -> addModel(lines, "model\t" + path, model));
    addModel(lines, "configuration\t", state.configuration);
    lines.add(GuiRunFileHelper.hash(lines.toString()));
    Files.createDirectories(file.toAbsolutePath().getParent());
    Files.write(file, lines);
  }

  protected static void addModel(List<String> lines, String start, GuiModelRecord model) {
    lines.add(String.join("\t", start, model.name, String.valueOf(model.isPage),
        model.contentHash, model.symbolsHash, String.join(" ", model.usedSymbolNames)));
    model.outputFiles.forEach(output -> lines.add("output\t" + output));
    model.realPathsOfSearchedFiles.forEach((name, paths) ->
        lines.add("search\t" + name + "\t" + paths));
  }

  /** @return an empty state if there is no valid file */
  public static GuiRunState load(Path file) throws IOException {
    GuiRunState state = new GuiRunState();
    if (!Files.isRegularFile(file)) {
      return state;
    }
    // not Files.readAllLines, which fails for a damaged file
    String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    List<String> lines = text.lines().toList();
    int last = lines.size() - 1;
    if (last < 0
        || !lines.get(last).equals(GuiRunFileHelper.hash(lines.subList(0, last).toString()))) {
      return state;
    }
    GuiModelRecord model = null;
    for (String line : lines.subList(0, last)) {
      String[] values = line.split("\t", -1);
      switch (values[0]) {
        case "run" -> {
          state.otherInputsHash = values[1];
          state.outputsHash = values[2];
        }
        case "type" -> state.domainHashes.types.put(values[1], values[2]);
        case "member" -> state.domainHashes.members.put(values[1], values[2]);
        case "model" -> state.models.put(Path.of(values[1]), model = readModel(values));
        case "configuration" -> state.configuration = model = readModel(values);
        case "output" -> model.outputFiles.add(Path.of(values[1]));
        case "search" -> model.realPathsOfSearchedFiles.put(values[1], values[2]);
      }
    }
    return state;
  }

  protected static GuiModelRecord readModel(String[] values) {
    GuiModelRecord model = new GuiModelRecord();
    model.name = values[2];
    model.isPage = Boolean.parseBoolean(values[3]);
    model.contentHash = values[4];
    model.symbolsHash = values[5];
    model.usedSymbolNames.addAll(Arrays.asList(values[6].split(" ")));
    return model;
  }
}
