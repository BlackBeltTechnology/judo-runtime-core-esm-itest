# JSL vs ESM Expression Syntax

What to write in ESM `withGetterExpression("...")` / `withDefaultExpression("...")` when translating from a JSL `.jsl` file.

All ESM examples are verified against actual ESM itest code. All JSL examples are from actual `.jsl` itest model files.

---

## Quick Rules

1. **Dot → Bang** for function/method calls: `.sum()` → `!sum()`
2. **Entity.all() → M::Entity**: drop `.all()`, prefix with `M::`
3. **String quotes**: `"hello"` → `'hello'` (inside Java strings)
4. **Rename `.size()`** → `!count()` (collections) or `!length()` (strings)
5. **Rename `.upper()`** → `!upperCase()`, `.lower()` → `!lowerCase()`
6. **Rename `.left(count=N)`** → `!first(N)`, `.right(count=N)` → `!last(N)`
7. **Rename `.first(x|expr)`** → `!heads(x|expr)`, `.last(x|expr)` → `!heads(x|expr DESC)`
8. **Decompose `.plus(years=1,days=2)`** → `!plusYears(1)!plusDays(2)`
9. **Expand `.orElse(X)`** → `(expr!isDefined() ? expr : X)`
10. **Expand `X ^ N`** → `X * X * ... * X` (N times)
11. **Named params → positional**: `.of(year=2022, month=11, day=4)` → `!of(2022, 11, 4)`
12. **Keep** property navigation dots: `self.product.name` stays as-is
13. **Keep** operators: `and`, `or`, `not`, `+`, `-`, `*`, `/`, `==`, `!=`, `<`, `>`, `<=`, `>=`
14. **Keep** ternary: `condition ? then : else`
15. **Keep** temporal literals: `` `2022-07-11` ``, `` `23:59:59` ``, `` `2022-07-11T19:09:33Z` ``

---

## Entity / Type References

| JSL | ESM |
|-----|-----|
| `Lead.all()` | `M::Lead` |
| `Lead.all().filter(...)` | `M::Lead!filter(...)` |
| `Lead.any()` | `M::Lead!any()` |
| `Lead.all().size()` | `M::Lead!count()` |
| `MyEnum#Bombastic` | `M::MyEnum#Bombastic` |
| `SC::Contract` (imported) | `M::Contract` (flat model, no imports) |

---

## Property Navigation (unchanged)

| JSL | ESM |
|-----|-----|
| `self.firstName` | `self.firstName` |
| `self.product.name` | `self.product.name` |
| `self.owner.city.country.name` | `self.owner.city.country.name` |

---

## Collection Functions

| JSL | ESM |
|-----|-----|
| `self.items.sum(i \| i.number)` | `self.items!sum(i \| i.number)` |
| `self.items.avg(i \| i.number)` | `self.items!avg(i \| i.number)` |
| `self.items.min(i \| i.number)` | `self.items!min(i \| i.number)` |
| `self.items.max(i \| i.number)` | `self.items!max(i \| i.number)` |
| `self.items.size()` | `self.items!count()` |
| `self.items.filter(i \| i.x > 5)` | `self.items!filter(i \| i.x > 5)` |
| `self.items.any()` | `self.items!any()` |
| `self.items.empty()` | `self.items!empty()` |
| `self.items.exists(i \| true)` | `self.items!exists(i \| true)` |

---

## Collection Functions (with renames)

| JSL | ESM | Note |
|-----|-----|------|
| `self.items.size()` | `self.items!count()` | **rename** on collections |
| `self.name.size()` | `self.name!length()` | **rename** on strings |
| `self.items.first(i \| i.name).any()` | `self.items!heads(i \| i.name)` | **rename** first→heads |
| `self.items.last(i \| i.name).any()` | `self.items!heads(i \| i.name DESC)` | **rename** + DESC |
| `self.items.front(i \| i.name)` | `self.items!tails(i \| i.name DESC)` | **rename** front→tails DESC |
| `self.items.back(i \| i.name)` | `self.items!tails(i \| i.name)` | **rename** back→tails |

