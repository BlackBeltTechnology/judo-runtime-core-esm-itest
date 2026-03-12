# JSL ↔ ESM Conversion: Practical Notes & Pitfalls

Companion to `jsl-to-esm-mapping.md` and `jsl-vs-jql-expressions.md`. This captures non-obvious patterns, structural differences, and gotchas discovered from reading the actual transformation code and both itest suites.

---

## 1. JSL Has Code Generation; ESM Does Not

**JSL itests** use Maven plugins to generate type-safe DAOs at build time:
```
JSL file → judo-tatami-jsl-workflow-maven-plugin → PSM model
         → judo-psm-generator-maven-plugin → Generated DAO classes
```

Test code uses **typed DAOs** injected by Guice:
```java
@Inject MyEntityWithOptionalFieldsDao dao;
MyEntityWithOptionalFields entity = dao.create(
    MyEntityWithOptionalFieldsForCreate.builder().integerAttr(42).build());
```

**ESM itests** use the **generic DAO API** — no codegen, no typed classes:
```java
EClass eClass = runtimeFixture.getAsmUtils().getClassByFQName("M.MyEntity").orElseThrow();
Payload entity = runtimeFixture.getDao().create(eClass, Payload.map("integerAttr", 42), null);
```

When converting JSL tests to ESM, you lose type-safety. All field names are strings, all values are `Object`. Field name typos become runtime errors, not compile errors.

---

## 2. JSL `field` with Entity Type = Composition

This is the single most common mistake. In JSL, `field` and `relation` keywords change semantics when the type is an entity:

```jsl
// JSL:
entity Parent {
    field Child child;           // COMPOSITION — Parent owns Child, cascade delete
    relation Child otherChild;   // ASSOCIATION — reference only, no cascade
}
```

In ESM, both are `OneWayRelationMember` but with different `RelationKind`:
```java
// Composition
newOneWayRelationMemberBuilder().withRelationKind(RelationKind.COMPOSITION)...
// Association
newOneWayRelationMemberBuilder().withRelationKind(RelationKind.ASSOCIATION)...
```

**Rule:** If the JSL uses `field EntityX`, use `COMPOSITION`. If it uses `relation EntityX`, use `ASSOCIATION`.

---

## 3. JSL `<=>` vs `<=` on Transfers

```jsl
transfer PersonDTO(Person p) {
    field String name <=> p.name;         // read-write binding
    field String fullName <= p.fullName;  // read-only derived
}
```

In ESM:
- `<=>` → `MemberType.MAPPED` + `.withBinding(entityAttribute)`
- `<=` → `MemberType.DERIVED` + `.withGetterExpression("self.fieldName")`

---

## 4. Self-Mapping Is Required in ESM

Every entity used in DAO operations needs a self-mapping:
```java
useEntityType(entity)
    .withMapping(newMappingBuilder().withTarget(entity).build())
    .build();
```

This is implicit in JSL (the JSL→PSM transformation creates it automatically). Forgetting it in ESM causes silent failures or cryptic errors.

---

## 5. Model Elements Must Be Registered

In ESM, every type, entity, and transfer must be added to the model's `elements`:
```java
Model model = newModelBuilder()
    .withName("M")
    .withElements(stringType, integerType, booleanType,
                  myEnum, entity, transfer, actor)
    .build();
```

Forgetting to add an element to the model is a common source of "entity not found" errors.

---

## 6. JSL `opposite-add` vs `opposite`

```jsl
// Two-way association (both sides navigate):
relation Lead[] leads opposite:salesPerson;
relation SalesPerson salesPerson opposite:leads;

// Composition with synthetic back-ref (only parent navigates):
relation EntityF[] items opposite-add:parent;
```

- `opposite:` → ESM `TwoWayRelationMember` with `.withPartner()`
- `opposite-add:` → ESM `OneWayRelationMember` with `COMPOSITION` (the back-reference is synthetic and not directly modeled in ESM)

---

## 7. JSL `eager:true` Has No Direct ESM Equivalent

```jsl
relation B b eager:true;
relation C[] cs eager:true;
```

Eager loading is a JSL-level hint that affects query behavior. In ESM tests, eager loading is controlled at the DAO query level, not in the model. When converting, you just model the relation normally and handle eager fetching in test assertions via query customizers.

---

## 8. JSL `event` and `action` → ESM Operations

```jsl
transfer TransferProduct (Product mapped) {
    event create onCreate;
    event update onUpdate;
    event delete onDelete;
    action void doSomething();
    action void staticAction() static;
}
```

In ESM:
- `event create` → `OperationType.INITIALIZER`
- `action` (bound) → `OperationType.INSTANCE`
- `action ... static` → `OperationType.STATIC`
- `action ... throws Fault1, Fault2` → add fault transfer objects to operation

---

## 9. JSL `choices:` → ESM `withRangeType()`

