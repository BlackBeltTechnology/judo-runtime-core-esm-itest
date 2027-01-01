## Why

This change is part of the multi-module feature: **karaf45-jakarta-runtime**

### Master Feature Context
> Batch position 3 of 4. `karaf45-jakarta-spike` has the verdict `GO`; the scope comes from its findings.

## Why

Karaf 4.4 does not run on JDK 25, so the Karaf runtime of JUDO is limited to Java 21. Karaf 4.5 supports both. It runs on Java 21, which lets JUDO move the container first and the JDK later.

Karaf 4.5 uses Jakarta EE. Inside one container a bundle that uses `javax.ws.rs` or `javax.servlet` cannot work with services of the `jakarta` packages. Libraries, runtime, generators and application code therefore have to move together.

## What Changes

- **BREAKING**: Karaf 4.4.7 and 4.4.8 become 4.5.1, still on Java 21.
- **BREAKING**: REST, servlet and JAXB move from `javax.*` to `jakarta.*` in runtime, generators and templates. All other `javax` packages stay, because Karaf 4.5 and the libraries still work with them.
- CXF moves to 4.2.5, Jetty to 12, Jackson to 2.23.1. CXF 4 has no Karaf support any more, so JUDO maintains its own feature file and five classes.
- **BREAKING**: a new major version. Karaf 4.4 and the `javax` line get no more fixes after the switch.
- A migration guide for custom operations, interceptors and hand-written REST code.

## Capabilities

### New Capabilities
- `jakarta-karaf-runtime`: running JUDO applications on Karaf 4.5 with Jakarta APIs.

### Modified Capabilities
None at master level.

## Impact

- **19 modules** need real changes. Most work: `judo-platform`, `judo-runtime-core`, `cxf-jaxrs-application-manager`.
- **20 modules** only need the conversion script, for their integration tests.
- **Applications**: regenerate, and convert custom code that uses `javax` APIs.
- `judo-documentation` gets the migration guide; two of its pages show `javax.ws.rs` code.
- **`standalone-guice-runtime`** uses the same `judo-runtime-core` and moves to Jakarta too. Its application jars are rebuilt, or converted with Eclipse Transformer. Decided on 2026-12-30.
- **Out of scope**: JDK 25, removing Karaf, Spring Boot 4, the lightweight Karaf services (`karaf-web`, `karaf-light`).


### Module-Specific Context (judo-runtime-core-esm-itest)
# judo-runtime-core-esm-itest — module agent doctrine

## Module purpose

`judo-runtime-core-esm-itest` is the estate's end-to-end proof that a JUDO model
actually becomes a working database application: each test builds an ESM model
in-memory with the `judo-meta-esm` fluent builders, drives the **real**
transformation chain ESM → PSM → ASM + RDBMS via judo-tatami, generates a
Liquibase changelog from the RDBMS model, applies that changelog to a **live SQL
database**, then exercises the generated schema through the production
`DAO`/`Dispatcher`/`Query` APIs wired by Google Guice — and asserts on the
payloads that come back. Nothing is mocked below the model layer; the SQL that
runs is the SQL a deployed JUDO application would run.

Artifact: `hu.blackbelt.judo.runtime:judo-runtime-core-esm-itest`, Java 21,
built with the bundled Maven wrapper. It ships no production code — the classes
under `src/main/java` are the reusable test harness (fixtures + JUnit 5
extensions), published so sibling runtime projects can reuse them.

**What infrastructure the tests need.** The default dialect is `hsqldb`, an
in-memory database requiring nothing external — that path runs on a bare JDK.
Selecting `-Ddialect=postgresql` switches `JudoDatasourceFixture` to a
TestContainers-managed container and therefore **requires a running Docker
daemon**; `-Dcontainer=yugabytedb` swaps in the distributed
PostgreSQL-compatible YugabyteDB image instead. The PostgreSQL image is not
stock: the `postgresql-docker-build` profile (auto-activated by
`-Ddialect=postgresql`) builds `blackbelt-hu-postgresql:latest` from the
module's own `Dockerfile` before tests start, and the container is launched with
`TZ`/`PGTZ` set from `-Dtz` so timezone-sensitive temporal assertions are
reproducible. Atomikos supplies JTA transaction management; Spring JDBC/TX
supplies the `DataSourceTransactionManager`.

