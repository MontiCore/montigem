<#-- (c) https://github.com/MontiCore/monticore -->
${tc.signature( "assoc","sourceName","targetName","sourceType","targetType",
                "isSourceList","isTargetList","managerName", "hasOCL")}
${cd4c.method("public StatusResult doAction()")}

boolean targetLoaded = ${managerName}.isLoaded${targetType}(${targetName}GemId);
boolean sourceLoaded = ${managerName}.isLoaded${sourceType}(${sourceName}GemId);

if (targetLoaded) {
  ${targetType} target = ${managerName}.get${targetType}Sure(${targetName}GemId);
  <#if isSourceList>
  int index = ${sourceName}Index;
  // The sender's index is only valid if this list still holds the same ID there.
  if (index < 0 || index >= target._internal_get${sourceName?cap_first}GemList().size()
      || target._internal_get${sourceName?cap_first}GemList().getID(index) != ${sourceName}GemId) {
    index = target._internal_get${sourceName?cap_first}GemList().indexOfId(${sourceName}GemId);
  }
  if (index >= 0) {
    // The mutator taking an index loads the value to return it. This command only needs its ID.
    target._internal_remove${sourceName?cap_first}(java.util.Collections.singleton(index), NotificationScope.LOCAL);
    return StatusResult.ok(getId());
  }
  <#else>
  if (target.get${sourceName?cap_first}Gem().getGemId() == ${sourceName}GemId) {
    target._internal_set${sourceName?cap_first}(-1, NotificationScope.LOCAL);
    return StatusResult.ok(getId());
  }
  </#if>
}

if (sourceLoaded) {
  ${sourceType} source = ${managerName}.get${sourceType}Sure(${sourceName}GemId);
  <#if isTargetList>
  int index = ${targetName}Index;
  if (index < 0 || index >= source._internal_get${targetName?cap_first}GemList().size()
      || source._internal_get${targetName?cap_first}GemList().getID(index) != ${targetName}GemId) {
    index = source._internal_get${targetName?cap_first}GemList().indexOfId(${targetName}GemId);
  }
  if (index >= 0) {
    source._internal_remove${targetName?cap_first}(java.util.Collections.singleton(index), NotificationScope.LOCAL);
    return StatusResult.ok(getId());
  }
  <#else>
  if (source.get${targetName?cap_first}Gem().getGemId() == ${targetName}GemId) {
    source._internal_set${targetName?cap_first}(-1, NotificationScope.LOCAL);
    return StatusResult.ok(getId());
  }
  </#if>
}

// A pushed unlink can reach a client that never loaded either endpoint.
if (CommandManager.getParticipantId() == 0 && !targetLoaded && !sourceLoaded) {
  GeneralErrorCollector.reportSyncError();
  return StatusResult.error(getId());
}
return StatusResult.ok(getId());
