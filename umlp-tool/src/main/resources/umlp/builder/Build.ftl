<#-- (c) https://github.com/MontiCore/monticore -->
<#--
  The build method is generated to allow object creation.
  The manager only registers the object; the build links the opposite sides of bidirectional associations
  with GLOBAL scope, so local observers and the other participants learn about the link. The database already
  holds the link from the insert of this object; the association DAOs write idempotently.
  For objects built by a client, the server additionally links its loaded opposite sides when it receives the
  create command (commands/create/DoRun.ftl), so it does not depend on the follow-up commands of the client.
-->
${tc.signature("name", "managerName", "assocList", "isSingleton")}
${cd4c.method("public Optional<${name}> build()")}

if (!buildFinished) {
  buildFinished = true;
  if (!isBuildable()) {
    return Optional.empty();
  }

<#list assocList as assoc>
    <#if genService.isMultiValued(assoc)>
      this._${assoc.getName()}.build();
    <#else>
    {
      boolean needsBuild = this._${assoc.getName()}.getLoadingState() == LoadingState.LOADED
                            && !this._${assoc.getName()}.get().isBuildFinished();
      if (needsBuild) {
        boolean buildFailed = this._${assoc.getName()}.get().build().isEmpty();
        if(buildFailed){
          //let the build fail
          ${name}ErrorCollector.report${assoc.getName()?cap_first}Invalid(this);
          return Optional.empty();
        }
      }
    }
    </#if>
</#list>

    if(!INTERNAL_deser_mode) {
    <#if !isSingleton>
      ${managerName}.add${name}(this);
    </#if>

<#list assocList as assoc>
  <#if genService.isList(assoc)>
    <#if genService.isBidirectional(assoc)>
      <#assign otherSide=assoc.getSymbol().getOtherSide().getAssocSide()>
      <#assign thisType=assoc.getSymbol().getType().print()>
      for (${thisType} id: this._${assoc.getName()}) {
          <#if genService.isList(otherSide)>
            id.add${otherSide.getName()?cap_first}(this, NotificationScope.GLOBAL);
          <#else>
            id.set${otherSide.getName()?cap_first}(this, NotificationScope.GLOBAL);
          </#if>
      }
    </#if>
  <#else>
    <#if genService.isBidirectional(assoc)>
      <#assign otherSide=assoc.getSymbol().getOtherSide().getAssocSide()>
      if (this._${assoc.getName()}.getLoadingState() == LoadingState.LOADED) {
      <#if genService.isList(otherSide)>
        if (!this._${assoc.getName()}.get().get${otherSide.getName()?cap_first}List().contains(this)) {
          this._${assoc.getName()}.get().add${otherSide.getName()?cap_first}(this, NotificationScope.GLOBAL);
        }
      <#else>
        this._${assoc.getName()}.get().set${otherSide.getName()?cap_first}(this, NotificationScope.GLOBAL);
      </#if>
      }
      </#if>
    </#if>
</#list>
}
${name?uncap_first}Observers.forEach(obs -> obs.notifyBuild(this)); //+ an initial notification
}
return Optional.of(this);

