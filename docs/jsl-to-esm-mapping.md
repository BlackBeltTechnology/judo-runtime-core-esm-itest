# JSL to ESM Mapping Reference

A side-by-side reference for translating JUDO Specification Language (JSL) constructs into the programmatic ESM Java builder API. All examples are verified against real JSL model files from `judo-runtime-core-jsl-itest` and real ESM builder code from `judo-runtime-core-esm-itest`.

**Sources:**
- JSL: 39 `.jsl` files in `judo-runtime-core-jsl/judo-runtime-core-jsl-itest/models/`
- ESM: test classes in `judo-runtime-core-esm-itest/src/test/java/`
- ESM metamodel: `judo-meta-esm/model/model/esm.ecore` (9 packages, auto-generated builders)

---

## 1. Model Declaration

**JSL** (from `SalesModel.jsl`):
```jsl
model SalesModel;
```

**ESM:**
```java
Model model = newModelBuilder()
    .withName("M")
    .withElements(/* all types, entities, transfers, actors */)
    .build();
```

> Convention: ESM tests always use `"M"` as the model name. JSL model names are arbitrary.

---

## 2. Imports

**JSL** (from `SalesModel.jsl`):
```jsl
import judo::types;
import SalesModelContract as SC;
```

**ESM:** No import concept — all types and entities are defined in a single flat `Model`. Cross-package references use the `M::` prefix in expressions.

---

## 3. Primitive Types

**JSL** (from `Primitives.jsl`):
```jsl
type numeric Scaled precision:9 scale:2;
type string PhoneNumber min-size:0 max-size:32 regex:"^(\\+\\d{1,2}\\s)?...";
type binary Binary mime-type:["text/plain"] max-file-size:1 GB;
type string SmallString min-size:0 max-size:128;
```

**JSL** (from `judo::types` — implicitly available):
```jsl
// Built-in: String, Integer, Boolean, Date, Timestamp, Time
```

**ESM:**
```java
StringType stringType = newStringTypeBuilder()
    .withName("String").withMaxLength(255).build();

NumericType integerType = newNumericTypeBuilder()
    .withName("Integer").withPrecision(9).withScale(0).build();

NumericType scaledType = newNumericTypeBuilder()
    .withName("Scaled").withPrecision(9).withScale(2).build();

BooleanType booleanType = newBooleanTypeBuilder()
    .withName("Boolean").build();

DateType dateType = newDateTypeBuilder()
    .withName("Date").build();

TimestampType timestampType = newTimestampTypeBuilder()
    .withName("Timestamp").build();

TimeType timeType = newTimeTypeBuilder()
    .withName("Time").build();
```

| JSL | ESM Builder | Key Properties |
|-----|------------|----------------|
| `type string X max-size:N` | `newStringTypeBuilder()` | `.withMaxLength(N)` |
| `type numeric X precision:P scale:S` | `newNumericTypeBuilder()` | `.withPrecision(P).withScale(S)` |
| `type boolean X` | `newBooleanTypeBuilder()` | — |
| `type date X` | `newDateTypeBuilder()` | — |
| `type timestamp X` | `newTimestampTypeBuilder()` | — |
| `type binary X mime-type:[...] max-file-size:N` | `newBinaryTypeBuilder()` | `.withMaxFileSize(N)` |

> **Note:** JSL `min-size` and `regex` constraints don't have direct ESM builder equivalents in the itest code. The ESM metamodel supports `withMinLength()` and `withRegExp()` on DataMember.

---

## 4. Enumerations

**JSL** (from `Primitives.jsl`):
```jsl
enum MyEnum {
    Atomic = 0;
    Bombastic = 1;
    Crazy = 2;
}
```

**ESM:**
```java
EnumerationType myEnum = newEnumerationTypeBuilder()
    .withName("MyEnum")
    .withMembers(
        newEnumerationMemberBuilder().withName("Atomic").withOrdinal(0).build(),
        newEnumerationMemberBuilder().withName("Bombastic").withOrdinal(1).build(),
        newEnumerationMemberBuilder().withName("Crazy").withOrdinal(2).build()
    )
    .build();
```

**Referencing enum literals in expressions:**
| JSL | ESM expression string |
|-----|----------------------|
| `MyEnum#Bombastic` | `"M::MyEnum#Bombastic"` |

---

## 5. Entity Types

### Basic Entity

**JSL** (from `Primitives.jsl`):
```jsl
entity Item {
    field Integer number;
}
```

**ESM:**
```java
DataMember numberAttr = newDataMemberBuilder()
    .withName("number").withDataType(integerType)
    .withMemberType(STORED).build();

EntityType item = newEntityTypeBuilder()
    .withName("Item").withAttributes(numberAttr).build();

// Self-mapping — required for every entity used in DAO operations
useEntityType(item)
    .withMapping(newMappingBuilder().withTarget(item).build())
    .build();
```

### Abstract Entity

**JSL** (from `SalesModel.jsl`):
```jsl
entity Person abstract {
    field String firstName;
    field String lastName;
    field String fullName <= self.firstName + " " + self.lastName;
}
```

