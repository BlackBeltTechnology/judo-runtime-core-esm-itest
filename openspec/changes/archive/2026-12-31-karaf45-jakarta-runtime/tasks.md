## Tasks for judo-runtime-core-esm-itest

Part of feature: **karaf45-jakarta-runtime**

# judo-runtime-core-esm-itest (rank 10)

Change `karaf45-jakarta-runtime`. Build and test on JDK 21.

You may read (read-only) everything below the superproject checkout, with the shell; the user approved this. Nothing outside it, no writes outside the module. If you need a decision, write it down here and leave the task unticked instead of waiting for an answer.

- [x] Run `python openspec/changes/karaf45-jakarta-runtime/convert-jakarta.py <module>` from the superproject, in a commit of its own (design D2, D3)
  - Script run; it changed only the servlet dependency in `pom.xml`. The separate commit is left to the orchestrator, agents do not commit.
- [x] Fix what is not mechanical: `Import-Package` ranges, SCR descriptors, library versions, changed APIs
  - Nothing to fix: the script left no manual places. The sources use only `javax.sql` and `javax.transaction`, which stay (design D3). Jackson stays at 2.17.2, the version of `judo-runtime-core`.
- [x] Set `<revision>` in `pom.xml` from 1.0.0 to 2.0.0, keep a `-SNAPSHOT` suffix if there is one (design D5)
  - `2.0.0-SNAPSHOT`; the default named in `AGENTS.md` follows.
- [x] The module build passes, with the command from the agent prompt
  - Passed on JDK 21.0.7 with HSQLDB: 978 tests in each query model mode, 0 failures, 10 skipped. PostgreSQL was not run.

