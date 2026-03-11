# JUDO Runtime Core :: ESM :: Integration Tests

This project is the comprehensive integration test suite for the JUDO runtime framework's RDBMS data access layer. It validates the complete ESM (Essential Service Model) to RDBMS transformation pipeline — from in-memory model construction through model transformations, schema generation, and finally CRUD operations against real databases.

> **Note:** This is a single-module Maven project (no submodules). All test infrastructure lives in `src/main/java` and all integration tests live in `src/test/java`.

## Architecture Overview

The test suite programmatically builds ESM models using a fluent Java DSL, runs them through the JUDO transformation pipeline (ESM → PSM → ASM → RDBMS → Liquibase), generates a database schema, and then exercises DAO operations against it.

```mermaid
flowchart TD
    subgraph "Test Method"
        A[Build ESM Model<br/>fluent Java DSL] --> B[JudoRuntimeFixture.init]
    end

    subgraph "Transformation Pipeline"
        B --> C[ESM → PSM<br/>Tatami]
        C --> D[PSM → ASM<br/>+ Expression, Measure, Script]
        D --> E[ASM → RDBMS Model]
        E --> F[RDBMS → Liquibase<br/>Schema DDL]
    end

    subgraph "Database"
        F --> G[Execute Liquibase<br/>Create Tables]
        G --> H[DAO Operations<br/>CRUD / Query / Filter]
    end

    H --> I[Assertions<br/>Hamcrest / JUnit]
```

### Test Fixture Architecture

Tests are wired together through JUnit 5 extensions that manage the runtime lifecycle:

```mermaid
classDiagram
    class JudoRuntimeFixture {
        +init(Model, JudoDatasourceFixture)
        +getDAO(entityType) DAO
        +dropDatabase()
        -buildPSM()
        -buildASM()
        -buildRDBMS()
        -executeLiquibase()
    }

    class JudoDatasourceFixture {
        +dialect: String
        +container: String
        +timezone: String
        +dataSource: DataSource
        +transactionManager: PlatformTransactionManager
        +setupDatabase()
        +tearDownDatabase()
    }

    class JudoRuntimeExtension {
        <<JUnit5 ParameterResolver>>
        +resolveParameter() JudoRuntimeFixture
    }

    class JudoDatasourceSingletonExtension {
        <<JUnit5 BeforeAllCallback>>
        +resolveParameter() JudoDatasourceFixture
    }

    class JudoDatasourceByClassExtension {
        <<JUnit5 BeforeAllCallback>>
        +resolveParameter() JudoDatasourceFixture
    }

    JudoRuntimeExtension --> JudoRuntimeFixture : creates/injects
    JudoDatasourceSingletonExtension --> JudoDatasourceFixture : creates/injects
    JudoDatasourceByClassExtension --> JudoDatasourceFixture : creates/injects
    JudoRuntimeFixture --> JudoDatasourceFixture : uses
```

### Test Pattern

Every integration test follows this pattern:

```java
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class SomeTest {

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testSomething(JudoRuntimeFixture runtimeFixture,
                              JudoDatasourceFixture datasourceFixture) {
        // 1. Build ESM model using fluent builders
        StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();
        EntityType entity = newEntityTypeBuilder().withName("MyEntity").withAttributes(...).build();
        Model model = newModelBuilder().withName("M").withElements(...).build();

        // 2. Initialize runtime (runs full transformation pipeline)
        runtimeFixture.init(model, datasourceFixture);

        // 3. Perform DAO operations
        DAO<EClass, Serializable> dao = runtimeFixture.getDAO(transferObject);
        Payload created = dao.create(Payload.map("field", "value"));

        // 4. Assert
        assertThat(created.get("field"), equalTo("value"));
    }
}
```

## Running Tests

### Prerequisites

- **Java 21** JDK
- **Maven 3.9.4+** (or use the included wrapper: `./mvnw`)
- **Docker** (required for PostgreSQL/YugabyteDB tests via TestContainers)

### Commands

```bash
# Build and test with HSQLDB (in-memory, default — no Docker needed)
./mvnw clean install

# Build without running tests
./mvnw clean install -DskipTests

# Run all tests with HSQLDB
./mvnw clean test

# Run all tests with PostgreSQL (requires Docker)
./mvnw clean test -Ddialect=postgresql

# Run with YugabyteDB container
./mvnw clean test -Ddialect=postgresql -Dcontainer=yugabytedb

# Run with timezone alignment (recommended for temporal tests)
./mvnw clean install -Ddialect=postgresql -Dtz=Europe/Budapest -Duser.timezone="Europe/Budapest"

# Run a single test class
./mvnw test -Dtest=FilterTest

# Run a single test method
./mvnw test -Dtest=FilterTest#testMethodName

# Enable jOOQ code generation
./mvnw clean test -DjooqEnabled

# Enable model validation
./mvnw clean test -DvalidateModels=true
```