**ESM:**
```java
EntityType person = newEntityTypeBuilder()
    .withName("Person")
    .withAbstract_(true)
    .withAttributes(firstNameAttr, lastNameAttr, fullNameDerived)
    .build();
```

### Required Field

**JSL** (from `Primitives.jsl`):
```jsl
entity EntityRequiredFields {
    field Integer integerAttr required;
    field String stringAttr required;
}
```

**ESM:**
```java
newDataMemberBuilder()
    .withName("integerAttr").withDataType(integerType)
    .withRequired(true).withMemberType(STORED).build();
```

### Identifier Field

**JSL** (from `SalesModel.jsl`):
```jsl
entity Customer {
    identifier String name required;
}
```

**ESM:**
```java
newDataMemberBuilder()
    .withName("name").withDataType(stringType)
    .withRequired(true).withIdentifier(true)
    .withMemberType(STORED).build();
```

---

## 6. Default Values

**JSL** (from `Primitives.jsl`):
```jsl
entity EntityWithPrimitiveDefaults {
    field Integer integerAttr default:1;
    field Scaled scaledAttr default:2.34;
    field String stringAttr default:"test";
    field Boolean boolAttr default:true;
    field Date dateAttr default:`2022-07-11`;
    field Timestamp timestampAttr default:`2022-07-11T19:09:33Z`;
    field Time timeAttr default:`23:59:59`;
    field MyEnum enumAttr default:MyEnum#Bombastic;
}
```

**ESM:**
```java
newDataMemberBuilder().withName("integerAttr").withDataType(integerType)
    .withMemberType(STORED).withDefaultExpression("1").build();

newDataMemberBuilder().withName("scaledAttr").withDataType(scaledType)
    .withMemberType(STORED).withDefaultExpression("2.34").build();

newDataMemberBuilder().withName("stringAttr").withDataType(stringType)
    .withMemberType(STORED).withDefaultExpression("'test'").build();

newDataMemberBuilder().withName("boolAttr").withDataType(booleanType)
    .withMemberType(STORED).withDefaultExpression("true").build();

newDataMemberBuilder().withName("dateAttr").withDataType(dateType)
    .withMemberType(STORED).withDefaultExpression("`2022-07-11`").build();

newDataMemberBuilder().withName("timestampAttr").withDataType(timestampType)
    .withMemberType(STORED).withDefaultExpression("`2022-07-11T19:09:33Z`").build();

newDataMemberBuilder().withName("timeAttr").withDataType(timeType)
    .withMemberType(STORED).withDefaultExpression("`23:59:59`").build();

newDataMemberBuilder().withName("enumAttr").withDataType(myEnum)
    .withMemberType(STORED).withDefaultExpression("M::MyEnum#Bombastic").build();
```

### Expression-Based Defaults

**JSL** (from `Primitives.jsl`):
```jsl
field Integer integerAttr default:1.23.round();
field Boolean boolAttr default:2 > -1;
field Date dateAttr default:Date.now();
field Timestamp timestampAttr default:Timestamp.now();
field Time timeAttr default:Time.of(hour = 23, minute = 59, second = 59);
```

**ESM:**
```java
.withDefaultExpression("1.23!round()")
.withDefaultExpression("2 > -1")
.withDefaultExpression("Date!now()")
.withDefaultExpression("Timestamp!now()")
.withDefaultExpression("Time!of(hour = 23, minute = 59, second = 59)")
```

### Global Collection Defaults

**JSL** (from `Primitives.jsl`):
```jsl
field Integer sumEntitiesIntegerValue default:ReferenceEntity.all().sum(e | e.intAtt) required;
```

**ESM:**
```java
.withDefaultExpression("M::ReferenceEntity!sum(e | e.intAtt)")
```

---

## 7. Derived Fields (Computed Attributes)

**JSL** (from `Primitives.jsl`, `SalesModel.jsl`):
```jsl
// String concatenation
field String fullName <= self.firstName + " " + self.lastName;

// Aggregations
field Integer sumOfItemsNumber <= self.items.sum(i | i.number);
field Scaled avgOfItemsNumber <= self.items.avg(i | i.number);
field Integer minOfItemsNumber <= self.items.min(i | i.number);
field Integer maxOfItemsNumber <= self.items.max(i | i.number);
field Integer sizeOfItems <= self.items.size();

// Simple navigation
field Boolean derivedBoolAttr <= self.boolAttr;
field Integer derivedIntegerAttr <= self.integerAttr;

// Relation count
field Integer numberOfLeads <= self.leads.size();
```

**ESM:**
```java
// String concatenation
.withMemberType(DERIVED)
.withGetterExpression("self.firstName + ' ' + self.lastName")

// Aggregations
.withGetterExpression("self.items!sum(i | i.number)")
.withGetterExpression("self.items!avg(i | i.number)")
.withGetterExpression("self.items!min(i | i.number)")
.withGetterExpression("self.items!max(i | i.number)")
.withGetterExpression("self.items!count()")

// Simple navigation
.withGetterExpression("self.boolAttr")
.withGetterExpression("self.integerAttr")

// Relation count
.withGetterExpression("self.leads!count()")
```

