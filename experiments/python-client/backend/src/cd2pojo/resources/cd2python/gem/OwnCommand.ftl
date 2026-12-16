${tc.signature("commandType", "params", "returnKind", "returnType", "package")}
<#include "cd2python.PythonMacros.ftl"> <#--Load macros-->
_command = montigem_runtime.commandmanager.Command(commandType="${commandType}"<#list params as p>, ${p.json}=<#if p.gem>montigem_runtime.gembase.gem_id_of(${p.name})<#else>${p.name}</#if></#list>)
_resp = await montigem_runtime.commandmanager.CommandManager.instance.send(_command)
if not _resp["successful"]:
<@indent>
  raise montigem_runtime.gembase.GemProtocolException("${commandType} not successful", command=_command, resp=_resp)
</@indent>
<#if returnKind == "GEM">
return montigem_runtime.gembase.DomainManager.for_package("${package}").adopt(${returnType}, _resp["value"])
<#elseif returnKind == "CONVERT">
return ${returnType}(_resp["value"])
<#elseif returnKind == "VALUE">
return _resp["value"]
</#if>
