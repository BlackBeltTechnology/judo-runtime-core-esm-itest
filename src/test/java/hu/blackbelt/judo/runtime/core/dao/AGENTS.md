# AGENTS.md — `src/test/java/hu/blackbelt/judo/runtime/core/dao`

Integration test of DAO processors, run against the Northwind demo model on HSQLDB.

| File | Purpose |
| --- | --- |
| `InsertPayloadDaoProcessorTest.java` | JUnit test of `InsertPayloadDaoProcessor.insert` for `demo.services.OrderInfo`, built by `PsmDefaultWorkflow` on HSQLDB. Asserts 7 statements, including inserts for `Order`, `OrderDetail`, `Category` and `Product`. The `Disabled` import is unused. `//.identifier(UUID.randomUUID())` is commented-out code. |
