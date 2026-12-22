<#-- (c) https://github.com/MontiCore/monticore -->
<#-- The mock of an extended CD takes its gemIds from the mock of the extending domain: each mock counts on its own,
     so the objects of both domains would otherwise get the same gemIds -->
${tc.signature("domainManager")}
${cd4c.method("protected long _doGetFreeGemId()")}
return ${domainManager}.getFreeGemId();