---

## String Functions

| JSL | ESM |
|-----|-----|
| `self.name.upper()` | `self.name!upperCase()` |
| `self.name.lower()` | `self.name!lowerCase()` |
| `self.name.left(count = 3)` | `self.name!first(3)` |
| `self.name.right(count = 3)` | `self.name!last(3)` |
| `self.name.size()` | `self.name!length()` |
| `self.name.matches(pattern = ".*t.*")` | `self.name!matches('.*t.*')` |
| `self.name.like(pattern = "%test%")` | `self.name!like('%test%')` |
| `self.name.ilike(pattern = "%test%")` | `self.name!ilike('%test%')` |
| `self.name.position(substring = "x")` | `self.name!position('x')` |
| `self.name.replace(oldstring = "a", newstring = "b")` | `self.name!replace('a', 'b')` |
| `self.name.substring(count = 3, offset = 1)` | `self.name!substring(3, 1)` |
| `self.name.lpad(size = 10)` | `self.name!lpad(10)` |
| `self.name.rpad(size = 10)` | `self.name!rpad(10)` |

---

## Numeric Functions

| JSL | ESM |
|-----|-----|
| `self.value.abs()` | `self.value!abs()` |
| `self.value.round()` | `self.value!round()` |
| `self.value.round(scale = 2)` | `self.value!round(2)` |
| `1.23.round()` | `1.23!round()` |
| `2.9.abs()` | `2.9!abs()` |
| `self.x ^ 3` | `self.x * self.x * self.x` |

---

## Boolean / Null Functions

| JSL | ESM |
|-----|-----|
| `self.x.isDefined()` | `self.x!isDefined()` |
| `self.x.isUndefined()` | `self.x!isUndefined()` |
| `self.x.orElse(42)` | `(self.x!isDefined() ? self.x : 42)` |
| `self.color.asString()` | `self.color!asString()` |
| `true.asString()` | `true!asString()` |

---

## Type Functions

| JSL | ESM |
|-----|-----|
| `self.typeOf(type = EntityX)` | `self!typeOf(M::EntityX)` |
| `self.kindOf(type = EntityX)` | `self!kindOf(M::EntityX)` |
| `self.asType(type = EntityX)` | `self!asType(M::EntityX)` |
| `self.asCollection(type = EntityX)` | `self!asCollection(M::EntityX)` |
| `self.container(type = Parent)` | `self!container(M::Parent)` |
| `self.memberOf(instances = X)` | `self!memberOf(X)` |
| `self.contains(instance = X)` | `self!contains(X)` |

---

## Date / Time / Timestamp

### Construction

| JSL | ESM |
|-----|-----|
| `Date.now()` | `Date!now()` |
| `Timestamp.now()` | `Timestamp!now()` |
| `Date.of(year = 2022, month = 11, day = 4)` | `Date!of(2022, 11, 4)` |
| `Time.of(hour = 23, minute = 59, second = 59)` | `Time!of(23, 59, 59, 0)` |
| `Time.of(hour = 23, minute = 59)` | `Time!of(23, 59, 0, 0)` |
| `Timestamp.of(date = D, time = T)` | `Timestamp!of(D, T)` |

### Arithmetic (`.plus()` decomposes)

| JSL | ESM |
|-----|-----|
| `self.date.plus(years = 1)` | `self.date!plusYears(1)` |
| `self.date.plus(months = 2)` | `self.date!plusMonths(2)` |
| `self.date.plus(days = 3)` | `self.date!plusDays(3)` |
| `self.ts.plus(hours = 1)` | `self.ts!plusHours(1)` |
| `self.ts.plus(minutes = 30)` | `self.ts!plusMinutes(30)` |
| `self.ts.plus(seconds = 10)` | `self.ts!plusSeconds(10)` |
| `self.ts.plus(milliseconds = 500)` | `self.ts!plusMilliseconds(500)` |
| `self.ts.plus(years = 1, months = 2, days = 3)` | `self.ts!plusYears(1)!plusMonths(2)!plusDays(3)` |