```jsl
relation TransferCity city <= mapped.city choices:City.all();
```

The `choices:` clause defines the range of selectable values. In ESM, this maps to `RangeType.ANY` or `RangeType.DERIVED` on the relation.

---

## 10. JSL `maps` vs `(Entity entity)` Syntax

Two equivalent syntaxes for mapped transfers:
```jsl
transfer PersonDTO maps Person as p { ... }
transfer PersonDTO(Person p) { ... }
```

Both produce the same ESM: `newTransferObjectTypeBuilder().withMapping(newMappingBuilder().withTarget(person).build())`

---

## 11. Namespace Differences

| Aspect | JSL | ESM |
|--------|-----|-----|
| Model name | Any name | Always `"M"` by convention |
| Cross-model | `import X as Y; Y::Entity` | Not supported — flat model |
| Package prefix in expr | `ModelName::Entity` | `M::Entity` |
| Enum literal | `MyEnum#LITERAL` | `M::MyEnum#LITERAL` |
| `.all()` syntax | `Entity.all()` | Just `M::Entity` |

---

## 12. ESM `useEntityType()` vs `newEntityTypeBuilder()`

- `newEntityTypeBuilder()` — creates a new entity
- `useEntityType(existing)` — modifies an existing entity (adds relations, generalizations, etc.)

This two-phase pattern is required when entities reference each other (circular dependencies):
```java
EntityType a = newEntityTypeBuilder().withName("A").build();
EntityType b = newEntityTypeBuilder().withName("B").build();

// Now wire them together
useEntityType(a).withRelations(
    newOneWayRelationMemberBuilder().withTarget(b)...build()
).build();
useEntityType(b).withRelations(
    newOneWayRelationMemberBuilder().withTarget(a)...build()
).build();
```

JSL handles this automatically since the model is parsed as a whole.

---

## 13. JSL String Regex — No ESM Equivalent in Most Tests

```jsl
type string PhoneNumber min-size:0 max-size:32
    regex:"^(\\+\\d{1,2}\\s)?\\(?\\d{2,3}\\)?[\\s.-]\\d{3}[\\s.-]\\d{4}$";
```

Most ESM tests don't replicate regex validation on string types. The ESM metamodel supports `.withRegExp()` on `DataMember`, but it's rarely used in the itest codebase. If you need to convert a regex-validated type, add it as a constraint or use `withRegExp()`.

---

## 14. JSL `constraint` → ESM `InvariantConstraint`

```jsl
constraint ValueMoreThan10 self.value > 10
    onerror MyError(code = 10, msg = "Error message");
```

ESM:
```java
InvariantConstraint c = newInvariantConstraintBuilder()
    .withName("ValueMoreThan10")
    .withExpression("self.value > 10")
    .build();
useEntityType(entity).withInvariantConstraints(c).build();
```

The `onerror` clause with custom error type doesn't have a direct ESM equivalent — the error message can be set on the constraint, but custom error types (with fields like `code`, `msg`) are a JSL→PSM feature.

---

## 15. ESM Tests That Use PSM Builders Directly

Some ESM tests (like `TemporalOperationTest`) use PSM-level builders directly instead of ESM builders:
```java
.withGetterExpression(newDataExpressionTypeBuilder()
    .withDialect(ExpressionDialect.JQL)
    .withExpression("self.date!elapsedTimeFrom(self.baseDate)")
    .build())
```

vs the simpler ESM-only pattern:
```java
.withGetterExpression("self.date!elapsedTimeFrom(self.baseDate)")
```

Both work — the string version is syntactic sugar for the explicit `DataExpressionType` builder.

---

## 16. Test Infrastructure Differences

| Aspect | JSL itests | ESM itests |
|--------|-----------|-----------|
| Extension | `@RegisterExtension static JudoRuntimeExtension` | `@ExtendWith(JudoRuntimeExtension.class)` + `@ExtendWith(JudoDatasourceSingletonExtension.class)` |
| Model init | Extension loads from `target/generated-test-sources/model/{Name}` | `runtimeFixture.init(model, datasourceFixture)` inline |
| DAO access | `@Inject TypedDao dao` | `runtimeFixture.getDao()` generic |
| Teardown | Extension truncates tables between tests | `runtimeFixture.dropDatabase()` in `@AfterEach` |
| DB lifecycle | Per-class or singleton datasource | Singleton datasource |
| Module structure | One Maven module per JSL model | Single module for all tests |

---

## 17. ESM DAO Operations vs JSL Typed DAOs

The biggest difference when converting test logic is the DAO API. JSL uses generated typed DAOs; ESM uses the generic `DAO` interface.

### Create
```java
// JSL:
MyEntity entity = dao.create(MyEntityForCreate.builder().integerAttr(42).build());

// ESM:
Payload entity = runtimeFixture.getDao().create(eClass, Payload.map("integerAttr", 42), null);
```

