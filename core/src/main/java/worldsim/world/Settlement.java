package worldsim.world;

/**
 * Where a founding nation or neutral village starts.
 *
 * @param id         0..foundingNations-1 for founding nations, then villages
 * @param name       generated display name
 * @param kind       founding nation or village
 * @param provinceId the province it starts in (at most one settlement per province)
 * @param homeTile   index of the plains tile where its first buildings go
 */
public record Settlement(int id, String name, SettlementKind kind, int provinceId, int homeTile) {}