### Other Temporal

| JSL | ESM |
|-----|-----|
| `self.end.elapsedTimeFrom(self.start)` | `self.end!elapsedTimeFrom(self.start)` |
| `Duration.fromMilliseconds(milliseconds = N)` | `Duration!fromMilliseconds(N)` |

---

## Literals

| JSL | ESM |
|-----|-----|
| `"hello"` | `'hello'` |
| `42` | `42` |
| `3.14` | `3.14` |
| `true` / `false` | `true` / `false` |
| `` `2022-07-11` `` | `` `2022-07-11` `` |
| `` `23:59:59` `` | `` `23:59:59` `` |
| `` `2022-07-11T19:09:33Z` `` | `` `2022-07-11T19:09:33Z` `` |

---

## Default Values

| JSL | ESM `withDefaultExpression()` |
|-----|------|
| `default:1` | `"1"` |
| `default:2.34` | `"2.34"` |
| `default:"test"` | `"'test'"` |
| `default:true` | `"true"` |
| `default:MyEnum#Bombastic` | `"M::MyEnum#Bombastic"` |
| `` default:`2022-07-11` `` | `` "`2022-07-11`" `` |
| `` default:`23:59:59` `` | `` "`23:59:59`" `` |
| `default:Date.now()` | `"Date!now()"` |
| `default:2 > -1` | `"2 > -1"` |
| `default:1.23.round()` | `"1.23!round()"` |
| `default:ReferenceEntity.all().sum(e \| e.x)` | `"M::ReferenceEntity!sum(e \| e.x)"` |
| `default:EntityH.any().alwaysUndefined` | `"M::EntityH!any().alwaysUndefined"` |

---

## Derived Expressions

| JSL | ESM `withGetterExpression()` |
|-----|------|
| `<= self.firstName + " " + self.lastName` | `"self.firstName + ' ' + self.lastName"` |
| `<= self.items.sum(i \| i.number)` | `"self.items!sum(i \| i.number)"` |
| `<= self.items.size()` | `"self.items!count()"` |
| `<= self.boolAttr` | `"self.boolAttr"` |
| `<= self.leads.size()` | `"self.leads!count()"` |
| `<= self.quantity * self.unitPrice` | `"self.quantity * self.unitPrice"` |
| `<= self.color.asString()` | `"self.color!asString()"` |
| `` <= `2023-03-20T11:11Z` `` | `` "`2023-03-20T11:11Z`" `` |

---

## Filter Expressions (Derived Relations)

| JSL | ESM `withGetterExpression()` |
|-----|------|
| `<= MyEntity.all().filter(e \| e.x == "test")` | `"M::MyEntity!filter(e \| e.x == 'test')"` |
| `<= MyEntity.all().filter(e \| e.x.matches(pattern = ".*t.*"))` | `"M::MyEntity!filter(e \| e.x!matches('.*t.*'))"` |
| `<= MyEntity.all().filter(e \| e.x.isUndefined())` | `"M::MyEntity!filter(e \| e.x!isUndefined())"` |
| `<= MyEntity.all().filter(e \| e.x.isDefined())` | `"M::MyEntity!filter(e \| e.x!isDefined())"` |
| `<= Car.all().filter(c \| c.owner.name == "Teszt Elek")` | `"M::Car!filter(c \| c.owner.name == 'Teszt Elek')"` |
| `<= Car.all().filter(c \| c.owner.city.country.continent.isDefined())` | `"M::Car!filter(c \| c.owner.city.country.continent!isDefined())"` |
| `<= self.items.filter(i \| i.product.name == "Product1")` | `"self.items!filter(i \| i.product.name == 'Product1')"` |
| `<= Bucket.all().filter(b \| b.product1Items.size() != 0)` | `"M::Bucket!filter(b \| b.product1Items!count() != 0)"` |
| `<= self.orders.filter(o \| o.items.size() > 1)` | `"self.orders!filter(o \| o.items!count() > 1)"` |
| `<= D.all().any()` | `"M::D!any()"` |
| `<= D.all().any().e` | `"M::D!any().e"` |
| `<= self.items.first(i \| i.name).any()` | `"self.items!heads(i \| i.name)"` |

