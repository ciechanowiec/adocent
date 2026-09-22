package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class TemporalCommandTest {

    private static final String INCLUDED = "bibliography/entry.adoc";

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void changesTheDefaultVerdictForAuthoredClockAndSourceDateMutations(String language, @TempDir Path root) {
        CommandRun run = ArchiveIdentityCommandTest.prepared(root, language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        String previous = wording(language, "The note describes the gate.", "Ten opis dotyczy bramy.");
        String sentence = "pl".equals(language) ? "Muzeum otwiera się o 17:00 +00:00."
            : "The museum opens at 17:00 +00:00.";
        String heading = wording(language, "== About the Document", "== Opis dokumentu");
        String month = wording(language, "August 2028", "sierpień 2028");
        String control = original.replace(previous, sentence).replace(
            "Type:: Report", "Type:: Report\nDate:: " + month
        );
        run.configured("document:\n  about: |-\n" + (heading + "\n\n" + sentence).indent(4) + "rules: {}\n");
        Files.writeString(input, control);
        assertEquals(List.of(), CitationFormCommandTest.findings(run, language));
        String changedSentence = sentence.replace(" +00:00", "");
        run.configured("document:\n  about: |-\n" + (heading + "\n\n" + changedSentence).indent(4) + "rules: {}\n");
        assertMutation(
            run, language, new Mutation(
                control.replace(sentence, changedSentence),
                "Convention.TimeZone", wording(language, "at 17:00", "o 17:00")
            )
        );
        run.configured("document:\n  about: |-\n" + (heading + "\n\n" + sentence).indent(4) + "rules: {}\n");
        assertMutation(
            run, language, new Mutation(
                control.replace(month, "2028-08"),
                "Source.FieldSchema", "Date::"
            )
        );
        Files.writeString(input, control);
        assertEquals(List.of(), CitationFormCommandTest.findings(run, language));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void changesTheDefaultVerdictForExplicitDurationMutations(String language, @TempDir Path root) {
        CommandRun run = ArchiveIdentityCommandTest.prepared(root, language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        String previous = wording(language, "The note describes the gate.", "Ten opis dotyczy bramy.");
        String sentence = wording(language, "The recording lasted 30 seconds.", "Nagranie trwało 30 sekund.");
        String heading = wording(language, "== About the Document", "== Opis dokumentu");
        String control = original.replace(previous, sentence);
        run.configured("document:\n  about: |-\n" + (heading + "\n\n" + sentence).indent(4) + "rules: {}\n");
        Files.writeString(input, control);
        assertEquals(List.of(), CitationFormCommandTest.findings(run, language));
        String changed = sentence.replace(wording(language, " seconds", " sekund"), "");
        run.configured("document:\n  about: |-\n" + (heading + "\n\n" + changed).indent(4) + "rules: {}\n");
        assertMutation(
            run, language, new Mutation(
                control.replace(sentence, changed), "Convention.Duration", wording(language, "lasted 30", "trwało 30")
            )
        );
    }

    @SneakyThrows
    private static void assertMutation(CommandRun run, String language, Mutation mutation) {
        Files.writeString(run.workingDirectory().resolve(INCLUDED), mutation.text());
        List<JsonNode> found = CitationFormCommandTest.findings(run, language);
        assertEquals(List.of(mutation.rule()), found.stream().map(finding -> finding.get("rule").asString()).toList());
        JsonNode finding = found.getFirst();
        assertEquals(INCLUDED, finding.get("path").asString());
        assertEquals(
            mutation.text().lines().takeWhile(line -> !line.contains(mutation.token())).count() + 1,
            finding.get("line").asLong()
        );
        String line = mutation.text().lines().filter(value -> value.contains(mutation.token())).findFirst()
            .orElseThrow();
        assertEquals(line.indexOf(mutation.token()) + 1, finding.get("column").asInt());
    }

    private static String wording(String language, String english, String polish) {
        return "pl".equals(language) ? polish : english;
    }

    private record Mutation(String text, String rule, String token) {
    }
}
