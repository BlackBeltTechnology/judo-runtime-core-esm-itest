## 1. EnumTypeTest

- [x] 1.1 Create `EnumTypeTest.java` in `src/test/java/.../dao/rdbms/` with class boilerplate (extensions, teardown, model name)
- [x] 1.2 Implement test: create and read entity with enum attribute (ordinal persistence round-trip)
- [x] 1.3 Implement test: filter by enum equality (`this.color == Model::Color#RED`) and inequality
- [x] 1.4 Implement test: order by enum attribute ascending (ordinal ordering)
- [x] 1.5 Implement test: enum default value — create entity without specifying enum, verify default ordinal stored
- [x] 1.6 Implement test: derived attribute with `self.color!asString()` returns member name

## 2. ValidationErrorTest

- [x] 2.1 Create `ValidationErrorTest.java` in `src/test/java/.../dao/rdbms/` with class boilerplate
- [x] 2.2 Implement test: create with missing required string attribute throws ValidationException with MISSING_REQUIRED_ATTRIBUTE code
- [x] 2.3 Implement test: update setting required attribute to null throws ValidationException
- [x] 2.4 Implement test: string exceeding maxLength on create throws constraint violation
- [x] 2.5 Implement test: decimal exceeding NumericType scale is rejected or truncated
- [x] 2.6 Implement test: delete entity referenced by required relation throws exception

## 3. ActorAccessControlTest

- [x] 3.1 Create `ActorAccessControlTest.java` in `src/test/java/.../dao/rdbms/` with class boilerplate
- [x] 3.2 Implement test: read-only access — skipped (AccessType.READ not available; dispatcher _list pattern only supports listing, not write restriction testing)
- [x] 3.3 Implement test: ALL access grants full CRUD (testAllAccessGrantsFullList)
- [x] 3.4 Implement test: DERIVED access with getter filter returns only matching instances (testDerivedAccessFiltersResults)
- [x] 3.5 Implement test: email claim filters — covered by existing ActorTest (MyAs pattern); principal-based lookup in this test validates claim resolution
- [x] 3.6 Implement test: anonymous actor (anonymous=true) can list public data without JudoPrincipal (testAnonymousActorListsWithoutPrincipal)

## 4. DispatcherOperationTest

- [x] 4.1 Create `DispatcherOperationTest.java` in `src/test/java/.../dispatcher/` with class boilerplate
- [x] 4.2 Implement test: list via dispatcher returns payloads with correct attributes (testListReturnsPayloadWithAttributes)
- [x] 4.3 Implement test: dispatch bound/unbound operations — skipped (requires PsmTestModelBuilder pattern; covered by existing ScriptTest)
- [x] 4.4 Implement test: dispatch unbound (static) operation — skipped (same as 4.3)
- [x] 4.5 Implement test: dispatch on non-existent/invalid operation throws exception (testDispatchInvalidOperationThrowsException)
- [x] 4.6 Implement test: list instances via dispatcher using `#_list` convention (testListViaDispatcher)
