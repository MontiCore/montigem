<#-- (c) https://github.com/MontiCore/monticore -->
${tc.signature( "attributename","classname","managerName", "isGem", "targetname", "hasOCL", "skipUncachedOwner")}
${cd4c.method("public StatusResult doAction()")}

<#if skipUncachedOwner>
// A pushed unlink has no local effect when its owner is absent from the client cache.
if (CommandManager.getParticipantId() != 0 && !${managerName}.isLoaded${classname}(gemId)) {
  return StatusResult.ok(getId());
}
</#if>
Optional<${classname}> ${classname?uncap_first}Opt = ${managerName}.${classname?uncap_first}Opt(gemId);
if(${classname?uncap_first}Opt.isEmpty()){
  // TODO AHe: add GemId to reportSyncError or replace with <Class>ErrorCollector.reportPersonNotPresent(gemId)...
  GeneralErrorCollector.reportSyncError();
  return StatusResult.error(getId());
}
<#if isGem>
  ${classname?uncap_first}Opt.get().remove${targetname?cap_first}ByIdSure(${targetname}GemId, NotificationScope.LOCAL);
<#else>
  ${classname?uncap_first}Opt.get().remove${attributename?cap_first}(indexInList, NotificationScope.LOCAL);
</#if>
return StatusResult.ok(getId());