---

## 8. Relations

### One-to-One Association (Stored)

**JSL** (from `AssociationRelationships.jsl`):
```jsl
relation EntityC singleConA;
```

**ESM:**
```java
newOneWayRelationMemberBuilder()
    .withName("singleConA").withTarget(entityC)
    .withLower(0).withUpper(1)
    .withRelationKind(RelationKind.ASSOCIATION)
    .withMemberType(STORED).build();
```

### Required One-to-One

**JSL** (from `AssociationRelationships.jsl`):
```jsl
relation EntityC singleRequiredConA opposite:twoWayMultipleAonC required;
```

**ESM:**
```java
newOneWayRelationMemberBuilder()    // or TwoWayRelationMember if bidirectional
    .withName("singleRequiredConA").withTarget(entityC)
    .withLower(1).withUpper(1)      // lower=1 → required
    .withRelationKind(RelationKind.ASSOCIATION)
    .withMemberType(STORED).build();
```

### One-to-Many Association

**JSL** (from `AssociationRelationships.jsl`):
```jsl
relation EntityD[] multipleDonA opposite:multipleAonD;
```

**ESM:**
```java
newOneWayRelationMemberBuilder()
    .withName("multipleDonA").withTarget(entityD)
    .withLower(0).withUpper(-1)     // -1 = unbounded
    .withRelationKind(RelationKind.ASSOCIATION)
    .withMemberType(STORED).build();
```

### Composition (field = owned containment)

**JSL** (from `CompositionRelationships.jsl`):
```jsl
entity Composition {
    field EntityA entityA;         // single composition
    field EntityA[] entityAs;      // collection composition
}
```

**ESM:**
```java
// Single composition
newOneWayRelationMemberBuilder()
    .withName("entityA").withTarget(entityA)
    .withLower(0).withUpper(1)
    .withRelationKind(RelationKind.COMPOSITION)
    .withMemberType(STORED).build();

// Collection composition
newOneWayRelationMemberBuilder()
    .withName("entityAs").withTarget(entityA)
    .withLower(0).withUpper(-1)
    .withRelationKind(RelationKind.COMPOSITION)
    .withMemberType(STORED).build();
```

> **Critical distinction in JSL:**
> - `field EntityX ref;` → **composition** (containment, cascade delete)
> - `relation EntityX ref;` → **association** (reference only)

### Composition with opposite-add

**JSL** (from `AssociationRelationships.jsl`):
```jsl
entity EntityE {
    relation EntityF[] multipleFOnE opposite-add:singleEAdded;
}
```

**ESM:** `opposite-add` creates a synthetic back-reference. In ESM, model it as a one-way composition:
```java
newOneWayRelationMemberBuilder()
    .withName("multipleFOnE").withTarget(entityF)
    .withLower(0).withUpper(-1)
    .withRelationKind(RelationKind.COMPOSITION)
    .withMemberType(STORED).build();
```

### Bidirectional (Two-Way) Relation

**JSL** (from `SalesModel.jsl`):
```jsl
entity SalesPerson extends Person {
    relation Lead[] leads opposite:salesPerson;
}

entity Lead {
    relation SalesPerson salesPerson opposite:leads required;
}
```

**ESM:**
```java
TwoWayRelationMember leads = newTwoWayRelationMemberBuilder()
    .withName("leads").withTarget(lead)
    .withLower(0).withUpper(-1)
    .withRelationKind(RelationKind.ASSOCIATION)
    .withMemberType(STORED).build();

TwoWayRelationMember salesPerson = newTwoWayRelationMemberBuilder()
    .withName("salesPerson").withTarget(salesPersonEntity)
    .withLower(1).withUpper(1)
    .withRelationKind(RelationKind.ASSOCIATION)
    .withMemberType(STORED)
    .withPartner(leads).build();

useTwoWayRelationMember(leads).withPartner(salesPerson).build();
```

### Derived Relation

**JSL** (from `SalesModel.jsl`):
```jsl
relation Lead[] leadsOver10 <= self.leadsOver(limit = 10);
```

**JSL** (from `Filter.jsl`):
```jsl
relation MyEntityWithOptionalFields[] haveTOnTheStringAttr <=
    MyEntityWithOptionalFields.all().filter(e | e.stringAttr.matches(pattern = ".*t.*"));
```

**ESM:**
```java
newOneWayRelationMemberBuilder()
    .withName("leadsOver10").withTarget(lead)
    .withLower(0).withUpper(-1)
    .withRelationKind(RelationKind.ASSOCIATION)
    .withMemberType(DERIVED)
    .withGetterExpression("self.leads!filter(lead | lead.value > 10)")
    .build();

newOneWayRelationMemberBuilder()
    .withName("haveTOnTheStringAttr").withTarget(myEntity)
    .withLower(0).withUpper(-1)
    .withRelationKind(RelationKind.ASSOCIATION)
    .withMemberType(DERIVED)
    .withGetterExpression("M::MyEntity!filter(e | e.stringAttr!matches(pattern = '.*t.*'))")
    .build();
```

