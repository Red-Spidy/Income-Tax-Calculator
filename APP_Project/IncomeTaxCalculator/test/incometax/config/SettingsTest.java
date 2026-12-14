package incometax.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Self-checking tests for reading the .env file. Run: java -cp <classes> incometax.config.SettingsTest */
public class SettingsTest {
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        Map<String, String> values = Settings.parse(List.of(
                "# a comment",
                "",
                "TAXDB_USER=root",
                "  TAXDB_URL = jdbc:mysql://localhost:3306/taxdb  ",
                "export GEMINI_MODEL=gemini-3.5-flash-lite",
                "QUOTED=\"pass word # not a comment\"",
                "SINGLE='it''s'",
                "INLINE=value # trailing comment",
                "HASH_IN_VALUE=abc#def",
                "EMPTY=",
                "not a setting line"));
        check("plain value", "root".equals(values.get("TAXDB_USER")), values.toString());
        check("spaces around key and value are trimmed",
                "jdbc:mysql://localhost:3306/taxdb".equals(values.get("TAXDB_URL")), values.toString());
        check("'export' prefix is allowed", "gemini-3.5-flash-lite".equals(values.get("GEMINI_MODEL")), values.toString());
        check("double quotes keep spaces and #", "pass word # not a comment".equals(values.get("QUOTED")), values.toString());
        check("single quotes are removed", "it''s".equals(values.get("SINGLE")), values.toString());
        check("inline comment after a space is dropped", "value".equals(values.get("INLINE")), values.toString());
        check("# without a space before it is kept", "abc#def".equals(values.get("HASH_IN_VALUE")), values.toString());
        check("empty value is empty", "".equals(values.get("EMPTY")), values.toString());
        check("comments and junk lines are skipped", values.size() == 8, values.toString());

        // The file is found in the start folder or any folder above it.
        Path root = Files.createTempDirectory("settings-test");
        Path deep = Files.createDirectories(root.resolve("APP_Project/IncomeTaxCalculator"));
        check("no .env anywhere gives null", Settings.findDotEnv(deep) == null || !Settings.findDotEnv(deep).startsWith(root), "");
        Files.writeString(root.resolve(".env"), "X=1\n");
        check("finds .env in a parent folder", root.resolve(".env").equals(Settings.findDotEnv(deep)),
                String.valueOf(Settings.findDotEnv(deep)));
        Files.writeString(deep.resolve(".env"), "X=2\n");
        check("nearest .env wins", deep.resolve(".env").equals(Settings.findDotEnv(deep)),
                String.valueOf(Settings.findDotEnv(deep)));

        System.out.println(failed == 0 ? "all settings checks passed" : failed + " settings check(s) failed");
        if (failed > 0) System.exit(1);
    }

    private static void check(String name, boolean ok, String detail) {
        if (ok) {
            System.out.println("PASS  " + name);
        } else {
            failed++;
            System.out.println("FAIL  " + name + ": " + detail);
        }
    }
}