**What a failure here actually indicates.** A red test in this module is almost
never a bug in this module. Because the full pipeline runs per test, a failure
localizes to one of: a tatami transformation regression (ESM→PSM, PSM→ASM,
ASM→RDBMS), a wrong Liquibase changelog / generated DDL, a defect in
`judo-runtime-core`'s DAO, query-builder or expression evaluation, or a
dialect-specific divergence (something that passes on HSQLDB and fails on
PostgreSQL is a SQL-generation portability bug, not a test bug). Read the
failing SQL and the generated schema before touching the assertion.

## Reactor map

`pom.xml` declares **no `<modules>`** — this is a single-module (non-aggregator)
reactor.

<modules>
  (none — single-module test reactor)
</modules>

What this one POM contributes beyond a plain test build:

- **`judo-runtime-core-dependencies` BOM import** — pins the whole runtime /
  tatami / meta-model dependency set so tests compile against one coherent
  estate version.
- **`build-helper-maven-plugin`** (`add-source`, `add-test-source`) — folds the
  generated source roots into the compile and test-compile paths.
- **`judo-psm-generator-maven-plugin`** (`execute-psm-sdk-generation`, bound to
  `generate-test-sources`) — generates the PSM SDK (api / operation / impl /
  osgi / internal-wrapper flavours, with optional types and payload validator)
  from the published `northwind-psm.model` into
  `target/generated-test-sources`, so the SDK generator itself is exercised by
  every build.
- **`maven-surefire-plugin`** — forces `-Dfile.encoding=UTF-8` and the Java 21
  `--add-opens java.base/{java.lang,java.util,java.time}=ALL-UNNAMED` flags
  needed by the reflective fixture wiring; `trimStackTrace` is off so failures
  carry full traces. It runs the suite **twice** (persisted-query-model, TP-28):
  `default-test` in query model mode `build`, and the execution `query-model-load`
  with `judo.queryModel.mode=load` (strict restore from the saved
  `<name>-query.model`; reports in `target/surefire-reports-query-model-load`).
  `-DskipQueryModelLoadRun=true` leaves out the second run; a single mode:
  `-Djudo.queryModel.mode=<mode> -DskipQueryModelLoadRun=true`.
- **`flatten-maven-plugin`** — resolves `${revision}` into the deployed POM.
- **`jacoco-maven-plugin`** / **`sonar-maven-plugin`** — coverage and static
  analysis; `lombok-maven-plugin` and `maven-javadoc-plugin` complete the
  release-artifact set.

## Architecture pointers

**Test harness (`src/main/java/.../dao/rdbms/fixture`).** `JudoRuntimeFixture`
is the centre: its `init(model, datasourceFixture)` runs the transformation
workflow, keeps the `LiquibaseModel` and the `Asm2RdbmsTransformationTrace`, and
builds the Guice `Injector` that hands tests their `DAO`. The ESM→PSM step uses the ETL entry `hu.blackbelt.judo.tatami.esm2psm.etl.Esm2Psm` (also `dispatcher/RequestConverterTest`), so the pom depends on add-on `judo-tatami-esm2psm-etl` (`${judo-tatami-version}`); core `judo-tatami-esm2psm` alone is Zeta-only. See change: split-etl-artifacts. `JudoRuntimeExtension`
is the JUnit 5 `ParameterResolver` + `BeforeEachCallback` that injects it into
test methods. `JudoDatasourceFixture` owns the JDBC `DataSource` lifecycle and
reads the `dialect` / `container` / `tz` system properties; it is exposed either
as a shared singleton (`JudoDatasourceSingletonExtension`) or per test class
(`JudoDatasourceByClassExtension`). `YugabytedbSQLContainer` is the
TestContainers binding for YugabyteDB, and a composite classloader supports
loading dynamically generated code. The fixture obtains its `QueryFactory`
through `QueryModelLoadOrBuild` (`judo.queryModel.mode` / `setQueryModelMode`:
`build` default, strict `load` forces the save-and-reload path); see
`fixture/AGENTS.md`. See change: persisted-query-model.

