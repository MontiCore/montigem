package resources.exectests;

import de.monticore.symboltable.serialization.JsonParser;
import de.monticore.symboltable.serialization.json.JsonObject;
import umlp.backendrte.common.JsonListHelper;
import util.JSweetTest;

import java.util.ArrayList;
import java.util.List;

/** Same code as in deserializeGemListField.ftl; keep both in sync */
public class JsonIdListRuntimeCheck {

  private static final String JSON = "{\"ids\": [3, 1, 2, 1], \"empty\": [], \"names\": [\"b\", \"\", \"a\"], \"flags\": [true, false]}";

  private static List<Long> deserialize(JsonObject json, String name) {
    if (!json.hasMember(name)) {
      return new ArrayList<>();
    }
    return JsonListHelper.toList(json.getMember(name).getAsJsonArray(), e -> e.getAsJsonNumber().getNumberAsLong());
  }

  private static String print(List<Long> ids) {
    String res = ids.size() + ":";
    for (long id : ids) {
      res += id + ",";
    }
    return res;
  }

  @JSweetTest
  public static String severalIds() {
    return print(deserialize(JsonParser.parseJsonObject(JSON), "ids"));
  }

  @JSweetTest
  public static String emptyArray() {
    return print(deserialize(JsonParser.parseJsonObject(JSON), "empty"));
  }

  @JSweetTest
  public static String missingMember() {
    return print(deserialize(JsonParser.parseJsonObject(JSON), "missing"));
  }

  @JSweetTest
  public static String mutableCopy() {
    JsonObject json = JsonParser.parseJsonObject(JSON);
    List<Long> ids = deserialize(json, "ids");
    ids.add(7L);
    return print(ids) + print(deserialize(json, "ids"));
  }

  @JSweetTest
  public static String strings() {
    JsonObject json = JsonParser.parseJsonObject(JSON);
    List<String> names = JsonListHelper.toList(json.getMember("names").getAsJsonArray(), e -> e.getAsJsonString().getValue());
    return names.size() + ":" + String.join(",", names);
  }

  @JSweetTest
  public static String booleans() {
    JsonObject json = JsonParser.parseJsonObject(JSON);
    List<Boolean> flags = JsonListHelper.toList(json.getMember("flags").getAsJsonArray(), e -> e.getAsJsonBoolean().getValue());
    return flags.size() + ":" + flags.get(0) + "," + flags.get(1);
  }
}
