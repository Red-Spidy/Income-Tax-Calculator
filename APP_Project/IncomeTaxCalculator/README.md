# Income Tax Calculator

A Java Swing desktop app that calculates Indian income tax on a gross annual salary under the
old or new regime (FY 2026-27 rules) and saves the results to MySQL.

## Folder structure

```
IncomeTaxCalculator/
├── src/incometax/
│   ├── tax/   Regime, TaxCalculator, TaxBreakdown – tax rules (slabs, standard deduction, 87A rebate, surcharge, cess)
│   ├── db/    DatabaseConfig, TaxRecord, TaxRecordRepository – all MySQL access
│   └── ui/    MainFrame (window + Home), CalculatorPanel (both regimes side by side), RecordsPanel, Ui (₹ formatting)
├── test/incometax/ – self-checking tests for the tax rules (TaxCalculatorTest) and ₹ formatting (UiTest)
├── resources/  images.png, db.properties.example (copy to db.properties – gitignored)
├── sql/schema.sql – creates the taxdb database and its tables
└── lib/        mysql-connector-j-8.4.0.jar (JDBC driver)
```

## Setup

1. Create the database: `mysql -u root -p < sql/schema.sql` (safe to re-run).
2. Copy `resources/db.properties.example` to `resources/db.properties` and set your MySQL password.
   Environment variables `TAXDB_URL`, `TAXDB_USER` and `TAXDB_PASSWORD` override the file.

## Run

In IntelliJ, run `incometax.ui.MainFrame`. From a terminal (in this folder):

```
javac -encoding UTF-8 -d out $(find src -name '*.java')
java -cp "out:resources:lib/mysql-connector-j-8.4.0.jar" incometax.ui.MainFrame
```

## Test

```
javac -encoding UTF-8 -d out $(find src test -name '*.java')
java -cp out incometax.tax.TaxCalculatorTest
java -cp out incometax.ui.UiTest
```

## Tax rules modelled

Resident individual below 60, salaried. Gross salary minus standard deduction (₹75,000 new /
₹50,000 old), slab tax, Section 87A rebate (up to ₹12 lakh taxable income in the new regime, with
marginal relief; up to ₹5 lakh in the old regime), surcharge above ₹50 lakh (with marginal relief;
capped at 25% in the new regime), then 4% cess. Other deductions (80C etc.), age-based exemptions
and capital gains are not modelled.
