# AGENTS.md — `src/test/java/hu/blackbelt/judo/runtime/core/dao/rdbms/rdbms`

Tests for the rdbms name resolver: SQL table, column and junction names for the northwind demo model.

| File | Purpose |
| --- | --- |
| `RdbmsResolverTest.java` | Checks `RdbmsResolver` SQL names for the northwind demo: table `T_ENTITIES_CATEGORY`, column `C_CATEGORY_NAME`, FK `C_PRODUCT_ID`, and junction table and opposite column names for bidirectional and unidirectional many-to-many references. `getPsmModel` builds the model from `Demo`. |
