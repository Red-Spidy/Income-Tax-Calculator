package incometax.tax;

/** The two Indian income tax regimes, each stored in its own database table. */
public enum Regime {
    OLD("Old", "old_regime"),
    NEW("New", "new_regime");

    private final String displayName;
    private final String tableName;

    Regime(String displayName, String tableName) {
        this.displayName = displayName;
        this.tableName = tableName;
    }

    public String displayName() {
        return displayName;
    }

    public String tableName() {
        return tableName;
    }
}
