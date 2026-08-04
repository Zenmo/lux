package energy.lux.loader.datarecords;

/**
 * PLACEHOLDER â€” declared but NOT yet ported, so it has no components and nothing reads it.
 *
 * <p>The AnyLogic original is a Lombok {@code @Value @Builder @Accessors(fluent=true)} DTO in the demo
 * models under {@code backend/LUX_Demo/data} ({@code LUX_Demo_Woonwijk.alp},
 * {@code LUX_Demo_Bedrijventerrein.alp}). f_setDHWProfile_data is ExcludeFromBuild=true and commented out at its only call site (ZeroDatabase:74); Woonwijk's DHW pool is empty (HeadlessLoader:3671).
 *
 * <p>When the corresponding loader read is implemented, the components go here â€” field NAMES, TYPES and
 * ORDER mirroring the source DTO verbatim, as the twelve ported records in this package do.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public record DHWProfile_data() {}