### Eager Relations

**JSL** (from `AssociationRelationships.jsl`):
```jsl
entity A {
    field String name;
    relation B b eager:true;
    relation C[] cs eager:true;
}
```

**ESM:** Eager loading is a transfer/query-level concern in ESM, not modeled at the entity builder level. It's handled by the DAO query customizer at runtime.

### Relation with CRUD Flags

**JSL** (from `Inheritance.jsl` — on transfer relations):
```jsl
relation RelationTransfer[] relationTransfers <= parenta.relationEntities eager:true create:true;
```

**ESM:**
```java
newOneWayRelationMemberBuilder()
    .withName("relationTransfers").withTarget(relTransfer)
    .withLower(0).withUpper(-1)
    .withRelationKind(RelationKind.AGGREGATION)
    .withMemberType(STORED)
    .withCreateable(true).withUpdateable(true).withDeleteable(true)
    .build();
```

---

## 9. Inheritance

### Single Inheritance

**JSL** (from `Inheritance.jsl`):
```jsl
entity E extends ParentA {
    field String nameE;
}
```

**ESM:**
```java
EntityType e = newEntityTypeBuilder()
    .withName("E").withAttributes(nameEAttr).build();

useEntityType(e)
    .withGeneralizations(newGeneralizationBuilder().withTarget(parentA).build())
    .build();
```

### Multiple Inheritance

**JSL** (from `Inheritance.jsl`):
```jsl
entity F extends ParentA, ParentB, ParentAbstract {
}
```

**ESM:**
```java
useEntityType(f)
    .withGeneralizations(
        newGeneralizationBuilder().withTarget(parentA).build(),
        newGeneralizationBuilder().withTarget(parentB).build(),
        newGeneralizationBuilder().withTarget(parentAbstract).build()
    )
    .build();
```

---

## 10. Transfer Objects

### Mapped Transfer with Bound Fields (`<=>`)

**JSL** (from `MappedTransferPrimitives.jsl`):
```jsl
transfer TransferOptionalPrimitives (EntityForMapping mappedEntity) {
    field Integer integerAttr <=> mappedEntity.integerAttr;
    field Scaled scaledAttr <=> mappedEntity.scaledAttr;

    field Boolean derivedBoolAttr <= mappedEntity.derivedBoolAttr;
    field Integer derivedIntegerAttr <= mappedEntity.derivedIntegerAttr;
}
```

**ESM:**
```java
TransferObjectType transfer = newTransferObjectTypeBuilder()
    .withName("TransferOptionalPrimitives")
    .withMapping(newMappingBuilder().withTarget(entityForMapping).build())
    .withAttributes(
        // <=> (read-write bind) → MAPPED + withBinding
        newDataMemberBuilder()
            .withName("integerAttr").withDataType(integerType)
            .withMemberType(MAPPED)
            .withBinding(integerAttrOnEntity)
            .build(),

        // <= (read-only) → DERIVED + withGetterExpression
        newDataMemberBuilder()
            .withName("derivedBoolAttr").withDataType(booleanType)
            .withMemberType(DERIVED)
            .withGetterExpression("self.boolAttr")
            .build()
    )
    .build();
```

| JSL Transfer Syntax | ESM MemberType | ESM Binding |
|---------------------|---------------|-------------|
| `field X <=> mapped.attr;` | `MAPPED` | `.withBinding(entityAttr)` |
| `field X <= mapped.attr;` | `DERIVED` | `.withGetterExpression("self.attr")` |

### Transfer with Relations

**JSL** (from `CompositionRelationships.jsl`):
```jsl
transfer TransferA(EntityA entitya) {
    field String stringA <=> entitya.stringA;
    relation TransferC singleConA <= entitya.singleConA eager:true;
    relation TransferC[] collectionConA <= entitya.collectionConA eager:true;
    relation TransferC singleRequiredConA <= entitya.singleRequiredConA eager:true required;
}
```

**ESM:**
```java
newTransferObjectTypeBuilder()
    .withName("TransferA")
    .withMapping(newMappingBuilder().withTarget(entityA).build())
    .withAttributes(
        newDataMemberBuilder().withName("stringA").withDataType(stringType)
            .withMemberType(MAPPED).withBinding(stringAAttr).build()
    )
    .withRelations(
        newOneWayRelationMemberBuilder()
            .withName("singleConA").withTarget(transferC)
            .withLower(0).withUpper(1)
            .withMemberType(MAPPED).withBinding(singleConARelation)
            .withRelationKind(RelationKind.AGGREGATION).build(),
        newOneWayRelationMemberBuilder()
            .withName("collectionConA").withTarget(transferC)
            .withLower(0).withUpper(-1)
            .withMemberType(MAPPED).withBinding(collectionConARelation)
            .withRelationKind(RelationKind.AGGREGATION).build()
    )
    .build();
```

### Unmapped Transfer