**Test suites (`src/test/java`).** Roughly 75 test classes. The bulk sit under
`dao/rdbms/` and cover CRUD, relations, containment, inheritance, filtering,
pagination, ordering, defaults, cardinality, optimistic locking, casting,
measures, temporal types, sequences, sets, ranges and masks; `dao/rdbms/script/`
covers script evaluation (decimal division, escaped characters, fully-qualified
names, statistics, transient features, unset, whitespace); `dao/rdbms/rdbms/`
covers the RDBMS resolver and `dao/rdbms/custom/` custom type converters;
`dispatcher/` covers HTTP request conversion; `tatami/asm2query/` covers the transfer-object binding collector and relation binding (moved from `runtime/core/expression/`); `query/` covers the query factory and
recursive composition.

**Model & metamodel stack.** Eclipse EMF/Ecore carries the ESM, PSM, ASM and
RDBMS metamodels; judo-tatami performs the transformations; Epsilon Runtime
performs model validation (opt-in, see build commands); Liquibase generates and
applies the schema. Test-side tooling is JUnit Jupiter 5 + Hamcrest + Mockito +
TestContainers; Lombok reduces boilerplate.

## Build commands

Use the bundled Maven wrapper (`./mvnw`), never a repo-root `mvn`.

```bash
# Full build + test with HSQLDB (default)
./mvnw clean install

# Build without tests
./mvnw clean install -DskipTests

# Run all tests
./mvnw clean test

# Test with PostgreSQL (requires Docker)
./mvnw clean test -Ddialect=postgresql

# Test with YugabyteDB
./mvnw clean test -Ddialect=postgresql -Dcontainer=yugabytedb

# Test with timezone alignment
./mvnw clean install -Ddialect=postgresql -Dtz=Europe/Budapest -Duser.timezone="Europe/Budapest"

# Run a single test class
./mvnw test -Dtest=FilterTest

# Run a single test method
./mvnw test -Dtest=FilterTest#testMethodName

# Enable jOOQ
./mvnw clean test -DjooqEnabled

# Enable model validation
./mvnw clean test -DvalidateModels=true

# Code coverage report
./mvnw clean test jacoco:report
# Report at: target/site/jacoco/index.html
```

### Maven profiles

| Profile | Purpose |
|---------|---------|
| `sign-artifacts` | GPG-sign artifacts for release |
| `release-dummy` | Dummy distribution repository for testing |
| `release-judong` | Deploy to JudoNG Nexus repository |
| `release-central` | Deploy to Maven Central (OSSRH) |
| `coverage` | Enable JaCoCo code coverage instrumentation |
| `generate-github-asciidoc-diagrams` | Generate diagram images for documentation |
| `update-source-code-license` | Update license headers in all source files |
| `postgresql-docker-build` | Auto-activates on `-Ddialect=postgresql`; builds the `blackbelt-hu-postgresql:latest` image from the module `Dockerfile` via `docker-maven-plugin` before tests. Also used in CI to run fresh PostgreSQL container tests after the main HSQLDB build. |

