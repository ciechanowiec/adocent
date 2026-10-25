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

/**
 * Complete default commands prove mandatory citation fields and the single-marker source permissions.
 */
class CitationFormCommandTest {

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String ITEM = "<<record>>, line 1: \"+The gate is open.+\"";

    private static final String RULE = "Citation.FootnoteFormat";

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void checksLiveCitationFieldsInsideANativeQuotationBlock(String language, @TempDir Path root) {
        CommandRun run = ArchiveIdentityCommandTest.prepared(root, language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        String claim = original.lines().filter(line -> line.contains("footnote:gate[")).findFirst().orElseThrow();
        String control = original.replace(claim, "[quote]\n____\n" + claim + "\n____");
        Files.writeString(input, control);
        List<JsonNode> permitted = findings(run, language);
        String changed = control.replace(item(language), "<<record>>: \"+The gate is open.+\"");
        Files.writeString(input, changed);
        List<JsonNode> found = findings(run, language);
        assertEquals(List.of(), permitted, "Missing-locator outcome: " + found);
        assertEquals(List.of(RULE), found.stream().map(node -> node.get("rule").asString()).toList());
        assertEquals(INCLUDED, found.getFirst().get("path").asString());
        String line = changed.lines().filter(text -> text.contains("footnote:gate[")).findFirst().orElseThrow();
        assertEquals(
            changed.lines().takeWhile(text -> !text.equals(line)).count() + 1,
            found.getFirst().get("line").asLong()
        );
        assertEquals(line.indexOf("<<record>>") + 1, found.getFirst().get("column").asInt());
        Files.writeString(input, control);
        assertEquals(List.of(), findings(run, language));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void rejectsOneRemovedLocatorOrQuoteAndRestoresTheDefaultControl(String language, @TempDir Path root) {
        CommandRun run = ArchiveIdentityCommandTest.prepared(root, language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        assertEquals(List.of(), findings(run, language));
        SourceNotation notation = new SourceNotation(language);
        for (String replacement : List.of("<<record>>: \"+The gate is open.+\"", "<<record>>, line 1")) {
            Files.writeString(
                input, original.replace(item(language), notation.citation(replacement))
            );
            List<JsonNode> found = findings(run, language);
            assertEquals(List.of(RULE), found.stream().map(node -> node.get("rule").asString()).toList());
            JsonNode finding = found.getFirst();
            assertEquals(INCLUDED, finding.get("path").asString());
            assertEquals(
                original.lines().takeWhile(line -> !line.contains("footnote:")).count() + 1,
                finding.get("line").asLong()
            );
            assertEquals(
                original.lines().filter(line -> line.contains("footnote:")).findFirst().orElseThrow()
                    .indexOf("<<record>>") + 1, finding.get("column").asInt()
            );
            Files.writeString(input, original);
            assertEquals(List.of(), findings(run, language));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void acceptsRepeatedAndDistinctSourcesInOneMarkerButRejectsAdjacentMarkers(String language, @TempDir Path root) {
        CommandRun run = ArchiveIdentityCommandTest.prepared(root, language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        Files.writeString(
            input, original.replace(
                item(language), item(language) + "; " + item(language).replace(
                    new SourceNotation(language).line() + " 1", "the first line"
                )
            )
        );
        assertEquals(List.of(), findings(run, language));
        int beginning = original.indexOf(". [[record,");
        String entry = original.substring(beginning, original.indexOf("\n\n", beginning));
        String other = entry.replace("[[record,Record]]_Record_", "[[other,Other Record]]_Other Record_");
        String multiple = original.replace(entry, entry + "\n\n" + other)
            .replace(item(language), item(language) + "; " + item(language).replace("<<record>>", "<<other>>"));
        Files.writeString(input, multiple);
        assertEquals(List.of(), findings(run, language));
        String adjacent = original.replace(
            "footnote:gate[" + item(language) + ".]", "footnote:gate[" + item(language) + ".]\nfootnote:gate[]"
        );
        Files.writeString(input, adjacent);
        assertEquals(
            List.of("Markup.ParagraphLineBreak", RULE),
            findings(run, language).stream().map(node -> node.get("rule").asString()).toList()
        );
        Files.writeString(input, original);
        assertEquals(List.of(), findings(run, language));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void acceptsSeparateClaimFragmentsAndOrderedNamedReuse(String language, @TempDir Path root) {
        CommandRun run = ArchiveIdentityCommandTest.prepared(root, language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        String claim = original.lines().filter(line -> line.contains("footnote:gate[")).findFirst().orElseThrow();
        String opening = "pl".equals(language) ? "Brama" : "The gate";
        String fragments = opening + "footnote:first[" + item(language) + ".]" + claim.substring(opening.length());
        Files.writeString(input, original.replace(claim, fragments));
        assertEquals(List.of(), findings(run, language));
        String reused = fragments.replace("footnote:gate[" + item(language) + ".]", "footnote:first[]");
        Files.writeString(input, original.replace(claim, reused));
        assertEquals(List.of(), findings(run, language));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void acceptsAProtectedTechnicalSectionNameInTheDefaultCommand(String language, @TempDir Path root) {
        CommandRun run = ArchiveIdentityCommandTest.prepared(root, language);
        Path input = root.resolve(INCLUDED);
        String original = Files.readString(input);
        SourceNotation notation = new SourceNotation(language);
        for (String locator : List.of("section `+<<token>>+`:", "section \"One: More\":")) {
            Files.writeString(input, original.replace(notation.line() + " 1:", locator));
            assertEquals(List.of(), findings(run, language));
        }
    }

    private static String item(String language) {
        return new SourceNotation(language).citation(ITEM);
    }

    static List<JsonNode> findings(CommandRun run, String language) {
        Outcome outcome = run.perform("lint", ArchiveIdentityCommandTest.document(language), "--json");
        List<JsonNode> findings = LintCommandTest.findings(outcome.output()).valueStream()
            .toList();
        assertEquals(
            findings.isEmpty() ? ExitCode.COMPLETED : ExitCode.ERROR_FINDINGS,
            outcome.code(), outcome.output() + outcome.diagnostics()
        );
        return findings;
    }
}
