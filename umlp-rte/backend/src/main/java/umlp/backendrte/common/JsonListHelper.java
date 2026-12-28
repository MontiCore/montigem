/* (c) https://github.com/MontiCore/monticore */
package umlp.backendrte.common;

// RTE-P

import de.monticore.symboltable.serialization.json.JsonArray;
import de.monticore.symboltable.serialization.json.JsonElement;
import jsweet.lang.Async;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Converts JSON arrays for the generated DeSers.
 */
public class JsonListHelper {

  /** @return a new, mutable list of the converted elements of the array */
  @Async
  public static <T> List<T> toList(JsonArray array, Function<JsonElement, T> converter) {
    List<T> res = new ArrayList<>();
    for (JsonElement e : array.getValues()) {
      res.add(converter.apply(e));
    }
    return res;
  }
}
