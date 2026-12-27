<#-- (c) https://github.com/MontiCore/monticore -->
${tc.signature("attrName")}
${cd4c.method("private List<String> get${attrName?cap_first}(JsonObject jsonObject)")}
  // Only String types supported -> Cf. LoadingTests - TestCommand_PrimitiveWList_iCT
  return JsonListHelper.toList(jsonObject.getMember("${attrName}").getAsJsonArray(), e -> e.getAsJsonString().getValue());
