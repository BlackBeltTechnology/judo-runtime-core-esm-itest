# Contributing to JUDO Runtime Core ESM ITest

## Development Environment

Before contributing, make sure your development environment meets these requirements:

- **Java 21** JDK
- **Maven 3.9.4+** (or use the included `./mvnw` wrapper)
- **Docker** (for PostgreSQL integration tests)

For full environment setup details, see the parent project's [CONTRIBUTING guide](https://github.com/BlackBeltTechnology/judo-community/blob/develop/CONTRIBUTING.adoc).

## Code Structure

This project follows a standard Maven layout with no submodules:

| Directory | Contents |
|-----------|----------|
| `src/main/java` | Test infrastructure — JUnit 5 extensions and fixture classes that set up the JUDO runtime |
| `src/test/java` | Integration test classes (~75 tests organized by feature area) |
| `src/test/resources` | Logback configuration and test model files |

## Submitting an Issue

Before filing a new issue, search the [issue tracker](https://github.com/BlackBeltTechnology/judo-runtime-core-esm-itest/issues) — your problem may already be reported or resolved.

To help us reproduce and fix bugs quickly, include:

- Output of `java -version` and `mvn -version`
- The `pom.xml` or `.flattened-pom.xml` (when applicable)
- A minimal failing test case or use-case description

File new issues via the [issue form](https://github.com/BlackBeltTechnology/judo-runtime-core-esm-itest/issues/new/choose).

## Submitting a Pull Request

This project uses [GitHub's standard forking model](https://guides.github.com/activities/forking/). Fork the repository and submit pull requests from your fork.

## Common Commands

```bash
# Run all tests (HSQLDB, in-memory)
./mvnw clean test

# Run all tests with PostgreSQL (requires Docker)
./mvnw clean test -Ddialect=postgresql

# Full build
./mvnw clean install

# Run a single test class
./mvnw test -Dtest=FilterTest
```
