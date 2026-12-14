# Income Tax Calculator

A Java Swing desktop app for Indian income tax (FY 2026-27 rules). It compares the old and new
regimes, works out tax on all your incomes, suggests which ITR form to file, and has a Gemini-powered
assistant that suggests tax-saving measures and helps with the form. Results are saved to MySQL.

## Screens

- **Calculator**: salary only, both regimes side by side, save to the records.
- **Income & ITR**: every income and deduction, live tax under both regimes, the ITR form with
  reasons, saved profiles, and the **tax assistant** chat.
- **Records**: saved salary calculations with search, edit and delete.

## Folder structure

```
IncomeTaxCalculator/
├── src/incometax/
│   ├── tax/    TaxCalculator, IncomeField, IncomeProfile, ItrAdvisor, … – tax and ITR rules (no UI, no database)
│   ├── db/     DatabaseConfig, TaxRecordRepository, IncomeProfileRepository, ProfileJson – all MySQL access
│   ├── ai/     GeminiClient, TaxAgent, TaxTools, AiConfig – the Gemini agent and the tools it calls
│   ├── config/ Settings – reads *.properties files and environment variables
│   └── ui/     MainFrame, CalculatorPanel, IncomePanel, ChatPanel, RecordsPanel, Ui
├── test/incometax/ – self-checking tests (run each class's main method)
├── resources/  images.png, db.properties.example, ai.properties.example (copy both without .example – gitignored)
├── sql/schema.sql – creates the taxdb database and its tables
└── lib/        mysql-connector-j-8.4.0.jar (JDBC driver), gson-2.15.0.jar (JSON for Gemini)
```

## Setup

1. Create the database: `mysql -u root -p < sql/schema.sql` (safe to re-run; it only adds what is missing).
2. Copy `resources/db.properties.example` to `resources/db.properties` and set your MySQL password.
   Environment variables `TAXDB_URL`, `TAXDB_USER` and `TAXDB_PASSWORD` override the file.
3. For the tax assistant, copy `resources/ai.properties.example` to `resources/ai.properties` and put your
   Gemini API key in `gemini.apiKey` (or set `GEMINI_API_KEY`). Without a key, everything except the chat works.

## Run

In IntelliJ, run `incometax.ui.MainFrame`. From a terminal (in this folder):

```
javac -encoding UTF-8 -cp lib/gson-2.15.0.jar -d out $(find src -name '*.java')
java -cp "out:resources:lib/mysql-connector-j-8.4.0.jar:lib/gson-2.15.0.jar" incometax.ui.MainFrame
```

## Test

```
javac -encoding UTF-8 -cp lib/gson-2.15.0.jar -d out $(find src test -name '*.java')
for t in tax.TaxCalculatorTest tax.TotalTaxTest tax.ItrAdvisorTest db.ProfileJsonTest ai.TaxAgentTest ui.UiTest; do
  java -cp "out:lib/gson-2.15.0.jar" incometax.$t | tail -1
done
```

The agent tests use a fake Gemini server, so they need no API key or network.

## How the tax assistant works

All figures and the ITR choice are computed in Java. Gemini is given tools (`get_income_profile`,
`calculate_tax`, `what_if`, `suggest_itr_form`, `explain_field`) and calls them to get numbers, e.g.
`what_if` works out how much more 80C or NPS would actually save. The person's name is never sent;
the amounts entered on the page are. The model is set by `gemini.model` (default `gemini-3.8-flash`).

## Tax rules modelled

Individual, FY 2026-27. Salary after standard deduction (₹75,000 new / ₹50,000 old) and HRA exemption
(old regime); house property (let-out at 70% of net rent minus interest; self-occupied interest up to
₹2 lakh in the old regime only); interest, dividends and other income; business income; old-regime
deductions (80C, 80D, 80CCD(1B), 80E, 80TTA / 80TTB); equity gains at 20% (111A) and 12.5% above
₹1.25 lakh (112A); other long-term gains at 12.5%; old-regime slabs by age; Section 87A rebate (new
regime: up to ₹12 lakh with marginal relief, not on capital gains; old regime: up to ₹5 lakh);
surcharge with marginal relief (capped at 15% on capital gains, 25% in the new regime); 4% cess.

Not modelled: carried-forward losses, 80G, 80D for parents, agricultural income in the rate
calculation, AMT, and rounding to the nearest ₹10. Section numbers are the familiar Income-tax Act
1961 ones; the Income-tax Act 2025 renumbers them.

**ITR forms:** the forms for FY 2026-27 under the Income-tax Act 2025 are not notified yet, so the
suggestion uses the current ITR-1 to ITR-4 rules and is labelled provisional.
