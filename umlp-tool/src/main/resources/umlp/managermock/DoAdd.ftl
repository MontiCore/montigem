<#-- (c) https://github.com/MontiCore/monticore -->
<#-- keyObservers: the key observers of the map roles that may hold objects of the class (GemMapKeyRole) -->
<#-- Links to the opposite sides of bidirectional associations are created by the builder, not here. -->
${tc.signature("name", "managerName", "keyObservers")}
${cd4c.method("protected void _doAddWithScope${name}(${name} o, NotificationScope scope)")}

${name?uncap_first}s.put(o.getGemId(), o);
${name?uncap_first}GemList.add(o);
if (!o.containsObserver(the${name}CommandObserver)) {
  o.addObserver(the${name}CommandObserver);
}
<#list keyObservers as keyObserver>
if (!o.containsObserver(${keyObserver})) {
  o.addObserver(${keyObserver});
}
</#list>

${managerName?uncap_first}Observers.forEach(obs -> obs.maybeNotify${name}Added(o, scope));
