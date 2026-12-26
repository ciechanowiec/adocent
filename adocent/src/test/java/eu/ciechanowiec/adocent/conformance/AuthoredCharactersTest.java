package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.MarkupChecks;
import eu.ciechanowiec.adocent.rule.prose.ProseChecks;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AuthoredCharactersTest {

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    private static final String EXACT_TITLE = "Exact title";

    private static final String SEMICOLON = ";";

    private static final String ELLIPSIS_RULE = "NoUnicodeEllipsis";

    private static final int ELLIPSIS = 0x2026;

    private static final int SINGLE_LOW = 0x201A;

    private static final String SOURCES = """

        [[sources]]
        == Sources

        . [[record,Record]]_Record_
        [horizontal.source-fields]
        Type:: Report
        Title:: Exact title
        Status:: final
        Not archived:: paper copy
        """;

    @ParameterizedTest
    @ValueSource(
        ints = {0x2018, 0x2019, 0x201A, 0x201B, 0x201C, 0x201D, 0x201E, 0x201F, 0x00AB, 0x00BB, 0x2039, 0x203A}
    )
    void checksEveryNamedQuotationCharacterAndPreservesItsLiteralCounterpart(int point, @TempDir Path root) {
        String character = Character.toString(point);
        ParsedDocument document = document(root, "Text " + character + " here and `" + character + "`." + SOURCES);
        List<Finding> found = character("NoCurlyQuotes", NOTHING).findings(document);
        assertEquals(1, found.size());
        assertEquals(3, found.getFirst().span().startLine());
        assertEquals(6, found.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Leases, loans%s or grants.", "Dzierżawy, pożyczki%s lub granty.", "Tension%s worry."})
    void suggestsTheCommaThatALowSingleMarkAfterAWordStandsFor(String line, @TempDir Path root) {
        ParsedDocument document = document(root, line.formatted(Character.toString(SINGLE_LOW)) + SOURCES);
        List<Finding> found = character("NoCurlyQuotes", NOTHING).findings(document);
        assertEquals(1, found.size());
        assertEquals(Optional.of(","), found.getFirst().replacement());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Leases, loans%s or grants.", "Dzierżawy, pożyczki%s lub granty."})
    @SneakyThrows
    void suggestsTheCommaThatALowSingleMarkAfterAWordStandsForInAnIncludedFile(String line, @TempDir Path root) {
        Files.writeString(root.resolve("part.adoc"), line.formatted(Character.toString(SINGLE_LOW)) + "\n");
        ParsedDocument document = document(root, "The notes open here.\n\ninclude::part.adoc[]\n" + SOURCES);
        List<Finding> found = character("NoCurlyQuotes", NOTHING).findings(document);
        assertEquals(1, found.size());
        assertEquals(Path.of("part.adoc"), found.getFirst().span().path().getFileName());
        assertEquals(Optional.of(","), found.getFirst().replacement());
    }

    @ParameterizedTest
    @ValueSource(strings = {"It reads %syes' here.", "Brzmi %stak' tutaj.", "Code A%sB here.", "Loans%s"})
    void suggestsTheStraightMarkForALowSingleMarkThatNoWordAndSpaceSurround(String line, @TempDir Path root) {
        ParsedDocument document = document(root, line.formatted(Character.toString(SINGLE_LOW)) + SOURCES);
        List<Finding> found = character("NoCurlyQuotes", NOTHING).findings(document);
        assertEquals(Optional.of("'"), found.getFirst().replacement());
    }

    @ParameterizedTest
    @ValueSource(ints = {0x2010, 0x2011, 0x2013, 0x2014})
    void checksEveryNamedDashAndPreservesItsLiteralCounterpart(int point, @TempDir Path root) {
        String character = Character.toString(point);
        ParsedDocument document = document(root, "Text " + character + " here and `" + character + "`." + SOURCES);
        List<Finding> found = character("NoDashes", NOTHING).findings(document);
        assertEquals(1, found.size());
        assertEquals(6, found.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"== Text%sHere", "[[label,Text%sHere]]", "Text xref:#other[Text%sHere].",
            "[[anchor]]Text%sHere."}
    )
    void checksAuthoredHeadingsAndReferenceLabels(String context, @TempDir Path root) {
        String body = context.formatted(SEMICOLON + Character.toString(ELLIPSIS)) + SOURCES;
        ParsedDocument document = document(root, body);
        assertEquals(1, semicolons(document).size());
        assertEquals(1, character(ELLIPSIS_RULE, NOTHING).findings(document).size());
        ParsedDocument protectedDocument = document(root, "[quote]\n____\n" + body + "\n____\n");
        assertEquals(List.of(), semicolons(protectedDocument));
        assertEquals(List.of(), character(ELLIPSIS_RULE, NOTHING).findings(protectedDocument));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Text.footnote:[Text%sHere.]", "Text.footnote:[Text\n%sHere.]",
            "Text.footnote:[Use `first\nsecond` here%s.]", "Text.footnote:[Use +first\nsecond+ here%s.]"}
    )
    void checksLiveOrdinaryNotesWithinQuotationBlocksAndPreservesTheirLiterals(String note, @TempDir Path root) {
        String punctuation = SEMICOLON + Character.toString(ELLIPSIS);
        String body = "[quote]\n____\n" + note.formatted(punctuation) + "\n____" + SOURCES;
        ParsedDocument document = document(root, body);
        List<Finding> found = semicolons(document);
        assertEquals(1, found.size());
        int offset = body.indexOf(';');
        assertEquals(
            body.substring(0, offset).chars().filter(character -> character == '\n').count() + 3,
            found.getFirst().span().startLine()
        );
        assertEquals(offset - body.lastIndexOf('\n', offset), found.getFirst().span().startColumn());
        assertEquals(1, character(ELLIPSIS_RULE, NOTHING).findings(document).size());
        ParsedDocument literal = document(
            root, "[quote]\n____\n" + note.formatted("`" + punctuation + "`")
                + "\n____" + SOURCES
        );
        assertEquals(List.of(), semicolons(literal));
        assertEquals(List.of(), character(ELLIPSIS_RULE, NOTHING).findings(literal));
    }

    @Test
    void keepsALiveNoteFromSupplyingItsOwnQuotationEvidence(@TempDir Path root) {
        String phrase = "alpha; " + Character.toString(ELLIPSIS);
        String sentence = "Text.footnote:[The author says \"" + phrase + "\".]";
        String quoted = "[quote]\n____\n" + sentence + "\n____" + SOURCES;
        ParsedDocument document = document(root, quoted);
        assertEquals(1, semicolons(document).size());
        assertEquals(1, character(ELLIPSIS_RULE, NOTHING).findings(document).size());
        ParsedDocument evidenced = document(root, "[quote]\n____\n" + phrase + "\n____\n\n" + quoted);
        assertEquals(List.of(), semicolons(evidenced));
        assertEquals(List.of(), character(ELLIPSIS_RULE, NOTHING).findings(evidenced));
    }

    @Test
    void checksSourceDescriptionsAndLabelsWhilePreservingExactFields(@TempDir Path root) {
        String punctuation = SEMICOLON + Character.toString(ELLIPSIS);
        String sources = SOURCES.replace("Record", "Record" + punctuation)
            .replace("final", "final" + punctuation).replace(EXACT_TITLE, EXACT_TITLE + punctuation);
        ParsedDocument document = document(root, sources);
        assertEquals(3, semicolons(document).size());
        assertEquals(3, character(ELLIPSIS_RULE, NOTHING).findings(document).size());
        assertEquals(
            List.of(), character(ELLIPSIS_RULE, NOTHING).findings(
                document(
                    root,
                    SOURCES.replace(EXACT_TITLE, EXACT_TITLE + punctuation)
                )
            )
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Status:: final\n; archived", "ifdef::backend-html5[]\nStatus:: final; archived\nendif::[]"}
    )
    void checksRawFieldValuesAtTheirKnownOwnerWhenCharacterPositionsAreUnavailable(String field, @TempDir Path root) {
        String sources = SOURCES.replace(
            "Status:: final", field.replace(SEMICOLON, SEMICOLON + Character.toString(ELLIPSIS))
        );
        ParsedDocument document = document(root, sources);
        assertEquals(1, semicolons(document).size());
        assertEquals(1, character(ELLIPSIS_RULE, NOTHING).findings(document).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Report\nAuthor", "System output\nQuery", "Correspondence\nSubject", "Workbook\nSheets"})
    void preservesSourceOwnedNamesAndTechnicalFieldValues(String fields, @TempDir Path root) {
        String source = SOURCES.replace(
            "Type:: Report", "Type:: " + fields + ":: Raw; "
                + Character.toString(ELLIPSIS)
        );
        ParsedDocument document = document(root, source);
        assertEquals(List.of(), semicolons(document));
        assertEquals(List.of(), character(ELLIPSIS_RULE, NOTHING).findings(document));
    }

    @Test
    void preservesCitationPayloadsAndOnlyEvidencedInlineExcerpts(@TempDir Path root) {
        String quoted = "colour; " + Character.toString(ELLIPSIS);
        String body = "The record says \"" + quoted + "\".footnote:[<<record>>, section \"One: More\": \"+"
            + quoted + "+\".]\n\nThe wording says \"other; " + Character.toString(ELLIPSIS) + "\".";
        ParsedDocument document = document(root, body + SOURCES);
        assertEquals(1, semicolons(document).size());
        List<Finding> characters = character(ELLIPSIS_RULE, NOTHING).findings(document);
        assertEquals(1, characters.size());
        assertEquals(5, characters.getFirst().span().startLine());
    }

    @Test
    void preservesDeclaredNameCharactersButChecksTheSameCharacterOutsideTheName(@TempDir Path root) {
        String name = "Riverside" + Character.toString(ELLIPSIS) + " Centre";
        Vocabulary names = new Vocabulary(Set.of(name));
        ParsedDocument document = document(root, name + " opens" + Character.toString(ELLIPSIS) + ".");
        List<Finding> findings = new MarkupChecks(names).all().stream()
            .filter(check -> ELLIPSIS_RULE.equals(check.id().name()))
            .flatMap(check -> check.findings(document).stream()).toList();
        assertEquals(1, findings.size());
        assertEquals(name.length() + " opens".length() + 1, findings.getFirst().span().startColumn());
    }

    @Test
    void preservesWrappedExactTitlesWithoutMovingLaterAuthoredCharacters(@TempDir Path root) {
        String body = "Read Exact\nTitle.\n\nText; here.\n" + SOURCES.replace(EXACT_TITLE, "Exact\nTitle");
        List<Finding> found = semicolons(document(root, body));
        assertEquals(1, found.size());
        assertEquals(6, found.getFirst().span().startLine());
        assertEquals(5, found.getFirst().span().startColumn());
    }

    @Test
    void preservesCompleteNamesAndLongerTitlesWhenAShorterTitleOverlaps(@TempDir Path root) {
        String name = "Riverside" + Character.toString(ELLIPSIS) + " Centre";
        Vocabulary names = new Vocabulary(Set.of(name));
        ParsedDocument document = document(root, name + " opens.\n" + SOURCES.replace(EXACT_TITLE, "Riverside"));
        assertEquals(List.of(), character(ELLIPSIS_RULE, names).findings(document));
        String other = SOURCES.substring(SOURCES.indexOf(". [[record,"))
            .replace("[[record,Record]]", "[[other,Other]]").replace(EXACT_TITLE, name);
        ParsedDocument titles = document(root, name + " opens.\n" + SOURCES.replace(EXACT_TITLE, "Riverside") + other);
        assertEquals(List.of(), character(ELLIPSIS_RULE, NOTHING).findings(titles));
    }

    @Test
    void preservesAnExactNameInsideAnUnlocatedRawField(@TempDir Path root) {
        String name = "Riverside; Centre";
        String fields = SOURCES.replace(
            "Status:: final", "ifdef::backend-html5[]\nStatus:: final, "
                + name + "\nendif::[]"
        );
        ParsedDocument document = document(root, fields);
        List<Finding> findings = new ProseChecks(new Vocabulary(Set.of(name))).all().stream()
            .filter(check -> "Semicolons".equals(check.id().name()))
            .flatMap(check -> check.findings(document).stream()).toList();
        assertEquals(List.of(), findings);
        assertEquals(1, semicolons(document).size());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Duration:: 30 seconds; 10 minutes", "Duration:: 30 seconds\n; 10 minutes",
            "ifdef::backend-html5[]\nDuration:: 30 seconds; 10 minutes\nendif::[]"}
    )
    void retainsTypedDurationPunctuationAtLocatedAndKnownOwners(String field, @TempDir Path root) {
        String source = SOURCES.replace(
            "Type:: Report", "Type:: Recording\nMedium:: audio\n"
                + field.replace(SEMICOLON, SEMICOLON + Character.toString(ELLIPSIS))
        );
        ParsedDocument document = document(root, source);
        assertEquals(1, semicolons(document).size());
        assertEquals(1, character(ELLIPSIS_RULE, NOTHING).findings(document).size());
        ParsedDocument restored = document(root, source.replace(SEMICOLON + Character.toString(ELLIPSIS), ","));
        assertEquals(List.of(), semicolons(restored));
        assertEquals(List.of(), character(ELLIPSIS_RULE, NOTHING).findings(restored));
    }

    private static BuiltInCheck character(String name, Vocabulary vocabulary) {
        return new MarkupChecks(vocabulary).all().stream()
            .filter(rule -> name.equals(rule.id().name())).findFirst().orElseThrow();
    }

    private static List<Finding> semicolons(ParsedDocument document) {
        BuiltInCheck check = new ProseChecks(NOTHING).all().stream()
            .filter(rule -> "Semicolons".equals(rule.id().name())).findFirst().orElseThrow();
        return check.findings(document);
    }

    @SneakyThrows
    private static ParsedDocument document(Path root, String body) {
        Path input = root.resolve("notes.adoc");
        Files.writeString(input, "= Notes\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
    }
}
