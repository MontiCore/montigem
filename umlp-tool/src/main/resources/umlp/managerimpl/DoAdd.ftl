<#-- (c) https://github.com/MontiCore/monticore -->
<#-- Links to the opposite sides of bidirectional associations are created by the builder, not here. -->
${tc.signature("name", "managerName")}
${cd4c.method("protected void _doAddWithScope${name}(${name} o, NotificationScope scope)")}
  known${name}s.put(o.getGemId(), o);
  _doAddRequiredObserver${name}(o);
  ${managerName?uncap_first}Observers.forEach(obs -> obs.maybeNotify${name}Added(o, scope));
