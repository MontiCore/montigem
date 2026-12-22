<#-- (c) https://github.com/MontiCore/monticore -->
<#--
  Idempotent: the updated row may already exist, e.g. when it was written by the insert of a built object.
  Deletes the previous row and adds the updated row (with the add statement, which skips existing rows)
  in one transaction.
-->
${tc.signature("assocName", "assocStart", "assocEnd", "startIsLeft")}
${cd4c.method("public void update${assocEnd?cap_first}(long ${assocStart}GemId, long old${assocEnd?cap_first}GemId, long updated${assocEnd?cap_first}GemId)")}
  ensureUpdate${assocEnd?cap_first}Created();
  ensureAdd${assocName?cap_first}Created();
  try (Connection connection = DatabaseAccessManager.getConnection()) {
    connection.setAutoCommit(false);
    try (PreparedStatement delete = connection.prepareStatement(update${assocEnd?cap_first});
         PreparedStatement add = connection.prepareStatement(add${assocName?cap_first})) {
      delete.setLong(1, ${assocStart}GemId);
      delete.setLong(2, old${assocEnd?cap_first}GemId);
      delete.setLong(3, updated${assocEnd?cap_first}GemId);
      delete.executeUpdate();
<#if startIsLeft>
      add.setLong(1, ${assocStart}GemId);
      add.setLong(2, updated${assocEnd?cap_first}GemId);
<#else>
      add.setLong(1, updated${assocEnd?cap_first}GemId);
      add.setLong(2, ${assocStart}GemId);
</#if>
      add.executeUpdate();
      connection.commit();
    } catch (SQLException e) {
      connection.rollback();
      throw e;
    } finally {
      connection.setAutoCommit(true);
    }
  } catch (SQLException e) {
    throw new RuntimeException(e);
  }
