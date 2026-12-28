<#-- (c) https://github.com/MontiCore/monticore -->
${tc.signature("attrName")}
${cd4c.method("private List<Long> get${attrName?cap_first}(JsonObject jsonObject)")}
  return JsonListHelper.toList(jsonObject.getMember("${attrName}").getAsJsonArray(), e -> e.getAsJsonNumber().getNumberAsLong());
