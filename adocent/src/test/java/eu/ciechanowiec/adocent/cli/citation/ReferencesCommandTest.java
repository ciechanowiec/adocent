package eu.ciechanowiec.adocent.cli.citation;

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

class ReferencesCommandTest {

    private static final String ENGLISH = """
        == About the Document

        . [[form-list]]The list holds the forms.
        . The clerk follows the section xref:#delivery[Delivery,role="jump\\]tag"].

        [[delivery]]
        === Delivery

        . The clerk checks the xref:#form-list[form list].
        . The clerk keeps the forms.

        === Receipt

        . The guard opens the gate.
        . The guard opens the door.
        """;

    private static final String POLISH = """
        == Opis dokumentu

        . [[lista-kart]]Lista zawiera karty.
        . Zasady podaje sekcja xref:#dostawa[Dostawa,role="jump\\]tag"].

        [[dostawa]]
        === Dostawa

        . Strażnik sprawdza xref:#lista-kart[listę kart].
        . Strażnik zamyka drzwi.

        === Odbiór

        . Strażnik otwiera bramę.
        . Strażnik otwiera drzwi.
        """;

    private static final String INCLUDED = "bibliography/entry.adoc";

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void changesTheDefaultVerdictAtReferenceOwnersAndRestoresIt(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        String original = Files.readString(root.resolve(INCLUDED));
        String body = selected(language, ENGLISH, POLISH);
        String section = selected(language, "delivery", "dostawa");
        changed(run, original, language, body);
        assertRules(run, language, List.of());
        changed(run, original, language, body.replace("[[" + section + "]]\n", "[[" + section + "]]\n\n"));
        assertRules(run, language, List.of("Markup.AnchorFormat"));
        String identifier = selected(language, "form-list", "lista-kart");
        changed(run, original, language, body.replace("xref:#" + identifier, "xref:#" + section));
        assertRules(run, language, List.of("Markup.SelfReference"));
        String text = selected(language, "form list", "listę kart");
        changed(
            run, original, language, body.replace(
                "xref:#" + identifier + "[" + text + "]",
                "xref:#" + identifier + "[&#32;]"
            )
        );
        assertRules(run, language, List.of("Markup.AnchorReferenceText"));
        changed(
            run, original, language, body.replace(
                "xref:#" + identifier + "[" + text + "]",
                "xref:#" + identifier + "[" + selected(language, "above", "powyżej") + "]"
            )
        );
        assertRules(run, language, List.of("Markup.ReferenceLocality"));
        changed(run, original, language, body.replace(selected(language, "section xref:", "sekcja xref:"), "xref:"));
        assertRules(run, language, List.of("Markup.SectionReferenceQualifier"));
        changed(run, original, language, body);
        assertRules(run, language, List.of());
    }

    private static String selected(String language, String english, String polish) {
        return "pl".equals(language) ? polish : english;
    }

    private static void assertRules(CommandRun run, String language, List<String> rules) {
        assertEquals(
            rules, LintAnswer.findings(run, language).stream()
                .map(finding -> finding.get("rule").asString()).toList()
        );
    }

    @SneakyThrows
    private static void changed(CommandRun run, String original, String language, String body) {
        String old = "pl".equals(language) ? "== Opis dokumentu\n\nTen opis dotyczy bramy."
            : "== About the Document\n\nThe note describes the gate.";
        Files.writeString(run.workingDirectory().resolve(INCLUDED), original.replace(old, body.stripTrailing()));
        run.configured("document:\n  about: |-\n" + body.indent(4) + "rules: {}\n");
    }
}
