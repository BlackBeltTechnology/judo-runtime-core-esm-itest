# AGENTS.md — `src/test/java/hu/blackbelt/judo/runtime/core/dispatcher`

Integration tests of the dispatcher: operation calls, request and response conversion, filters, timestamps and text values, against an HSQLDB-backed runtime.

| File | Purpose |
| --- | --- |
| `CurrentTimestampConsistencyTest.java` | Tests `now()` in expressions under JVM zone `Europe/Budapest`, set in `@BeforeEach` and restored after each test (JNG-6429). Checks `now1` and `now2` are equal within one request, and that `RequestInstant` is closed after a failing call. The DST-gap test is skipped on hsqldb by `assumeFalse`. |
| `DispatcherOperationTest.java` | Tests `_listItems` on anonymous `PublicActor` with ALL access to `Item`: two rows, and names `alpha` and `beta`. An unknown operation must throw. Unused import `Dispatcher` and unused `@Slf4j`; `MockitoExtension` has no mocks. |
| `InvalidFilterValueTest.java` | Tests that an unconvertible filter value is refused with `CONVERSION_FAILED` at `<attr>[0].value` (JNG-6495). A bad `nonsense` operator is refused at `text[0].operator`. Valid values and null filters work. Owner-form values are not checked; a bad `day` in a range filter is refused. |
| `RequestConverterTest.java` | Tests `RequestConverter` validation. `testSimpleRequest` only requires some `ValidationException`; its catch logs and asserts nothing about codes. `testRequiredStringValues` expects 2, 3 and 4 `MISSING_REQUIRED_ATTRIBUTE` errors for three required-string variants. |
| `ResponseConverterKeyFilterTest.java` | Tests the `ResponseConverter` key filter on a generated model. Keeps declared features and `keepProperties` with non-null values. Drops unknown keys such as `_hidden`, default-value companion keys and null values. Embedded `child` uses its own rules. Unused `@Slf4j`. |
| `SpecialCharactersInTextTest.java` | Tests text filters and uniqueness for strings with quotes, backslashes, comment markers, a newline, `%_` and Unicode (JNG-6578). An equal filter returns the exact text. A duplicate `code` fails with `IDENTIFIER_ATTRIBUTE_UNIQUENESS_VIOLATION`. |
