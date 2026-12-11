package eu.ciechanowiec.adocent.cli.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Default command controls connect native list, table, header and continuation ownership.
 */
class ListsProseCommandTest {

    private static final String ENGLISH
        = """
            == About the Document

            [quote]
            ____
            _The Colour Manual_ uses colour.
            ____

            . *Scope*
            +
            The clerk collects the forms. The guard locks the door. The courier brings the parcel.
            +
            .. The guard opens the gate.
            .. The clerk opens the door.
            . The office keeps the forms.

            [cols="a,a",options="header"]
            |===
            |Delivery |Receipt
            a|The parcel includes:

            . paper,
            . pens.
            a|The parcel includes:

            . cards,
            . forms.
            |===""";

    private static final String POLISH = """
        == Opis dokumentu

        [quote]
        ____
        _The Colour Manual_ uses colour.
        ____

        . *Zakres*
        +
        Urzędnik zbiera formularze. Strażnik zamyka drzwi. Kurier przynosi paczkę. Urząd przechowuje formularze.
        +
        .. Strażnik otwiera bramę.
        .. Urzędnik otwiera drzwi.
        . Urząd przechowuje formularze.

        [cols="a,a",options="header"]
        |===
        |Dostawa |Odbiór
        a|Przesyłka zawiera:

        . papier,
        . długopisy.
        a|Przesyłka zawiera:

        . karty,
        . formularze.
        |===""";

    private static final String INCLUDED = "bibliography/entry.adoc";

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void changesTheDefaultVerdictOnlyAtTheMutatedOwner(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        String original = Files.readString(root.resolve(INCLUDED));
        String body = body(language);
        changed(run, original, language, body);
        assertRules(run, language, List.of());
        changed(run, original, language, body.replace("pl".equals(language) ? ". karty,\n" : ". cards,\n", ""));
        assertRules(run, language, List.of("Structure.LoneListItem"));
        changed(run, original, language, body.replace("pl".equals(language) ? "|Odbiór" : "|Receipt", "|"));
        assertRules(run, language, List.of("Structure.TableHeaders"));
        changed(
            run, original, language, body.replace(
                "pl".equals(language) ? "*Zakres*" : "*Scope*",
                "pl".equals(language) ? "*zakres*" : "*scope*"
            )
        );
        assertRules(run, language, List.of("Markup.ParagraphHeaderCase"));
        changed(run, original, language, body.replace("\n+\n..", "\n\n.."));
        assertRules(run, language, List.of("Structure.ContinuationContent"));
        changed(run, original, language, body);
        assertRules(run, language, List.of());
    }

    private static void assertRules(CommandRun run, String language, List<String> rules) {
        assertEquals(
            rules, LintAnswer.findings(run, language).stream()
                .map(finding -> finding.get("rule").asString()).toList()
        );
    }

    private static String body(String language) {
        return "pl".equals(language) ? POLISH : ENGLISH;
    }

    @SneakyThrows
    private static void changed(CommandRun run, String original, String language, String body) {
        String old = "pl".equals(language) ? "== Opis dokumentu\n\nTen opis dotyczy bramy."
            : "== About the Document\n\nThe note describes the gate.";
        Files.writeString(run.workingDirectory().resolve(INCLUDED), original.replace(old, body));
        run.configured("document:\n  about: |-\n" + body.indent(4) + "rules: {}\n");
    }
}