Build configuration lives in the module POM (dependencies, plugins, profiles,
version properties). Logging during tests is driven by the root
`logback-test.xml`, overridable through the `logback-test-config` property that
Surefire passes as `logback.configurationFile`; a test-scoped `logback.xml`
sits under `src/test/resources`. The `Dockerfile` at the module root is the
build context for the custom PostgreSQL image described above. CI lives in
`.github/workflows` — the main build/test/deploy/tag workflow, a manual release
workflow, and auto-merge for release PRs.

## Development environment

**Required:**
- Java 21 JDK
- Maven 3.9.4+ (or use `./mvnw`)
- Docker (for PostgreSQL/YugabyteDB tests)

**Recommended IDE settings:**
- Disable Java auto-format (project does not enforce a formatter)
- Disable organize imports on save
- Disable auto-build (use Maven explicitly)
- See `.vscode/settings.json` and `.zed/settings.json` for preconfigured settings

## Git workflow

- **Main branch:** `develop`
- **Release branches:** `release/*`
- **Production:** `master`
- **Feature branches:** `feature/JNG-NNN_summary`
- **Versioning:** `${revision}` property, default `1.0.0-SNAPSHOT`
- **CI versioning:** `major.minor.qualifier.timestamp_commitId_branchName` on develop
- **Rule:** Every commit must reference a JIRA ticket (`JNG-xxx`)

## Code instructions