**JSL** (from `OperationModel.jsl`):
```jsl
transfer UnmappedTransfer {
    action void staticVoidAction() static;
}

transfer UnmappedOutputParameter {
}
```

**ESM:**
```java
TransferObjectType unmapped = newTransferObjectTypeBuilder()
    .withName("UnmappedTransfer")
    // No .withMapping() — this is an unmapped transfer
    .build();
```

---

## 11. Operations & Actions

### Transfer Actions (Bound / Unbound)

**JSL** (from `OperationModel.jsl`):
```jsl
transfer MappedTransfer maps Entity as e {
    action void voidAction();                                               // bound instance action
    action void staticVoidAction() static;                                  // static (unbound) action
    action UnmappedOutputParameter unmappedOutputAction();                   // with return type
    action void voidActionWithUnmappedInput(UnmappedInputParameter param);  // with parameter
    action MappedOutputParameter mappedOutputAction() update:true delete:true; // with CRUD flags
    action void faults() throws Fault1, Fault2;                             // with fault types
}
```

**ESM:**
```java
// Bound instance operation
Operation voidAction = newOperationBuilder()
    .withName("voidAction")
    .withOperationType(OperationType.INSTANCE)
    .build();

// Static (unbound) operation
Operation staticAction = newOperationBuilder()
    .withName("staticVoidAction")
    .withOperationType(OperationType.STATIC)
    .build();

// With parameter
Operation withParam = newOperationBuilder()
    .withName("voidActionWithInput")
    .withOperationType(OperationType.INSTANCE)
    .withParameters(newParameterBuilder()
        .withName("param").withTarget(inputTransfer)
        .build())
    .build();
```

### Queries (JSL-specific construct)

**JSL** (from `QueryModel.jsl`):
```jsl
// Root-level (global) queries
query Lead[] rootAllLeads() <= Lead.all();
query Lead rootOneLead() <= Lead.any();
query Integer totalNumberOfLeads() <= Lead.all().size();
query Lead[] rootAllLeadsBetween(Integer min = 0, Integer max = 100) <=
    Lead.all().filter(l | l.value > min and l.value < max);

// Scoped queries (on entity)
query Lead[] leadsOver(Integer limit = 100) on SalesPerson <=
    self.leads.filter(lead | lead.value > limit);
```

**ESM:** JSL queries translate to derived relations or operations depending on context:
```java
// Global query → static operation or static navigation
StaticNavigation allLeads = newStaticNavigationBuilder()
    .withName("rootAllLeads").withTarget(lead)
    .withGetterExpression("M::Lead").build();

// Scoped query → derived relation on entity
newOneWayRelationMemberBuilder()
    .withName("leadsOver10").withTarget(lead)
    .withLower(0).withUpper(-1)
    .withMemberType(DERIVED)
    .withGetterExpression("self.leads!filter(lead | lead.value > 10)")
    .build();
```

---

## 12. Error / Fault Types

**JSL** (from `SalesModel.jsl`):
```jsl
error MyError {
    field Integer code;
    field String msg default:"Internal Server Error";
}

error MyExtendedError {
    field Integer code default:0;
    field String msg default:"Internal Server Error";
    field Integer extra;
}
```

**ESM:** Error types are not modeled as separate ESM constructs. They map to unmapped transfer objects that serve as fault payloads. Validation errors are thrown by the runtime based on constraints.

---

## 13. Events (Transfer Lifecycle)

**JSL** (from `Filter.jsl`):
```jsl
transfer TransferProduct (Product mapped) {
    field String name <=> mapped.name;
    event create onCreate;
}

transfer MappedOutputParameter maps OutputParameterEntity as o {
    event update updateMappedOutputParameter;
    event delete deleteMappedOutputParameter;
}
```

**ESM:** Events are modeled through operation references on the transfer object:
```java
// Create event → initializer operation
newOperationBuilder()
    .withName("onCreate")
    .withOperationType(OperationType.INITIALIZER)
    .build();
```

---

## 14. Actor Types & Access Control

**JSL** (from actual test files — actor syntax):
```jsl
actor CustomerActor human identity:UserTransfer::email {
    link ProductListView products label:"Products";
}
```

**ESM:**
```java
ActorType actor = newActorTypeBuilder()
    .withName("CustomerActor")
    .withAnonymous(false)
    .withKind(ActorKind.HUMAN)
    .withPrincipal(userDTO)
    .withClaims(newClaimBuilder()
        .withClaimType(ClaimType.EMAIL)
        .withAttribute(emailOfUserDTO)
        .build())
    .withAccesses(newAccessBuilder()
        .withName("products")
        .withLower(0).withUpper(-1)
        .withTarget(productTO)
        .withAccessType(AccessType.ALL)
        .build())
    .build();
```

| ESM AccessType | Meaning |
|---------------|---------|
| `ALL` | Full CRUD access to all instances |
| `DERIVED` | Filtered access via expression |

| ESM ClaimType | JSL identity clause |
|--------------|---------------------|
| `EMAIL` | `identity:Transfer::email` |
| `USERNAME` | `identity:Transfer::username` |

---

## 15. Constraints

