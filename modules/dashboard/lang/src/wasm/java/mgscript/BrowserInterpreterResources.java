/* (c) https://github.com/MontiCore/monticore */
package mgscript;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Runs on the JVM while the image is built: provides the classes that scripts in the browser may use.
 * For the given classes and their supertypes, it embeds their class files, from which
 * {@link BrowserMGScript} creates the type symbols, and registers their public members for the
 * method handles of the interpreter.
 * Arguments: the output directory, followed by the qualified names of the classes.
 */
public final class BrowserInterpreterResources {

  public static void main(String[] args) throws IOException, ClassNotFoundException {
    Path output = Path.of(args[0]);
    ClassLoader loader = BrowserInterpreterResources.class.getClassLoader();
    Set<Class<?>> classes = new LinkedHashSet<>();
    Deque<Class<?>> pending = new ArrayDeque<>();
    for (String name : Arrays.copyOfRange(args, 1, args.length)) {
      pending.add(Class.forName(name, false, loader));
    }
    while (!pending.isEmpty()) {
      Class<?> type = pending.poll();
      if (classes.add(type)) {
        if (type.getSuperclass() != null) {
          pending.add(type.getSuperclass());
        }
        pending.addAll(Arrays.asList(type.getInterfaces()));
      }
    }

    for (Class<?> type : classes) {
      String file = type.getName().replace('.', '/');
      Path symbol = output.resolve("mgscript-symbols/" + file + ".bin");
      Files.createDirectories(symbol.getParent());
      try (InputStream in = loader.getResourceAsStream(file + ".class")) {
        Files.copy(in, symbol);
      }
    }

    Path metadata = output.resolve("META-INF/native-image/mgscript-browser/reachability-metadata.json");
    Files.createDirectories(metadata.getParent());
    Files.writeString(metadata, classes.stream()
        .map(type -> "    {\"type\": \"" + type.getName()
            + "\", \"allPublicConstructors\": true, \"allPublicMethods\": true, \"allPublicFields\": true}")
        .collect(Collectors.joining(",\n", "{\n  \"reflection\": [\n", "\n  ]\n}\n")));
  }
}
