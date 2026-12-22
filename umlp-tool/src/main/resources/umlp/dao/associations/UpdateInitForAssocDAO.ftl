<#-- (c) https://github.com/MontiCore/monticore -->
${tc.signature("assocSideName", "startSideSQLName", "endSideSQLName", "sqlTable")}
${cd4c.method("public void ensureUpdate${assocSideName?cap_first}Created()")}
if(update${assocSideName?cap_first} == null) {
  // Deletes the previous row unless it is the updated one; the update method then adds the updated row if absent
  update${assocSideName?cap_first} =
    "DELETE FROM ${sqlTable} " +
    "WHERE ${startSideSQLName}_id = ? AND ${endSideSQLName}_id = ? AND ${endSideSQLName}_id <> ?";
}