**JSL** (from `SalesModel.jsl` — commented out but syntax shown):
```jsl
constraint ValueMoreThan10 self.value > 10
    onerror MyError(code = 10, msg = "Error message");
```

**ESM:**
```java
InvariantConstraint constraint = newInvariantConstraintBuilder()
    .withName("ValueMoreThan10")
    .withExpression("self.value > 10")
    .build();

useEntityType(entity)
    .withInvariantConstraints(constraint)
    .build();
```

---

## 16. Measures & Units

**JSL:** No explicit measure syntax in the JSL itest models.

**ESM:**
```java
Unit day = newDurationUnitBuilder()
    .withName("day")
    .withRateDividend(1.0).withRateDivisor(1.0)
    .withUnitType(DurationType.DAY).build();

Measure timeMeasure = newMeasureBuilder()
    .withName("Time")
    .withUnits(Arrays.asList(day)).build();
```

---

## 17. Expression Syntax Translation

This is the most critical mapping. JSL and ESM use different expression syntax:

| Concept | JSL Expression | ESM Expression String |
|---------|---------------|----------------------|
| **Collection method** | `self.items.sum(i \| i.x)` | `self.items!sum(i \| i.x)` |
| **All instances** | `Product.all()` | `M::Product` |
| **Filter** | `Lead.all().filter(l \| l.x > 5)` | `M::Lead!filter(l \| l.x > 5)` |
| **Count/size** | `self.items.size()` | `self.items!count()` |
| **Any** | `Lead.any()` | `M::Lead!any()` |
| **First** | `self.items.first(i \| i.name).any()` | `self.items!head(i \| i.name)` |
| **Avg** | `self.items.avg(i \| i.x)` | `self.items!avg(i \| i.x)` |
| **Min/Max** | `self.items.min(i \| i.x)` | `self.items!min(i \| i.x)` |
| **Enum literal** | `MyEnum#Bombastic` | `M::MyEnum#Bombastic` |
| **String literal** | `"hello"` | `'hello'` |
| **Date literal** | `` `2022-07-11` `` | `` `2022-07-11` `` |
| **Timestamp literal** | `` `2022-07-11T19:09:33Z` `` | `` `2022-07-11T19:09:33Z` `` |
| **Time literal** | `` `23:59:59` `` | `` `23:59:59` `` |
| **String concat** | `self.a + " " + self.b` | `self.a + ' ' + self.b` |
| **isDefined** | `self.x.isDefined()` | `self.x!isDefined()` |
| **isUndefined** | `self.x.isUndefined()` | `self.x!isUndefined()` |
| **matches** | `self.x.matches(pattern = ".*t.*")` | `self.x!matches(pattern = '.*t.*')` |
| **asString** | `self.color.asString()` | `self.color!asString()` |
| **upperCase** | `self.name.upperCase()` | `self.name!upperCase()` |
| **round** | `1.23.round()` | `1.23!round()` |
| **abs** | `2.9.abs()` | `2.9!abs()` |
| **Date.now** | `Date.now()` | `Date!now()` |
| **Timestamp.now** | `Timestamp.now()` | `Timestamp!now()` |
| **Time.of** | `Time.of(hour=23,minute=59,second=59)` | `Time!of(hour=23,minute=59,second=59)` |
| **Date.of** | `Date.of(year=2022,month=11,day=4)` | `Date!of(year=2022,month=11,day=4)` |
| **Logical AND** | `l.value > min and l.value < max` | `l.value > min and l.value < max` |
| **Container** | `self.container(type = Bucket)` | `self!container(M::Bucket)` |
| **Navigation** | `self.product.name` | `self.product.name` |
| **Boolean compare** | `2 > -1` | `2 > -1` |

### Key Rules:
1. **Dot → Bang:** All method/function calls use `!` instead of `.` in ESM
2. **Model prefix:** Global type references get `M::` prefix
3. **`.all()` is implicit:** JSL `Lead.all()` → ESM `M::Lead`
4. **`.size()` → `!count()`:** Different name for collection count
5. **`.first().any()` → `!head()`:** Different name for first-element-by-ordering
6. **String quotes:** Double quotes `"..."` in JSL → single quotes `'...'` in ESM expressions
7. **Date/time/timestamp literals:** Backtick syntax is the same in both
8. **Navigation (dot):** Simple property access stays as dot notation in both
9. **Logical operators:** `and`, `or`, `not`, `implies` — same in both

---

## 18. JSL `field` vs `relation` — Critical Distinction

In JSL, `field` and `relation` have **different semantics** when the type is an entity:

| JSL | Meaning | ESM RelationKind |
|-----|---------|-----------------|
| `field EntityX ref;` | **Composition** — owned, cascade delete | `COMPOSITION` |
| `field EntityX[] refs;` | **Composition collection** — owned | `COMPOSITION` |
| `relation EntityX ref;` | **Association** — reference only | `ASSOCIATION` |
| `relation EntityX[] refs;` | **Association collection** | `ASSOCIATION` |
| `relation EntityX ref opposite:y;` | **Two-way association** | `ASSOCIATION` (TwoWayRelationMember) |
| `relation EntityX[] refs opposite-add:y;` | **Composition with back-ref** | `COMPOSITION` |

