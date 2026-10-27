package eu.ciechanowiec.adocent.rule.markup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import eu.ciechanowiec.adocent.document.AsciidoctorEngine;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.SneakyThrows;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Rendered dash notation uses matching English and Polish scenarios and native source contexts.
 */
class RenderedDashesTest {

    private static final String SPACED_DASH = " -- ";

    private static final Vocabulary EMPTY = new Vocabulary(Set.of());

    private static final List<String> CONTEXTS = List.of(
        "%s", "== %s", ". %s", "* %s", "Term:: %s", ".%s\nParagraph.",
        "|===\n|%s\n|===", "Text.footnote:[%s]", "[quote]\n____\nText.footnote:[%s]\n____",
        "*%s*", "_%s_", "--\n%s\n--", "[[place,%s]]\nParagraph."
    );

    private static final String SOURCES = """

        [[sources]]
        == Sources

        . [[record,Record]]_Record_
        [horizontal.source-fields]
        Type:: Report
        Title:: Exact -- Title
        Status:: final
        Not archived:: paper copy
        """;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            Alpha -- beta.|Już -- dziś.|true
            Alpha--beta.|Już--dziś.|true
            3--4|3--4|true
            Alpha_--_beta|Łaźń_--_żółć|true
            Alpha --\\nbeta.|Już --\\ndziś.|true
            Alpha\\n-- beta.|Już\\n-- dziś.|true
            -- Alpha.|-- Już.|true
            Alpha --|Już --|true
            Alpha\\t--\\tbeta.|Już\\t--\\tdziś.|false
            Alpha \\-- beta.|Już \\-- dziś.|false
            Alpha\\--beta.|Już\\--dziś.|false
            Alpha---beta.|Już---dziś.|false
            Alpha --beta.|Już --dziś.|false
            Alpha-- beta.|Już-- dziś.|false
            Use --help.|Użyj --help.|false
            Alpha *--* beta.|Już *--* dziś.|false
            Act.--Code|Ustawa.--Kodeks|false
            """
    )
    void agreesWithThePinnedRendererAtEnglishAndPolishBoundaries(
        String english, String polish, boolean dash, @TempDir Path root
    ) {
        for (Language language : Language.values()) {
            String source = (language == Language.POLISH ? polish : english).replace("\\n", "\n").replace("\\t", "\t");
            assertRenderedBoundary(root, language, source, dash);
        }
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void keepsTheSourceConventionWhenProseOverridesNormalReplacements(Language language, @TempDir Path root) {
        for (String substitutions : List.of("specialcharacters", "-replacements")) {
            String source = "[subs=\"" + substitutions + "\"]\n" + prose(language, SPACED_DASH);
            assertFalse(rendered(source).contains("&#8212;"));
            assertEquals(1, checked(root, language, source, EMPTY).size());
            assertEquals(List.of(), checked(root, language, "`" + prose(language, SPACED_DASH) + "`", EMPTY));
        }
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void reportsSpacedDoubleHyphensInEveryAuthoredContext(Language language, @TempDir Path root) {
        String prose = prose(language, SPACED_DASH);
        for (String context : CONTEXTS) {
            String body = context.formatted(prose);
            List<Finding> findings = checked(root, language, body, EMPTY);
            assertEquals(1, findings.size(), body);
            Finding found = findings.getFirst();
            int offset = body.startsWith("--\n") ? body.indexOf(SPACED_DASH) + 1 : body.indexOf("--");
            String before = body.substring(0, offset);
            assertEquals(before.chars().filter(character -> character == '\n').count() + 3, found.span().startLine());
            assertEquals(before.length() - before.lastIndexOf('\n'), found.span().startColumn());
            assertEquals(found.span().startColumn() + 1, found.span().endColumn());
            assertEquals(Optional.of("-"), found.replacement());
            assertEquals(List.of(), checked(root, language, body.replace(SPACED_DASH, " - "), EMPTY), body);
        }
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void reportsWordBoundariesAndPreservesTheProseBreakInItsReplacement(Language language, @TempDir Path root) {
        for (String written : List.of(joined(language), "Żółć--źródło", "one1--two2", "one_--two_")) {
            List<Finding> found = checked(root, language, written, EMPTY);
            assertEquals(1, found.size(), written);
            assertEquals(written.indexOf("--") + 1, found.getFirst().span().startColumn());
            assertEquals(Optional.of(" - "), found.getFirst().replacement());
        }
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void followsSpaceAndLineBoundariesWithoutJoiningUnrelatedSource(Language language, @TempDir Path root) {
        for (String delimiter : List.of(" --\n", "\n-- ", " --  ")) {
            String body = prose(language, delimiter);
            List<Finding> found = checked(root, language, body, EMPTY);
            assertEquals(1, found.size(), body);
            String before = body.substring(0, body.indexOf("--"));
            assertEquals(
                before.chars().filter(character -> character == '\n').count() + 3, found.getFirst().span().startLine()
            );
            assertEquals(before.length() - before.lastIndexOf('\n'), found.getFirst().span().startColumn());
        }
        assertEquals(1, checked(root, language, "-- " + prose(language, " - "), EMPTY).size());
        assertEquals(1, checked(root, language, prose(language, " - ") + " --", EMPTY).size());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void leavesFormsTheRendererDoesNotTurnIntoDashes(Language language, @TempDir Path root) {
        for (String delimiter : List.of(" - ", " --- ", "---", "\t--\t", " --\t", "\t-- ", " \\-- ", "\\--")) {
            assertEquals(List.of(), checked(root, language, prose(language, delimiter), EMPTY), delimiter);
        }
        assertLiteralForms(root, language);
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void retainsCodeQuotesAndExactTitlesButChecksUnprovedInlineQuotes(Language language, @TempDir Path root) {
        String prose = prose(language, SPACED_DASH);
        for (
            String context : List.of(
                "`%s`", "+%s+", "[.lang-la]#%s#",
                "[source,text]\n----\n%s\n----", "[quote]\n____\n%s\n____"
            )
        ) {
            assertEquals(List.of(), checked(root, language, context.formatted(prose), EMPTY), context);
        }
        String quoted = "The record says \"" + prose + "\".footnote:[<<record>>, line 1: \"+" + prose + "+\".]";
        assertEquals(List.of(), checked(root, language, quoted + SOURCES, EMPTY));
        assertEquals(List.of(), checked(root, language, "Exact -- Title." + SOURCES, EMPTY));
        assertEquals(List.of(), checked(root, language, "Text.footnote:[_Exact -- Title_, page 1.]", EMPTY));
        assertEquals(1, checked(root, language, "Text \"" + prose + "\".", EMPTY).size());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void preservesDeclaredNamesWithoutHidingLaterDashes(Language language, @TempDir Path root) {
        String name = prose(language, SPACED_DASH);
        String body = name + SPACED_DASH + name;
        List<Finding> found = checked(root, language, body, new Vocabulary(Set.of(name)));
        assertEquals(1, found.size());
        assertEquals(name.length() + 2, found.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void readsLocatedAndUnlocatedSourceDescriptions(Language language, @TempDir Path root) {
        String prose = prose(language, SPACED_DASH);
        Vocabulary vocabulary = new Vocabulary(Set.of(prose));
        for (
            String field : List.of(
                "Status:: " + prose, "Status::\n" + prose,
                "ifdef::backend-html5[]\nStatus:: " + prose + "\nendif::[]"
            )
        ) {
            assertEquals(1, checked(root, language, SOURCES.replace("Status:: final", field), EMPTY).size(), field);
            assertEquals(
                List.of(), checked(
                    root, language, SOURCES.replace("Status:: final", field), vocabulary
                )
            );
        }
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    @SneakyThrows
    void preservesIncludedFileCoordinatesAndEveryOccurrence(Language language, @TempDir Path root) {
        String body = prose(language, SPACED_DASH) + SPACED_DASH + joined(language);
        Files.writeString(root.resolve("part.adoc"), body + "\n");
        List<Finding> found = checked(root, language, "include::part.adoc[]", EMPTY);
        assertEquals(3, found.size());
        assertEquals(List.of(1), found.stream().map(finding -> finding.span().startLine()).distinct().toList());
        assertEquals(
            List.of(Path.of("part.adoc")),
            found.stream().map(finding -> finding.span().path().getFileName()).distinct().toList()
        );
    }

    private static String prose(Language language, String delimiter) {
        return language == Language.POLISH ? "Ustawa z 2000 r." + delimiter + "Kodeks spółek handlowych"
            : "Act of 2000" + delimiter + "Commercial Companies Code";
    }

    private static String joined(Language language) {
        return language == Language.POLISH ? "Przepis--ważny dla spółki" : "Provision--binding on the company";
    }

    private static String rendered(String source) {
        return new AsciidoctorEngine().converted(
            source, Options.builder().safe(SafeMode.SAFE).standalone(false).build()
        );
    }

    @SneakyThrows
    private static List<Finding> checked(Path root, Language language, String body, Vocabulary names) {
        Path input = root.resolve("notes.adoc");
        Files.writeString(input, "= Notes\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), language).parsed();
        return new NoDashes(names).findings(document);
    }

    private static void assertLiteralForms(Path root, Language language) {
        for (
            String body : List.of(
                "Use --help here.", "Use `--` here.", "word-- word.", "word --word.",
                "Text *--* text.", "Text`literal`-- text.", "r.--Kodeks", "--\nText.\n--", "----\nText -- text.\n----"
            )
        ) {
            assertEquals(List.of(), checked(root, language, body, EMPTY), body);
        }
    }

    private static void assertRenderedBoundary(Path root, Language language, String source, boolean dash) {
        assertEquals(dash, rendered(source).contains("&#8212;"), source);
        assertEquals(dash ? 1 : 0, checked(root, language, source, EMPTY).size(), source);
    }
}
