# AGENTS.md — `src/test/java/hu/blackbelt/judo/runtime/core/dao/rdbms/custom`

Test-side custom value type `Gps` (latitude, longitude) with a mapper `Formatter` and `Converter` for its string form.

| File | Purpose |
| --- | --- |
| `Gps.java` | Value class with `@Builder`, `@Getter`, `@EqualsAndHashCode`: `latitude`, `longitude`. `parseString` returns null for blank input and throws `IllegalArgumentException` unless the text has exactly two comma-separated parts. `toString` joins both values with a comma and no space. |
| `GpsFormatter.java` | Implements `Formatter<Gps>`: `convertValueToString` and `parseString` delegate to `Gps`, `getType` returns `Gps.class`. Null value becomes null. Bad input throws from `Gps.parseString`. |
| `StringToGpsConverter.java` | Implements `Converter<String, Gps>` with `getSourceType` String and `getTargetType` Gps. `apply` delegates to `Gps.parseString`, so blank or null input gives null and bad input throws. Same parsing as `GpsFormatter`. |
