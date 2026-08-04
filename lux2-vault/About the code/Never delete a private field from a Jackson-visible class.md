# Never delete a private field from a Jackson-visible class

*A private field with zero call sites anywhere in the repository can still be written into every saved file. Two of them are. Measured record: [[U8]].*

## The rule

> No private **field** may be deleted from any class in the `J_EA` hierarchy or from any class carrying `@JsonAutoDetect(fieldVisibility = ANY)` — the five `java.lang.reflect` files are not the whole reflective surface.

Searching for `java.lang.reflect` finds five files in the backend, and it is tempting to treat those five as the complete list of places where a name can be reached without a call site. They are not: **reflection also arrives by annotation**, and an annotated class carries no import that a scan can see.

## The two fields this was measured on

| File:line | Field | Census verdict | Measured verdict |
|---|---|---|---|
| `J_ChargePoint.java:27` | `private int nbSockets` | unused | **serialised by Jackson — kept** |
| `J_EAStorageGas.java:15` | `private double lossFactor_r = 0` | unused | **serialised by Jackson — kept** |

Both were flagged as dead by a whole-repository name scan whose qualifier was *"in a file that uses no reflection"*, read as "does not import `java.lang.reflect`". But:

- `J_ChargePoint` is itself annotated `@JsonAutoDetect(fieldVisibility = Visibility.ANY, …)`.
- `J_EAStorageGas` inherits the identical annotation from `J_EA` (via `J_EAStorage` → `J_EAFlex` → `J_EA`); Jackson resolves class annotations up the superclass chain.

`fieldVisibility = ANY` means Jackson auto-detects **private** fields.

## How to settle it: serialise an instance

Do not argue it from the source — a throwaway JUnit probe (`U8ReflectProbe`, never committed) serialises one instance of each class with a plain `ObjectMapper` and prints what comes out:

```
J_ChargePoint  json = {"type":"energy.lux.model.J_ChargePoint","@id":"…","hasSocketRestrictions":false,
                       "nbSockets":0,"maxChargeCapacityPerSocket_kW":0.0,…}
J_EAStorageGas json = {"type":"energy.lux.model.J_EAStorageGas","@id":"…",…,
                       "energyCarrier":"METHANE","lossFactor_r":0.0,"capacityGas_kW":0.0}
J_EAStorageGas getDeclaredFields = [energyCarrier, lossFactor_r, capacityGas_kW]
```

Both names appear as JSON properties. Deleting them would have silently changed the serialised shape of **every charge point and every gas store** — a field with zero call sites can still put a number on a chart, in two files nobody had flagged, and one that the anchors cannot see because the anchors compare energy totals, not JSON.

Whether these two fields should eventually go is a real question, but it is a **JSON-contract** question for the team, not a dead-code question.