### Database Support

| Database | Flag | Docker Required | Notes |
|----------|------|-----------------|-------|
| HSQLDB | (default) | No | In-memory, fastest |
| PostgreSQL | `-Ddialect=postgresql` | Yes | TestContainers auto-starts |
| YugabyteDB | `-Ddialect=postgresql -Dcontainer=yugabytedb` | Yes | Distributed PostgreSQL-compatible |

### Debugging Database State

When paused at a breakpoint during PostgreSQL tests, you can inspect the database directly:

```bash
# Get Docker bridge IP
ifconfig docker0 | grep -oP '(?<=inet\s)\d+(\.\d+){3}'

# Get PostgreSQL container port
docker ps | grep "postgres.*->5432" | sed 's/.*:\([0-9]*\)->5432.*/\1/'

# Connect (password: test)
docker run -it --rm postgres psql -h <DOCKER_IP> -p <PORT> -U test test
```

## Test Coverage Areas

The ~75 integration test classes cover the following areas:

```mermaid
graph TD
    subgraph "DAO Tests (dao/rdbms/)"
        CRUD[CRUD Operations<br/>DefaultsTest, StaticDataTest]
        REL[Relations<br/>RelationsTest, ContainmentTest,<br/>TwoWayRelationTest, CardinalityTest]
        QUERY[Querying<br/>FilterTest, PaginationTest,<br/>OrderingTest, AggregatedFilterTest]
        INH[Inheritance<br/>InheritanceTest,<br/>MultipleInheritanceTest]
        EXPR[Expressions<br/>NavigationExpressionTest,<br/>SubTypeExpressionTest]
        LOCK[Concurrency<br/>OptimisticLockTest]
        VALID[Validation<br/>PrimitiveTypeValidationTest,<br/>ConditionallyRequiredTest]
        TEMPORAL[Temporal<br/>TemporalOperationTest]
        MEASURE[Measures<br/>MeasureScriptTest]
    end

    subgraph "Script Tests (dao/rdbms/script/)"
        SCRIPT[Script Evaluation<br/>ScriptTest, SystematicScriptTest,<br/>StatisticalTest, FQNameTest]
    end

    subgraph "Other Tests"
        DISP[Dispatcher<br/>RequestConverterTest]
        EXPRQ[Expression<br/>RelationTest,<br/>BindingsCollectorTest]
        QF[Query Factory<br/>QueryFactoryTest,<br/>RecursiveCompositionTest]
    end
```

## Dependency Graph

```mermaid
graph LR
    subgraph "JUDO Metamodels"
        ESM[judo-meta-esm]
        PSM[judo-meta-psm]
        ASM[judo-meta-asm]
    end

    subgraph "JUDO Runtime"
        RTC[judo-runtime-core<br/>DAO, Dispatcher, Query]
        TATAMI[judo-tatami<br/>Transformations]
        PSMGEN[judo-psm-generator<br/>Code Generation]
    end

    subgraph "External"
        EMF[Eclipse EMF/Ecore]
        GUICE[Google Guice]
        SPRING[Spring JDBC/TX]
        TC[TestContainers]
        EPSILON[Epsilon Runtime]
    end

    ESM --> TATAMI
    TATAMI --> PSM
    TATAMI --> ASM
    ASM --> RTC
    RTC --> SPRING
    ESM --> EMF
    PSM --> EMF
    ASM --> EMF
    RTC --> GUICE
    TATAMI --> EPSILON
    TC -.->|PostgreSQL/YugabyteDB| RTC
```

## Maven Profiles

| Profile | Purpose |
|---------|---------|
| `sign-artifacts` | GPG-sign artifacts for release |
| `release-dummy` | Dummy distribution repository |
| `release-judong` | Deploy to JudoNG Nexus |
| `release-central` | Deploy to Maven Central (OSSRH) |
| `coverage` | Enable JaCoCo code coverage |
| `generate-github-asciidoc-diagrams` | Generate diagram images for GitHub |
| `update-source-code-license` | Update license headers in source files |
| `postgresql-docker-build` | CI-specific PostgreSQL testing with Docker |

## Related Projects

- [judo-community](https://github.com/BlackBeltTechnology/judo-community) — parent project and contribution guide
- [judo-meta-esm](https://github.com/BlackBeltTechnology/judo-meta-esm) — Essential Service Model metamodel
- [judo-runtime-core](https://github.com/BlackBeltTechnology/judo-runtime-core) — core runtime (DAO, Dispatcher, Query)
- [judo-tatami](https://github.com/BlackBeltTechnology/judo-tatami) — model transformation framework
