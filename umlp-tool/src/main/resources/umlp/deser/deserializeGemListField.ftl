<#-- (c) https://github.com/MontiCore/monticore -->
${tc.signature("cdName", "className", "fieldName")}
${cd4c.method("protected List<Long> deserialize${fieldName?cap_first} (JsonObject json)")}
  <#-- TODO: default values -->
  if(!json.hasMember("${fieldName}")){
    return new ArrayList<>();
  }
  return JsonListHelper.toList(json.getMember("${fieldName}").getAsJsonArray(), e -> e.getAsJsonNumber().getNumberAsLong());
