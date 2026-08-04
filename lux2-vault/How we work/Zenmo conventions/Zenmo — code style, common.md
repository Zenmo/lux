# Common code style

This part applies to backend, frontend and all programming and markup languages

## Line length

The maximum line length is 120 characters.

This excludes indentation. So a line of Java code which is indented two levels has as maximum length of 2 x 4 + 120 = 128 characters.

## Variable naming

### Abbreviation

Do not abbreviate words in class, method or variable names unless the abbreviation is more common than the full word. This also goes for CSS class names. 

Avoid single-letter variable names.

2-letter abbreviations are almost always nonobvious and should be avoided. Never cut off words in names to save space.

Good abbreviations:

- HTTP
- JSON
- ESDL
- CAPEX
- OPEX
- kWh
- kW

Bad abbreviations:

- DA -> Day Ahead
- Conf -> config / configuration

#### Variable name exemptions

For **variable names only** a few cases are exempt:

##### One-line lambdas

```java
var assetIds = assets.map(a -> a.id)
```

##### Loop counters

```java
for (let i = 0; i < assets.length; i++) {
```

##### Common domain terms

This is an exhaustive list of terms specific to Energy System Modelling which may be abbreviated:

- gc = gridconnection
- gn = gridnode

Again, **only for variables** and only when they have a limited scope.

#### Other exemptions

Common patterns such at T or E for a generic type, or I-prefix for an interface.

### Compound names

Use compound names to clarify meaning and intent.

Good examples:

- rootAsset
- defaultSetting

## Comments

A class or its most important method usually should have a comment.

Comments should not explain things that are obvious from the class or method name, parameter names, exception messages or log messages.

Rather it should explain the background:

- broader context of the class within the program
- what assumptions are made that are not possible to check in the code
- what do the parameters represent, how did they come into existence

Comments on parts or details should be close to the code which they apply to. They should not all go at the top of the class.

Comments should be in English.

## 