---

## Logical & Arithmetic (unchanged)

These operators are identical in JSL and ESM:

```
and   or   not   implies   xor
==    !=   <     >     <=    >=
+     -    *     /     div   mod
condition ? then : else
```

---

## Ternary / Conditional Expressions

The ternary operator syntax is identical in JSL and ESM:

| JSL | ESM |
|-----|-----|
| `self.x > 0 ? self.x : 0` | `self.x > 0 ? self.x : 0` |
| `self.x.isDefined() ? self.x : 42` | `self.x!isDefined() ? self.x : 42` |
| `self.name == "admin" ? true : false` | `self.name == 'admin' ? true : false` |

> **Note:** The `? :` structure itself is unchanged, but expressions inside may still need JSL→ESM conversion (dot→bang for functions, double→single quotes for strings, M:: prefix for types).

The JSL `.orElse()` function decomposes into a ternary in ESM:

| JSL | ESM |
|-----|-----|
| `self.x.orElse(42)` | `(self.x!isDefined() ? self.x : 42)` |
| `self.name.orElse("unknown")` | `(self.name!isDefined() ? self.name : 'unknown')` |

---

## Sorting & Positional Access (without lambda)

The `!sort()`, `!head()`, and `!tail()` functions can be chained without a lambda argument:

| JSL | ESM |
|-----|-----|
| `self.items.sort(i \| i.number DESC)` | `self.items!sort(i \| i.number DESC)` |
| `Entity.all().sort(e \| e.name)` | `M::Entity!sort(e \| e.name)` |
| `Entity.all().sort().first()` | `M::Entity!sort()!head()` |
| `self.courses.sort().first()` | `self.courses!sort()!head()` |
| `self.items.first(i \| i.name)` | `self.items!head(i \| i.name DESC)` |
| `self.items.last(i \| i.name)` | `self.items!tail(i \| i.name DESC)` |

> **Note:** `!head()` and `!tail()` can be used with or without a lambda. Without a lambda, they return the first/last element of an already-sorted collection. With a lambda, they sort and return in one step.

---

## Sequence & Environment Variables

| JSL | ESM |
|-----|-----|
| `Environment.getVariable(category = "CAT", key = "KEY")` | `Environment!getVariable('CAT', 'KEY')` |
| *(sequence access — no direct JSL syntax)* | `Integer!getVariable('SEQUENCE', 'seqName')` |
| *(system variable — no direct JSL syntax)* | `Timestamp!getVariable('SYSTEM', 'current_timestamp')` |

> **Note:** `Integer!getVariable('SEQUENCE', 'name')` is used both in `withGetterExpression()` for derived fields and in `withDefaultExpression()` for auto-incrementing defaults.

---

## Summary of All Renames

| JSL Name | ESM Name | Context |
|----------|----------|---------|
| `.size()` | `!count()` | Collection |
| `.size()` | `!length()` | String |
| `.upper()` | `!upperCase()` | String |
| `.lower()` | `!lowerCase()` | String |
| `.left(count=N)` | `!first(N)` | String |
| `.right(count=N)` | `!last(N)` | String |
| `.first(x\|expr)` | `!heads(x\|expr)` | Lambda ordering |
| `.last(x\|expr)` | `!heads(x\|expr DESC)` | Lambda ordering |
| `.front(x\|expr)` | `!tails(x\|expr DESC)` | Lambda ordering |
| `.back(x\|expr)` | `!tails(x\|expr)` | Lambda ordering |
| `.plus(years=N,...)` | `!plusYears(N)!plus...()` | Temporal arithmetic |
| `.orElse(X)` | `(expr!isDefined() ? expr : X)` | Null coalescing |
| `X ^ N` | `X * X * ... * X` | Power expansion |
| `.all()` | *(dropped)* | Entity collection access |
