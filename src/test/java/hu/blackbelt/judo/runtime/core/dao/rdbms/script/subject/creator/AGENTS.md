# AGENTS.md — `src/test/java/hu/blackbelt/judo/runtime/core/dao/rdbms/script/subject/creator`

Interface for the script-test subjects: each subject supplies its PSM model builder and the script fragments that the tests substitute.

| File | Purpose |
| --- | --- |
| `SubjectCreator.java` | Interface with `getPsmTestModelBuilder`, `getPrep`, `getUse`, `getName`, `getReturnType`. Nested `SubjectCollectionCreator` adds `getCollectionSize`. Only file in this directory. |