### Search with Ordering & Pagination
```java
// JSL (typed):
List<MyEntity> all = dao.query().orderBy(MyEntity_.name.asc()).execute();

// ESM (generic):
List<Payload> all = runtimeFixture.getDao().search(eClass,
    DAO.QueryCustomizer.builder()
        .orderBy(DAO.OrderBy.builder().attribute(nameAttr).descending(false).build())
        .seek(DAO.Seek.builder().limit(10).offset(0).build())
        .build());
```

### Get by Identifier
```java
// JSL:
MyEntity found = dao.getById(id).orElseThrow();

// ESM:
Payload found = runtimeFixture.getDao().getByIdentifier(eClass,
    payload.getAs(runtimeFixture.getIdProvider().getType(),
        runtimeFixture.getIdProvider().getName()))
    .orElseThrow();
```

### Masks (Attribute Selection)
```java
// ESM only — select which attributes to load:
runtimeFixture.getDao().search(eClass,
    DAO.QueryCustomizer.builder()
        .mask(Collections.emptyMap())  // load no attributes (ID only)
        .build());
```

### Static Data
```java
// ESM only — access derived/static data without entity instance:
Payload value = runtimeFixture.getDao().getStaticData(attribute);
```

### Payload Access Patterns
```java
// Typed access (replace generated getters):
String name = payload.getAs(String.class, "name");
Integer count = payload.getAs(Integer.class, "count");
UUID id = payload.getAs(UUID.class, "id");

// Nested collections:
Collection<Payload> items = payload.getAsCollectionPayload("items");
```

---

## 18. Range Types & `__selected` Marker

When JSL uses `choices:Entity.all()` on a transfer relation, the ESM runtime tracks selection with a `__selected` boolean field:

```java
public static final String SELECTED = "__selected";

// When querying range candidates, each candidate Payload has:
// __selected = true   → currently selected value
// __selected = false  → available but not selected
```

This is an ESM runtime concept with no JSL-side equivalent — JSL handles it transparently.

---

## 19. TRANSIENT Members in ESM

`MemberType.TRANSIENT` marks attributes that exist only in memory, never persisted:

```java
newDataMemberBuilder()
    .withName("tempNote").withDataType(stringType)
    .withRequired(false)
    .withMemberType(MemberType.TRANSIENT)
    .build();
```

Use cases: temporary input parameters on operations, UI-only computed fields, request converter payloads. JSL has no equivalent keyword — transient fields are an ESM-only concept.

---

## 20. Common Conversion Workflow

When converting a JSL test to ESM:

1. **Read the `.jsl` file** — understand all types, entities, relations, derived expressions
2. **Create primitive types** — `StringType`, `NumericType`, `BooleanType`, etc.
3. **Create enum types** if any
4. **Create entity attributes** as `DataMember` objects
5. **Create entities** — defer relation wiring to avoid circular deps
6. **Wire relations** using `useEntityType()` — match `field`→`COMPOSITION`, `relation`→`ASSOCIATION`
7. **Add self-mappings** to all entities: `useEntityType(e).withMapping(...).build()`
8. **Create transfers** if the test uses them
9. **Convert expressions** — apply the JSL→JQL rules (dot→bang, renames, namespace prefix)
10. **Build model** — add ALL elements to `newModelBuilder().withElements(...)`
11. **Convert test logic** — replace typed DAO calls with generic `Payload` operations
12. **Convert assertions** — replace typed getters with `payload.getAs(Type.class, "fieldName")`

---

## 21. Files to Reference

| What | Path |
|------|------|
| JSL→JQL expression transformer | `judo-tatami-jsl/judo-tatami-jsl-jsl2psm/.../JslExpressionToJqlExpression.java` |
| Function name mapping | `judo-tatami-jsl/judo-tatami-jsl-jsl2psm/.../Jsl2JqlFunction.java` |
| JQL grammar (Xtext) | `judo-meta-jql/model/src/main/java/.../JqlDsl.xtext` |
| JSL grammar (Xtext) | `judo-meta-jsl/model/src/main/java/.../JslDsl.xtext` |
| ESM metamodel (Ecore) | `judo-meta-esm/model/model/esm.ecore` |
| PSM metamodel (Ecore) | `judo-meta-psm/model/model/psm.ecore` |
| ESM test fixture | `judo-runtime-core-esm-itest/src/main/java/.../JudoRuntimeFixture.java` |
| JSL test fixture | `judo-runtime-core-jsl-itest/common/src/main/java/.../JudoRuntimeFixture.java` |
| JSL itest models | `judo-runtime-core-jsl-itest/models/*/src/test/resources/*.jsl` |
| ESM itest classes | `judo-runtime-core-esm-itest/src/test/java/.../dao/rdbms/` |
