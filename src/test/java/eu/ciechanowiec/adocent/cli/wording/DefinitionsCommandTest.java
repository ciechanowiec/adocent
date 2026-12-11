package eu.ciechanowiec.adocent.cli.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class DefinitionsCommandTest {

    private static final String ENGLISH = """
        == About the Document

        . A project's [[budget]]_Approved Budget_ is the spending limit authorized by its board.
        . A [[deposit]]_rental deposit_ is a sum held as security for the tenant's obligations.

        === Checks

        . The team checks the xref:#budget[Approved Budget].
        . The defined term xref:#deposit[rental deposit] names the security.

        === Records

        . The clerk keeps the report.
        . The clerk checks the date.
        """;

    private static final String POLISH = """
        == Opis dokumentu

        . [[limit-dnia]]_Limit Dnia_ to kwota przyjęta przez radę.
        . W umowie [[kaucja]]_kaucja_ jest kwotą wpłacaną jako zabezpieczenie.

        === Kontrola

        . Zespół sprawdza xref:#limit-dnia[Limit Dnia].
        . Zdefiniowany termin xref:#kaucja[kaucja] oznacza zabezpieczenie.

        === Dokumenty

        . Strażnik zamyka drzwi.
        . Strażnik otwiera bramę.
        """;

    private static final String INCLUDED = "bibliography/entry.adoc";

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void changesOnlyTheEstablishedDefinitionUseAndRestoresTheDefaultVerdict(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        String original = Files.readString(root.resolve(INCLUDED));
        boolean english = "en".equals(language);
        String body = selected(english, ENGLISH, POLISH);
        changed(run, original, language, body);
        assertRules(run, language, List.of());
        if (!english) {
            changed(run, original, language, body.replace("=== Kontrola", "=== _Sposoby odbioru_"));
            assertRules(run, language, List.of());
            changed(run, original, language, body.replace("_kaucja_", "_kaucjaa_"));
            assertRules(run, language, List.of("LanguageTool.MORFOLOGIK_RULE_PL_PL"));
        }
        String name = selected(english, "Approved Budget", "Limit Dnia");
        changed(
            run, original, language, body.replace("[" + name + "]", "[" + name.toLowerCase(Locale.ROOT) + "]")
        );
        assertRules(run, language, List.of("Markup.DefinitionUse"));
        String first = selected(english, "xref:#deposit[rental deposit]", "xref:#kaucja[kaucja]");
        String plain = selected(english, "rental deposit", "kaucja");
        changed(run, original, language, body.replace(first, plain));
        assertRules(run, language, List.of("Markup.DefinitionUse"));
        String wrong = selected(english, "xref:#budget[rental deposit]", "xref:#limit-dnia[kaucja]");
        changed(run, original, language, body.replace(first, wrong));
        assertRules(run, language, List.of("Markup.DefinitionUse"));
        changed(run, original, language, body);
        assertRules(run, language, List.of());
    }

    private static String selected(boolean english, String first, String second) {
        return english ? first : second;
    }

    private static void assertRules(CommandRun run, String language, List<String> rules) {
        List<JsonNode> found = LintAnswer.findings(run, language);
        assertEquals(rules, found.stream().map(finding -> finding.get("rule").asString()).toList(), found.toString());
    }

    @SneakyThrows
    private static void changed(CommandRun run, String original, String language, String body) {
        String old = "pl".equals(language) ? "== Opis dokumentu\n\nTen opis dotyczy bramy."
            : "== About the Document\n\nThe note describes the gate.";
        Files.writeString(run.workingDirectory().resolve(INCLUDED), original.replace(old, body.stripTrailing()));
        run.configured("document:\n  about: |-\n" + body.indent(4) + "rules: {}\n");
    }
}