---

## 19. MemberType Summary

| JSL Construct | ESM MemberType | Description |
|--------------|---------------|-------------|
| `field Type name;` (on entity) | `STORED` | Persistent stored attribute |
| `field Type name <= expr;` (on entity) | `DERIVED` | Computed from expression |
| `field Type name <=> mapped.attr;` (on transfer) | `MAPPED` | Read-write bound to entity |
| `field Type name <= mapped.attr;` (on transfer) | `DERIVED` | Read-only from entity |
| `relation Type name <= expr;` (derived relation) | `DERIVED` | Computed relation |
| N/A (ESM only) | `TRANSIENT` | Non-persistent, memory only |

---

## 20. Complete ESM Test Skeleton

```java
@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
public class MyTest {

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testSomething(JudoRuntimeFixture runtimeFixture,
                               JudoDatasourceFixture datasourceFixture) {
        // 1. Define types
        StringType stringType = newStringTypeBuilder()
            .withName("String").withMaxLength(255).build();
        NumericType integerType = newNumericTypeBuilder()
            .withName("Integer").withPrecision(9).withScale(0).build();

        // 2. Define entity attributes
        DataMember nameAttr = newDataMemberBuilder()
            .withName("name").withDataType(stringType)
            .withMemberType(STORED).build();

        // 3. Define entity
        EntityType entity = newEntityTypeBuilder()
            .withName("MyEntity").withAttributes(nameAttr).build();
        useEntityType(entity)
            .withMapping(newMappingBuilder().withTarget(entity).build())
            .build();

        // 4. Build model
        Model model = newModelBuilder()
            .withName("M")
            .withElements(stringType, integerType, entity)
            .build();

        // 5. Initialize runtime
        runtimeFixture.init(model, datasourceFixture);

        // 6. Get EClass reference
        EClass eClass = runtimeFixture.getAsmUtils()
            .getClassByFQName("M.MyEntity").orElseThrow();

        // 7. Perform DAO operations
        Payload created = runtimeFixture.getDao().create(
            eClass, Payload.map("name", "test"), null);

        // 8. Assert
        assertThat(created.getAs(String.class, "name"), equalTo("test"));
    }
}
```

---

## 21. Measured Types (Units of Measure)

**JSL:** No explicit measure syntax in JSL itest models.

**ESM:**
```java
// 1. Define units with conversion rates
Unit dm = newDurationUnitBuilder()   // or newLengthUnitBuilder(), etc.
    .withName("dm").withSymbol("dm")
    .withRateDividend(1.0).withRateDivisor(10.0).build();

Unit m = newDurationUnitBuilder()
    .withName("m").withSymbol("m")
    .withRateDividend(1.0).withRateDivisor(1.0).build();

Unit km = newDurationUnitBuilder()
    .withName("km").withSymbol("km")
    .withRateDividend(1000.0).withRateDivisor(1.0).build();

// 2. Define measure grouping units
Measure lengthMeasure = newMeasureBuilder()
    .withName("Length").withUnits(dm, m, km).build();

// 3. Define measured types (typed attributes backed by a unit)
MeasuredType lengthInMeter = newMeasuredTypeBuilder()
    .withName("lengthInMeter")
    .withPrecision(10).withScale(3)
    .withStoreUnit(m).build();

// 4. Use as data type on attributes
newDataMemberBuilder()
    .withName("distance").withDataType(lengthInMeter)
    .withMemberType(STORED).build();
```

> **Note:** `MeasuredType` extends `NumericType` — it has precision/scale plus a `storeUnit` that determines the unit for persistence. The runtime handles unit conversions automatically.

---

## 22. Transient Members

**JSL:** No direct equivalent.

**ESM:**
```java
newDataMemberBuilder()
    .withName("optionalLicensePlate")
    .withDataType(stringType)
    .withRequired(false)
    .withMemberType(MemberType.TRANSIENT)
    .build();
```

> **Note:** `TRANSIENT` fields exist only in memory on transfer objects — they are never persisted to the database. Used for temporary input parameters, computed UI-only fields, etc.

---

## 23. Range Types & Selection Marker

**JSL** (from transfer relations):
```jsl
relation TransferCity city <= mapped.city choices:City.all();
```

**ESM:** Range types use a special `__selected` boolean marker to track selection state:
```java
public static final String SELECTED = "__selected";

// The transfer relation gets a range expression:
newOneWayRelationMemberBuilder()
    .withName("city").withTarget(cityTransfer)
    .withLower(0).withUpper(1)
    .withMemberType(MAPPED).withBinding(cityRelation)
    .withRelationKind(RelationKind.AGGREGATION)
    .build();
```

> **Note:** When using ranges, the DAO returns candidates with `__selected = true/false` to indicate which item is currently selected.

---

## 24. DAO Operations Reference

The generic DAO API used in ESM tests:

