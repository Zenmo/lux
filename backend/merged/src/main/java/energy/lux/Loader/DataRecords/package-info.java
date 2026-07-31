/**
 * PHASE 2 headless-loader DTOs — faithful ports of the AnyLogic loader's Lombok {@code *_data} value
 * classes (zero_Interface-Loader/_alp/Classes/Class.*_data.java). Those used
 * {@code @lombok.Value @lombok.Builder @lombok.experimental.Accessors(fluent=true)}; Java records are an
 * exact drop-in — immutable, and record accessors are already fluent ({@code gridnode_id()},
 * {@code capacity_kw()}), so no Lombok dependency is needed. Field NAMES, TYPES and ORDER mirror the
 * source DTOs verbatim (Double/Integer = nullable columns; double/int/boolean = non-null). Column→field
 * mapping and which fields the DB actually populates live in {@link energy.lux.Loader.ZeroDatabase}.
 *
 * <p>Six records here are PLACEHOLDERS with no components — the unported half of the AnyLogic DTO set.
 * Each carries its own note on why the headless port does not read it yet.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
package energy.lux.Loader.DataRecords;
