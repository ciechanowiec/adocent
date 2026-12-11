package eu.ciechanowiec.adocent.cli.wording;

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
import tools.jackson.databind.JsonNode;

class AcronymCommandTest {

    private static final String INCLUDED = "bibliography/entry.adoc";

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void requiresAnIntroductionBeforeTheSameLineUse(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        String previous = wording(language, "The note describes the gate.", "Ten opis dotyczy bramy.");
        String sentence = wording(
            language, "The report describes gross national income (GNI).",
            "Raport opisuje produkt krajowy brutto (PKB)."
        );
        String heading = wording(language, "== About the Document", "== Opis dokumentu");
        String control = original.replace(previous, sentence);
        configure(run, heading, sentence);
        Files.writeString(input, control);
        assertEquals(List.of(), LintAnswer.findings(run, language));
        String changed = wording(language, "GNI rose. ", "PKB wzrósł. ") + sentence;
        configure(run, heading, changed);
        Files.writeString(input, original.replace(previous, changed));
        List<JsonNode> findings = LintAnswer.findings(run, language);
        assertEquals(
            List.of("Terminology.Acronyms"), findings.stream().map(finding -> finding.get("rule").asString()).toList()
        );
        assertEquals(INCLUDED, findings.getFirst().get("path").asString());
        assertEquals(1, findings.getFirst().get("column").asInt());
        configure(run, heading, sentence);
        Files.writeString(input, control);
        assertEquals(List.of(), LintAnswer.findings(run, language));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void acceptsUtcWithoutAnIntroduction(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        String previous = wording(language, "The note describes the gate.", "Ten opis dotyczy bramy.");
        String sentence = wording(language, "The museum opens at 17:00 UTC.", "Muzeum otwiera się o 17:00 UTC.");
        configure(run, wording(language, "== About the Document", "== Opis dokumentu"), sentence);
        Files.writeString(input, original.replace(previous, sentence));
        assertEquals(List.of(), LintAnswer.findings(run, language));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void resetsAtTheNativeTopLevelBoundary(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        String about = wording(language, "== About the Document", "== Opis dokumentu");
        String introduction = wording(
            language, "The report describes gross national income (GNI).",
            "Raport opisuje produkt krajowy brutto (PKB)."
        );
        String repeated = wording(
            language, "Gross national income (GNI) rose.",
            "Produkt krajowy brutto (PKB) wzrósł."
        );
        String use = wording(language, "GNI rose.", "PKB wzrósł.");
        String body = "[[measure]]\n== " + wording(language, "Measure", "Miara") + "\n\n" + introduction
            + "\n\n[[growth]]\n== " + wording(language, "Growth", "Wzrost") + "\n\n" + repeated + "\n\n";
        Files.writeString(input, original.replace(about, body + about));
        assertEquals(List.of(), LintAnswer.findings(run, language));
        Files.writeString(input, original.replace(about, body.replace(repeated, use) + about));
        List<JsonNode> findings = LintAnswer.findings(run, language);
        assertEquals(
            List.of("Terminology.Acronyms"),
            findings.stream().map(finding -> finding.get("rule").asString()).toList()
        );
        assertEquals(INCLUDED, findings.getFirst().get("path").asString());
        assertEquals(1, findings.getFirst().get("column").asInt());
        int expanded = 1 + Math.toIntExact(
            original.replace(about, body).lines().takeWhile(line -> !line.contains(introduction)).count()
        );
        assertEquals(
            wording(
                language, "'GNI' is spelled out at line %d, in another section; write 'gross national income (GNI)' "
                    + "at its first use in this section",
                "Skrótowiec 'PKB' rozwinięto w wierszu %d, w innej sekcji; przy pierwszym użyciu w tej sekcji "
                    + "napisz 'produkt krajowy brutto (PKB)'"
            ).formatted(expanded),
            findings.getFirst().get("message").asString()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void preservesTheGuidelinesFamiliarExamples(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        String previous = wording(language, "The note describes the gate.", "Ten opis dotyczy bramy.");
        String sentence = wording(language, "The report lists DNA, UTC, and PDF.", "Raport wymienia DNA, UTC i PDF.");
        configure(run, wording(language, "== About the Document", "== Opis dokumentu"), sentence);
        Files.writeString(input, original.replace(previous, sentence));
        assertEquals(List.of(), LintAnswer.findings(run, language));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void embeddedSpellingVocabularyDoesNotEstablishAnAcronymIntroduction(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        String previous = wording(language, "The note describes the gate.", "Ten opis dotyczy bramy.");
        String sentence = wording(language, "The report contains a UUID.", "Raport zawiera UUID.");
        configure(run, wording(language, "== About the Document", "== Opis dokumentu"), sentence);
        Files.writeString(input, original.replace(previous, sentence));
        List<JsonNode> findings = LintAnswer.findings(run, language).stream()
            .filter(finding -> "Terminology.Acronyms".equals(finding.get("rule").asString())).toList();
        assertEquals(1, findings.size(), findings.toString());
        assertEquals(
            wording(
                language, "'UUID' is used before the document expands it; write its full name followed by '(UUID)'",
                "Skrótowiec 'UUID' występuje przed rozwinięciem; napisz pełną nazwę, a po niej '(UUID)'"
            ), findings.getFirst().get("message").asString()
        );
    }

    private static void configure(CommandRun run, String heading, String sentence) {
        run.configured("document:\n  about: |-\n" + (heading + "\n\n" + sentence).indent(4) + "rules: {}\n");
    }

    private static String wording(String language, String english, String polish) {
        return "pl".equals(language) ? polish : english;
    }
}
