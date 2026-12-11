<#-- (c) https://github.com/MontiCore/monticore -->
<#-- name: the CD of the manager, mockName: the mock to instantiate (the mock of the CD or a delegating mock,
     e.g., TestModule4ItTestModuleMock), superDelegateManagerNames: the delegating mocks of the extended CDs -->
${tc.signature("name", "mockName", "superDelegateManagerNames")}
${cd4c.method("public static ${name}Mock init()")}
<#if superDelegateManagerNames?has_content>
// Init the mocks of the extended CDs (e.g., of modules) first
</#if>
<#list superDelegateManagerNames as sdm>
${sdm}.init();
</#list>
${mockName} i = new ${mockName}();
${name}Manager.setInstance(i);
return i;
