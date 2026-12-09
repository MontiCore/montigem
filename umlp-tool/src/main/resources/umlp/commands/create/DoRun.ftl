<#-- (c) https://github.com/MontiCore/monticore -->
<#--
  assocs: the bidirectional associations of the created class; sideToManager: the manager of each opposite type
  The server links the loaded opposite objects with GLOBAL scope, so every participant that loaded one of them
  learns about the link, even if the creating client cannot send it (e.g. the opposite object is not loaded there).
-->
${tc.signature("classname", "managerName", "packagename", "hasOCL", "assocs", "sideToManager")}
${cd4c.method("public StatusResult doAction()")}
<#assign obj = classname?uncap_first>

${managerName}.addWithScope${classname}(${obj}, NotificationScope.LOCAL);
<#if assocs?has_content>
if (CommandManager.getParticipantId() == 0) {
<#list assocs as assoc>
  <#assign type = assoc.getSymbol().getType().print()>
  <#assign otherManager = sideToManager[assoc.getName()]>
  <#assign otherSide = assoc.getSymbol().getOtherSide().getAssocSide()>
  <#assign otherMutator><#if genService.isList(otherSide)>add<#else>set</#if>${otherSide.getName()?cap_first}</#assign>
  <#if genService.isList(assoc)>
  for (long ${assoc.getName()}Id : ${obj}._internal_get${assoc.getName()?cap_first}GemList().getIDs()) {
    if (${otherManager}.isLoaded${type}(${assoc.getName()}Id)) {
      ${otherManager}.get${type}Sure(${assoc.getName()}Id).${otherMutator}(${obj}, NotificationScope.GLOBAL);
    }
  }
  <#else>
  long ${assoc.getName()}Id = ${obj}.get${assoc.getName()?cap_first}Gem().getGemId();
  if (${assoc.getName()}Id != -1 && ${otherManager}.isLoaded${type}(${assoc.getName()}Id)) {
    ${otherManager}.get${type}Sure(${assoc.getName()}Id).${otherMutator}(${obj}, NotificationScope.GLOBAL);
  }
  </#if>
</#list>
}
</#if>
return StatusResult.ok(getId());
