/* (c) https://github.com/MontiCore/monticore */
package map;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * For-each loops over the entries of a map. The loop variable has the nested type Entry of Map,
 * declared explicitly or inferred via var, with known, unknown (wildcard) or no (raw) type arguments.
 */
public class ForEachMapEntry {

  public int sumExplicit(Map<String, Integer> values) {
    int sum = 0;
    for (Map.Entry<String, Integer> entry : values.entrySet()) {
      sum += entry.getValue();
    }
    return sum;
  }

  public int sumVar(Map<String, Integer> values) {
    int sum = 0;
    for (var entry : values.entrySet()) {
      sum += entry.getValue();
    }
    return sum;
  }

  public int countWildcard(Map<?, ?> values) {
    int count = 0;
    for (Map.Entry<?, ?> entry : values.entrySet()) {
      if (entry.getKey() != null) {
        count++;
      }
    }
    return count;
  }

  public int countWildcardVar(Map<?, ?> values) {
    int count = 0;
    for (var entry : values.entrySet()) {
      if (entry.getKey() != null) {
        count++;
      }
    }
    return count;
  }

  @SuppressWarnings({ "rawtypes" })
  public int countRaw(Map values) {
    int count = 0;
    for (Object o : values.entrySet()) {
      Map.Entry entry = (Map.Entry) o;
      if (entry.getKey() != null) {
        count++;
      }
    }
    return count;
  }

  public int sumEntrySetVariable(Map<String, Integer> values) {
    int sum = 0;
    Set<Map.Entry<String, Integer>> entries = values.entrySet();
    for (var entry : entries) {
      sum += entry.getValue();
    }
    return sum;
  }

  public int sumEntryList(Map<String, Integer> values) {
    int sum = 0;
    List<Map.Entry<String, Integer>> entries = new ArrayList<>(values.entrySet());
    for (Map.Entry<String, Integer> entry : entries) {
      sum += entry.getValue();
    }
    return sum;
  }
}
