# JUDO Runtime Core ESM ITest - Project Documentation

## Project Overview


**Repository:** BlackBeltTechnology/judo-runtime-core-esm-itest
**License:** Eclipse Public License 2.0 (EPL-2.0) / GPL 2.0 with Classpath Exception
**Java Version:** 21
**Build System:** Maven 3.9.4+ with Maven Wrapper (`./mvnw`)

1. This is the integration test suite for the JUDO runtime framework's RDBMS data access layer
2. Tests validate the complete ESM → PSM → ASM → RDBMS transformation pipeline by building models programmatically and exercising DAO operations against real databases
3. Supports HSQLDB (in-memory, default), PostgreSQL, and YugabyteDB via TestContainers
4. Contains ~75 integration test classes covering CRUD, relations, inheritance, filtering, pagination, expressions, scripts, and more
5. Uses custom JUnit 5 extensions for dependency injection of runtime fixtures and datasources

## Code Instructions

1. First think through the problem, read the codebase for relevant files.
2. Before you make any major changes, check in with me and I will verify the plan.
3. Please every step of the way just give me a high level explanation of what changes you made.
4. Make every task and code change you do as simple as possible. We want to avoid making any massive or complex changes. Every change should impact as little code as possible. Everything is about simplicity.
5. Maintain a documentation file that describes how the architecture of the app works inside and out.
6. Never speculate about code you have not opened. If the user references a specific file, you MUST read the file before answering. Make sure to investigate and read relevant files BEFORE answering questions about the codebase. Never make any claims about code before investigating unless you are certain of the correct answer - give grounded and hallucination-free answers.
7. For implementation use TDD (Test-Driven Development): write or update tests first to define the expected behaviour, verify they fail, then write the minimal implementation to make them pass.
8. Use DRY (Don't Repeat Yourself): extract reusable logic into separate classes, utilities, or components. If the same pattern appears in multiple places, refactor it into a shared helper.

## Directory Structure

```
judo-runtime-core-esm-itest/
├── src/
│   ├── main/java/.../fixture/     # Test infrastructure (JUnit 5 extensions, fixtures)
│   ├── test/java/.../              # Integration test classes
│   ├── test/resources/             # Logback config, test models
│   └── test/models/                # Additional test model files
├── .github/workflows/              # CI/CD GitHub Actions (10 workflows)
├── pom.xml                         # Maven build configuration (single module)
├── logback-test.xml                # Test logging configuration
├── mvnw / mvnw.cmd                 # Maven wrapper scripts
├── Dockerfile                      # Container build config
└── LICENSE.txt                     # EPL 2.0 / GPL 2.0 dual license
```

## Core Modules

This is a single-module Maven project (no `<modules>` in pom.xml). The code is organized by package:

### Test Infrastructure (`src/main/java`)

| Class | Purpose |
|-------|---------|
| `JudoRuntimeFixture` | Core fixture: builds ESM models, runs full transformation pipeline (ESM→PSM→ASM→RDBMS→Liquibase), provides DAO instances. Uses Google Guice for DI. |
| `JudoRuntimeExtension` | JUnit 5 `ParameterResolver` + `BeforeEachCallback` — creates and injects `JudoRuntimeFixture` into test methods |
| `JudoDatasourceFixture` | Manages JDBC DataSource lifecycle — HSQLDB in-memory or PostgreSQL/YugabyteDB via TestContainers |
| `JudoDatasourceSingletonExtension` | JUnit 5 extension providing a shared singleton datasource across all test classes |
| `JudoDatasourceByClassExtension` | JUnit 5 extension providing a per-class datasource |
| `YugabytedbSQLContainer` | TestContainers wrapper for YugabyteDB |
| `CompositeClassLoader` | Classloader composition utility for dynamic code loading |

### Integration Tests (`src/test/java`)

| Package | Test Count | Focus Area |
|---------|------------|------------|
| `dao/rdbms/` | ~55 | DAO operations: CRUD, relations, containment, inheritance, filtering, pagination, ordering, defaults, cardinality, optimistic locking, casting, measures, temporal, sequences, sets, ranges, masks |
| `dao/rdbms/script/` | ~10 | Script evaluation: decimal division, escaped chars, FQ names, statistics, transient features, unset, whitespace handling |
| `dao/rdbms/rdbms/` | 1 | RDBMS resolver |
| `dao/rdbms/custom/` | — | Custom type converters |
| `dispatcher/` | 1 | HTTP request conversion |
| `expression/` | 2 | Expression binding, relation expressions |
| `query/` | 2 | Query factory, recursive composition |

## Technology Stack

### Core Technologies
- **Eclipse EMF/Ecore** — metamodel management for ESM, PSM, ASM, RDBMS models
- **JUDO Tatami** — model transformation framework (ESM→PSM, PSM→ASM, ASM→RDBMS)
- **JUDO Runtime Core** — DAO API, Dispatcher API, Query API
- **Google Guice** — dependency injection in fixture setup
- **Spring JDBC / Spring TX** — database access and transaction management
- **Liquibase** — database schema generation and migration
- **Epsilon Runtime** — model validation

### Database Layer
- **HSQLDB** — in-memory database (default, no Docker needed)
- **PostgreSQL** — containerized via TestContainers
- **YugabyteDB** — distributed PostgreSQL-compatible (containerized)
- **Atomikos** — JTA transaction management

### Testing
- **JUnit Jupiter 5** — test framework with custom extensions
- **Hamcrest** — assertion matchers
- **Mockito** — mocking framework
- **TestContainers** — Docker-based database containers

### Build & Quality
- **Maven 3.9.4+** with Maven Wrapper
- **JaCoCo 0.8.12** — code coverage
- **SonarQube** — static analysis
- **Lombok 1.18.34** — boilerplate reduction

## Build Commands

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

### Maven Profiles

| Profile | Purpose |
|---------|---------|
| `sign-artifacts` | GPG-sign artifacts for release |
| `release-dummy` | Dummy distribution repository for testing |
| `release-judong` | Deploy to JudoNG Nexus repository |
| `release-central` | Deploy to Maven Central (OSSRH) |
| `coverage` | Enable JaCoCo code coverage instrumentation |
| `generate-github-asciidoc-diagrams` | Generate diagram images for documentation |
| `update-source-code-license` | Update license headers in all source files |
| `postgresql-docker-build` | CI-specific PostgreSQL testing with Docker Compose |

## Key Configuration Files

| File | Purpose |
|------|---------|
| `pom.xml` | Maven build config — dependencies, plugins, profiles, version properties |
| `logback-test.xml` | Logging configuration for test execution |
| `src/test/resources/logback.xml` | Test-scoped logback config |
| `.github/workflows/build.yml` | Main CI workflow — build, test, deploy, tag |
| `.github/workflows/release.yml` | Manual release workflow |
| `.github/workflows/merge-pr-tagged.yml` | Auto-merge for release PRs |
| `Dockerfile` | Container image for the project |

## Development Environment

**Required:**
- Java 21 JDK
- Maven 3.9.4+ (or use `./mvnw`)
- Docker (for PostgreSQL/YugabyteDB tests)

**Recommended IDE Settings:**
- Disable Java auto-format (project does not enforce formatter)
- Disable organize imports on save
- Disable auto-build (use Maven explicitly)
- See `.vscode/settings.json` and `.zed/settings.json` for preconfigured settings

## Git Workflow

- **Main Branch:** `develop`
- **Release Branches:** `release/*`
- **Production:** `master`
- **Feature Branches:** `feature/JNG-NNN_summary`
- **Versioning:** `${revision}` property, default `1.0.0-SNAPSHOT`
- **CI Versioning:** `major.minor.qualifier.timestamp_commitId_branchName` on develop
- **Rule:** Every commit must reference a JIRA ticket (`JNG-xxx`)

## Important Notes

1. This is a **test-only project** — the main source (`src/main/java`) contains test infrastructure, not production code
2. The `JudoRuntimeFixture` runs the **full JUDO transformation pipeline** for each test — this is computationally expensive, so tests are slower than typical unit tests
3. HSQLDB tests require no external dependencies; PostgreSQL tests require a running Docker daemon
4. The `@AfterEach` teardown calling `runtimeFixture.dropDatabase()` is essential — omitting it causes test pollution
5. Models are built programmatically using fluent builders from `judo-meta-esm` — there are no `.esm` model files
6. The Surefire plugin is configured with `--add-opens` flags for Java 21 module system compatibility
7. JaCoCo coverage reports aggregate at the `judo-runtime-core-tests-aggregator` level (sibling project)
8. The `postgresql-docker-build` profile is used in CI to run fresh PostgreSQL container tests after the main HSQLDB build

## Related Documentation

- [README.md](README.md) — project overview with architecture diagrams
- [CONTRIBUTING.md](CONTRIBUTING.md) — contribution guide
- [.github/CIFLOW.md](.github/CIFLOW.md) — CI/CD workflow documentation with Mermaid diagrams
- [judo-community CONTRIBUTING](https://github.com/BlackBeltTechnology/judo-community/blob/develop/CONTRIBUTING.adoc) — parent project contribution guide
