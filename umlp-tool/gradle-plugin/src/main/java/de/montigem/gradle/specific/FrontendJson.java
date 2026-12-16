/* (c) https://github.com/MontiCore/monticore */
package de.montigem.gradle.specific;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import org.gradle.api.GradleException;
import org.gradle.api.Project;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class FrontendJson {

  private static final Pattern PROPERTY_REFERENCE = Pattern.compile("\\$\\{([\\w.-]+)}");
  private static final Pattern JSON_STRING_OR_REFERENCE = Pattern.compile(
      "\"(?:[^\"\\\\]|\\\\.)*+\"|" + PROPERTY_REFERENCE.pattern());

  private FrontendJson() {
  }

  public static boolean referencesProperties(String json) {
    return PROPERTY_REFERENCE.matcher(json).find();
  }

  static Map<String, String> properties(Project project) {
    Map<String, String> properties = new HashMap<>();
    project.getProperties().forEach((name, value) -> {
      if (value instanceof String text) {
        properties.put(name, text);
      }
    });
    return properties;
  }

  static JsonElement read(Path file, Map<String, String> properties) throws IOException {
    String json = Files.readString(file);
    return JsonParser.parseString(JSON_STRING_OR_REFERENCE.matcher(json).replaceAll(token -> {
      if (token.group(1) != null) {
        return Matcher.quoteReplacement(property(token.group(1), file, properties));
      }
      String resolvedString = PROPERTY_REFERENCE.matcher(token.group()).replaceAll(reference -> {
        String quoted = new JsonPrimitive(property(reference.group(1), file, properties)).toString();
        return Matcher.quoteReplacement(quoted.substring(1, quoted.length() - 1));
      });
      return Matcher.quoteReplacement(resolvedString);
    }));
  }

  private static String property(String name, Path file, Map<String, String> properties) {
    String value = properties.get(name);
    if (value == null) {
      throw new GradleException("Unknown Gradle property '" + name + "' in " + file);
    }
    return value;
  }

  static JsonElement merge(JsonElement base, JsonElement override) {
    if (!base.isJsonObject() || !override.isJsonObject()) {
      return override;
    }

    JsonObject merged = base.getAsJsonObject().deepCopy();
    for (String field : override.getAsJsonObject().keySet()) {
      JsonElement baseValue = base.getAsJsonObject().get(field);
      JsonElement overrideValue = override.getAsJsonObject().get(field);

      if (baseValue != null && baseValue.isJsonObject() && overrideValue.isJsonObject()) {
        merged.add(field, merge(baseValue, overrideValue));
      } else if (overrideValue.isJsonNull()) {
        merged.remove(field);
      } else {
        merged.add(field, overrideValue);
      }
    }
    return merged;
  }

}
