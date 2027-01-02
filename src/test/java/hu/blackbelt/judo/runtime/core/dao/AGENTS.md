# AGENTS.md — `src/test/java/hu/blackbelt/judo/runtime/core/dao`

Test of the insert DAO processor on the Northwind demo model. No database runs; only the statements are checked.

| File | Purpose |
| --- | --- |
| `InsertPayloadDaoProcessorTest.java` | JUnit test of `InsertPayloadDaoProcessor.insert` for `demo.services.OrderInfo`, on a model built by `PsmDefaultWorkflow` (dialect `hsqldb`, `ignoreAsm2Rdbms`, `ignoreAsm2Keycloak`); statements are not executed. Asserts 7 statements, including inserts for `Order`, `OrderDetail`, `Category` and `Product`. The `Disabled` import is unused. `//.identifier(UUID.randomUUID())` is commented-out code. |