### Create
```java
Payload created = runtimeFixture.getDao().create(
    eClass, Payload.map("name", "test"), null);

// With QueryCustomizer (e.g. empty mask):
Payload created = runtimeFixture.getDao().create(eClass,
    Payload.map("name", "test"),
    DAO.QueryCustomizer.builder().mask(Collections.emptyMap()).build());
```

### Search with QueryCustomizer
```java
// Simple search (all instances)
List<Payload> all = runtimeFixture.getDao().search(eClass,
    DAO.QueryCustomizer.builder().build());

// With ordering
List<Payload> sorted = runtimeFixture.getDao().search(eClass,
    DAO.QueryCustomizer.builder()
        .orderBy(DAO.OrderBy.builder()
            .attribute(nameAttr).descending(false).build())
        .build());

// With filter
List<Payload> filtered = runtimeFixture.getDao().search(eClass,
    DAO.QueryCustomizer.builder()
        .filter("this.name == 'test'")
        .build());

// With seek pagination (limit + offset)
List<Payload> page = runtimeFixture.getDao().search(eClass,
    DAO.QueryCustomizer.builder()
        .orderBy(DAO.OrderBy.builder()
            .attribute(nameAttr).descending(false).build())
        .seek(DAO.Seek.builder().limit(10).offset(20).build())
        .build());

// With mask (select specific attributes)
List<Payload> masked = runtimeFixture.getDao().search(eClass,
    DAO.QueryCustomizer.builder()
        .mask(Collections.emptyMap())
        .build());
```

### Get by Identifier
```java
Payload found = runtimeFixture.getDao().getByIdentifier(eClass,
    payload.getAs(runtimeFixture.getIdProvider().getType(),
        runtimeFixture.getIdProvider().getName()))
    .orElseThrow();
```

### Static Data Access
```java
// Get a single static/derived value
Payload value = runtimeFixture.getDao().getStaticData(attribute);
```

### Payload Access Patterns
```java
// Typed attribute access
String name = payload.getAs(String.class, "name");
Integer count = payload.getAs(Integer.class, "count");
UUID id = payload.getAs(UUID.class, "id");

// Nested collection payloads
Collection<Payload> items = payload.getAsCollectionPayload("items");

// Empty payload
Payload empty = Payload.empty();

// Map-style payload
Payload data = Payload.map("field1", value1, "field2", value2);
```

---

## 25. Sequence Access

**JSL:** No direct syntax for sequences.

**ESM:**
```java
// Derived field that reads a sequence
newDataMemberBuilder()
    .withName("seqValue").withDataType(integerType)
    .withMemberType(DERIVED)
    .withGetterExpression("M::Integer!getVariable('SEQUENCE', 'mySequence')")
    .build();

// Default value from sequence (auto-increment)
newDataMemberBuilder()
    .withName("orderNum").withDataType(integerType)
    .withMemberType(STORED)
    .withDefaultExpression("Integer!getVariable('SEQUENCE', 'DEFAULT')")
    .build();
```

---

## 26. Constructs That Exist Only in JSL (No Direct ESM Equivalent)

| JSL Construct | Notes |
|--------------|-------|
| `import` / `as` aliases | ESM is flat — everything in one Model |
| `error MyError { ... }` | Modeled as unmapped transfer objects or handled by runtime |
| `view` / `row` / `link` / `table` | UI-layer constructs — separate JSL→UI transformation |
| `actor ... { link ... }` | Actor accesses in ESM don't have view/link concepts |
| `event create/update/delete` | Modeled as operations with specific OperationType |
| `choices:Entity.all()` | Range/choices on transfer relations — ESM uses `.withRangeType()` |
| `eager:true` on JSL relations | Handled at DAO query level in ESM, not in model |
| `regex:` on type definitions | ESM DataMember supports `.withRegExp()` |
| `opposite-add:` | Synthetic back-ref — in ESM, just use COMPOSITION |

## 27. Constructs That Exist Only in ESM (No Direct JSL Equivalent)

| ESM Construct | Notes |
|--------------|-------|
| `useEntityType(e).withMapping(...)` | Self-mapping required for DAO — implicit in JSL |
| `RelationKind.AGGREGATION` | Transfer-level non-owning reference — JSL uses `relation` on transfer |
| `MemberType.TRANSIENT` | Non-persistent fields — no JSL equivalent |
| `withCreateable/Updateable/Deleteable` | Fine-grained CRUD flags — JSL uses `create:true`, `update:true`, `delete:true` |
| `StaticNavigation` / `StaticData` | Global data access points — JSL uses root-level queries |
| `Measure` / `DurationUnit` | Measurement units — not in JSL itest models |
| `MeasuredType` | Numeric type with unit of measure — `withStoreUnit()` |
| `Integer!getVariable('SEQUENCE', ...)` | Sequence access in expressions |
| `DAO.QueryCustomizer` | Search with ordering, filtering, seek pagination, masks |
| `DAO.Seek` | Pagination with `limit` and `offset` |
| `__selected` marker | Range type selection tracking |
| `CompositeClassLoader` | Test infrastructure only |
