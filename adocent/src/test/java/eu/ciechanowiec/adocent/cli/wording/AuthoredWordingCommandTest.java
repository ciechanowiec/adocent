package eu.ciechanowiec.adocent.cli.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SourceNotation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * Default EN and PL commands retain protected wording and reject isolated authored punctuation changes.
 */
class AuthoredWordingCommandTest {

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final int ELLIPSIS = 0x2026;

    private static final String QUOTATION = "The colour (blue); 2028-08-31 " + Character.toString(ELLIPSIS);

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void preservesQuotedCharactersAndChangesOnlyAuthoredNoteOrFieldPunctuation(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        String claim = original.lines().filter(line -> line.contains("footnote:gate[")).findFirst().orElseThrow();
        String note = "pl".equals(language) ? "Zwykły przypis." : "An ordinary note.";
        String protectedQuote = "\n\n[quote]\n____\n" + QUOTATION + "\n____";
        String control = original.replace(claim, "[[gate]]" + claim + "footnote:[" + note + "]" + protectedQuote)
            .replace(
                new SourceNotation(language).fields("Type:: Report"),
                new SourceNotation(language).fields("Type:: Report\nStatus:: final, archived")
            );
        Files.writeString(input, control);
        assertEquals(List.of(), LintAnswer.findings(run, language));
        for (String punctuation : List.of(";", Character.toString(ELLIPSIS))) {
            String mutated = control.replace(note, note.replace(".", punctuation + "."));
            Files.writeString(input, mutated);
            String rule = ";".equals(punctuation) ? "Prose.Semicolons" : "Markup.NoUnicodeEllipsis";
            assertFinding(
                LintAnswer.findings(run, language), rule, mutated, "footnote:[" + note.replace(
                    ".", punctuation
                )
            );
        }
        String status = new SourceNotation(language).finalStatus();
        String field = control.replace(status + ", archived", status + "; archived");
        Files.writeString(input, field);
        assertFinding(
            LintAnswer.findings(run, language), "Prose.Semicolons", field, "Status:: " + status + ";"
        );
        Files.writeString(input, control);
        assertEquals(List.of(), LintAnswer.findings(run, language));
        assertInlineProtection(run, input, control, language);
    }

    @SneakyThrows
    private static void assertInlineProtection(CommandRun run, Path input, String control, String language) {
        String previous = "pl".equals(language) ? "Ten opis dotyczy bramy." : "The note describes the gate.";
        String heading = "pl".equals(language) ? "== Opis dokumentu" : "== About the Document";
        String sentence = ("pl".equals(language) ? "Dokument cytuje " : "The notice quotes ")
            + "\"" + QUOTATION + "\".";
        String about = heading + "\n\n" + sentence;
        run.configured("document:\n  about: |-\n" + about.indent(4) + "rules: {}\n");
        Files.writeString(input, control.replace(previous, sentence));
        assertEquals(List.of(), LintAnswer.findings(run, language));
    }

    private static void assertFinding(List<JsonNode> findings, String rule, String written, String token) {
        assertEquals(List.of(rule), findings.stream().map(finding -> finding.get("rule").asString()).toList());
        JsonNode finding = findings.getFirst();
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(
            written.lines().takeWhile(line -> !line.contains(token)).count() + 1,
            finding.get("line").asLong()
        );
        String line = written.lines().filter(value -> value.contains(token)).findFirst().orElseThrow();
        assertEquals(line.indexOf(token) + token.length(), finding.get("column").asInt());
    }
}
