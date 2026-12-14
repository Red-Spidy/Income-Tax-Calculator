package incometax.db;

/** One saved calculation: a row of the old_regime or new_regime table. */
public record TaxRecord(int id, String name, double income, double tax) {
}