1. First think through the problem, read the codebase for relevant files.
2. Before you make any major changes, check in with me and I will verify the plan.
3. Please every step of the way just give me a high level explanation of what changes you made.
4. Make every task and code change you do as simple as possible. We want to avoid making any massive or complex changes. Every change should impact as little code as possible. Everything is about simplicity.
5. Maintain a documentation file that describes how the architecture of the app works inside and out.
6. Never speculate about code you have not opened. If the user references a specific file, you MUST read the file before answering. Make sure to investigate and read relevant files BEFORE answering questions about the codebase. Never make any claims about code before investigating unless you are certain of the correct answer - give grounded and hallucination-free answers.
7. For implementation use TDD (Test-Driven Development): write or update tests first to define the expected behaviour, verify they fail, then write the minimal implementation to make them pass.
8. Use DRY (Don't Repeat Yourself): extract reusable logic into separate classes, utilities, or components. If the same pattern appears in multiple places, refactor it into a shared helper.

## Important notes

1. This is a **test-only project** — the main source (`src/main/java`) contains test infrastructure, not production code.
2. `JudoRuntimeFixture` runs the **full JUDO transformation pipeline** for each test — this is computationally expensive, so tests are slower than typical unit tests.
3. HSQLDB tests require no external dependencies; PostgreSQL tests require a running Docker daemon.
4. The `@AfterEach` teardown calling `runtimeFixture.dropDatabase()` is essential — omitting it causes test pollution.
5. Models are built programmatically using fluent builders from `judo-meta-esm` — there are no `.esm` model files.
6. The Surefire plugin is configured with `--add-opens` flags for Java 21 module system compatibility.
7. JaCoCo coverage reports aggregate at the `judo-runtime-core-tests-aggregator` level (sibling project).
8. The `postgresql-docker-build` profile is used in CI to run fresh PostgreSQL container tests after the main HSQLDB build.

## Project facts

- **Repository:** BlackBeltTechnology/judo-runtime-core-esm-itest
- **License:** Eclipse Public License 2.0 (EPL-2.0) / GPL 2.0 with Classpath Exception
- **Java version:** 21
- **Build system:** Maven 3.9.4+ with Maven Wrapper (`./mvnw`)

## Related documentation

- [README.md](README.md) — project overview with architecture diagrams
- [CONTRIBUTING.md](CONTRIBUTING.md) — contribution guide
- [.github/CIFLOW.md](.github/CIFLOW.md) — CI/CD workflow documentation with Mermaid diagrams
- [judo-community CONTRIBUTING](https://github.com/BlackBeltTechnology/judo-community/blob/develop/CONTRIBUTING.adoc) — parent project contribution guide

<!-- dox-doctrine -->
## Documentation Update Protocol (WRITE discipline)

Per-directory `AGENTS.md` files form a tree. Each directory `AGENTS.md` is the
per-file record for the files in that directory. This module-root `AGENTS.md`
holds doctrine + architecture pointers only — never a per-file index.

**Keep the root lean.** This file loads into every agent turn — every byte costs
tokens on every turn. A verbose root file buries the rules the model must follow
(signal dilution) and measurably degrades adherence; a lean file keeps doctrine
salient. Default assumption: your update does NOT belong in the root — route it
by the table below.

**Route every doc update by kind:**

| Kind of update | Goes in |
|---|---|
| New file in a directory, or its per-file detail / change history | Nearest directory `AGENTS.md`. Add a `` | `<basename>` | <purpose> | `` row, path-alphabetical. |
| Data flow, protocol, architecture rationale | `docs/architecture.md` or a `docs/<topic>.md` |
| End-user / developer setup | `README.md` |
| Cross-cutting rule every agent needs every turn (rare) | this module-root `AGENTS.md` |

**Read before editing (chain walk).** Before editing a file, read the nearest
`AGENTS.md` chain root→leaf so you know the file's recorded purpose, contracts,
and change history. Do not edit blind.

**Update after editing (closeout pass).** After changing a file, update its row
in the nearest directory `AGENTS.md`: find the file's row, update its purpose in
place; if absent, add it in path-alphabetical order. New directory → scaffold
its `AGENTS.md`. One row per file. The purpose carries a one-line summary, key
exported symbols, contracts/invariants, and `See change: <id>` history.

**Row style (caveman).** Short declarative fragments. Drop articles. Subject →
verb → object, present tense. One fact per row. Prefer concrete tokens (paths,
symbols, env vars) over prose. Keep identifiers verbatim.

**Size rule — split an over-large directory `AGENTS.md` file-based.** pi
auto-injects a directory `AGENTS.md` on every turn when cwd sits at/below it, so
an over-large directory `AGENTS.md` is not supported. Split it file-based: a row
exceeding the length threshold promotes to a per-file `<File>.AGENTS.md`
sidecar carrying that file's full detail (including every `See change:`). The
sidecar is pull-only — its name is not `AGENTS.md`, so pi never auto-injects it
— yet it stays search-indexed (`agents` doc_type). The directory `AGENTS.md`
keeps a one-line summary plus a `→ see `<File>.AGENTS.md`` pointer. Rows within
the threshold stay verbatim (lossless).

## Finding docs (READ discipline)

`kb_*` tools are faster and cheaper than raw search — they return a one-line
purpose + key exports per file, not raw bytes. **This fires on the ACTION, not
the intent** — before you `grep`/`rg` for a symbol, `cat`/read a file to learn
what it does, or chase an import, the kb call goes first. It fires **even
mid-task when you already know the file**; knowing the file does not exempt you.
When your reflex is the left column, run the right column instead:

| You're about to… | Do this FIRST instead |
|---|---|
| `grep -rn "SymbolName" src/` — find where a fn / type / const lives | `kb_search --doc-type agents "SymbolName"` — tree indexes key exports per file |
| `grep -rn "feature\|topic" src/` — how does X work / where's X handled | `kb_search "feature topic"` |
| `cat` / read a file just to learn its purpose before editing | `kb agents <path>` — one-line purpose + exports + change history |
| chase imports / callers across files | `kb_neighbors <path\|heading>` |
| read one doc section in full | `kb_get <path> <section>` |

**Fall-through (explicit):** if the kb call returns nothing relevant, `rg` /
source read is allowed — then add the missing directory `AGENTS.md` row per the
WRITE discipline. kb does NOT replace grep; it goes first.


## What Changes

Changes specific to `judo-runtime-core-esm-itest` as part of the karaf45-jakarta-runtime feature.
See design.md and tasks.md for implementation details.
