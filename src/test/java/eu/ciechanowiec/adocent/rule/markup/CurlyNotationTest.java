package eu.ciechanowiec.adocent.rule.markup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
import java.util.regex.Pattern;
import lombok.SneakyThrows;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * AsciiDoc curly-quote notation uses matching English and Polish scenarios and native source contexts.
 */
class CurlyNotationTest {

    private static final Vocabulary EMPTY = new Vocabulary(Set.of());

    private static final Pattern CURLY = Pattern.compile("&#82(?:16|17|20|21);");

    private static final String NOTATION = "AsciiDoc curly quotation mark";

    private static final String OPENING = "AsciiDoc curly quotation mark '\"`' where the straight mark this "
        + "document writes every quotation with is due";

    private static final String CLOSING = "AsciiDoc curly quotation mark '`\"' where the straight mark this "
        + "document writes every quotation with is due";

    private static final String APOSTROPHE = "AsciiDoc curly apostrophe '`'' where the straight apostrophe "
        + "this document writes every apostrophe with is due";

    private static final List<String> CONTEXTS = List.of(
        "%s", "== %s", ". %s", "* %s", "Term:: %s", ".%s\nParagraph.", "|===\n|%s\n|===",
        "Text.footnote:[%s]", "*%s*", "_%s_", "--\n%s\n--", "[NOTE]\n====\n%s\n===="
    );

    private static final String SOURCES = """

        [[sources]]
        == Sources

        . [[record,Record]]_Record_
        [horizontal.source-fields]
        Type:: Report
        Title:: Exact "`Lease`" Title
        Status:: final
        Not archived:: paper copy
        """;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', quoteCharacter = '~', textBlock = """
            The "`lease`" applies.|Ta "`dzierżawa`" obowiązuje.|2
            The '`loan`' applies.|Ta '`pożyczka`' obowiązuje.|2
            The patients`' views count.|Pomysły Kennedy`'ego są znane.|1
            The '`tenants`' union and the owners`' and patients`' unions.|'`Związek`' Kennedy`'ego i Nowaka`'ego.|4
            The "`lease`" and the '`loan`' apply.|"`Dzierżawa`" i '`pożyczka`' obowiązują.|4
            The "lease" and the 'loan' apply.|"Dzierżawa" i 'pożyczka' obowiązują.|0
            Escaped \\"`lease`" prints.|Ukośnik \\"`dzierżawa`" drukuje.|0
            Set `"1.0"` or `"true"` here.|Ustaw `"1.0"` lub `"true"` tutaj.|0
            Write +"`lease`"+ here.|Napisz +"`dzierżawa`"+ tutaj.|0
            The `'o:'` format.|Format `'o:'` wykresu.|0
            """
    )
    void agreesWithThePinnedRendererAtEnglishAndPolishBoundaries(
        String english, String polish, int marks, @TempDir Path root
    ) {
        for (Language language : Language.values()) {
            String source = language == Language.POLISH ? polish : english;
            assertEquals(marks > 0, CURLY.matcher(rendered(source)).find(), source);
            assertEquals(marks, checked(root, language, source, EMPTY).size(), source);
        }
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void reportsEachMarkAcrossItsTwoCharactersWithTheStraightReplacement(Language language, @TempDir Path root) {
        String written = language == Language.POLISH
            ? "Ta \"`dzierżawa`\" i '`pożyczka`' Kennedy`'ego."
            : "The \"`lease`\" and '`loan`' of patients`' views.";
        List<Finding> found = checked(root, language, written, EMPTY);
        List<Integer> columns = List.of(
            written.indexOf("\"`") + 1, written.indexOf("`\"") + 1, written.indexOf("'`") + 1,
            written.indexOf("`'") + 1, written.lastIndexOf("`'") + 1
        );
        assertEquals(columns, found.stream().map(finding -> finding.span().startColumn()).sorted().toList());
        found.forEach(finding -> assertEquals(finding.span().startColumn() + 1, finding.span().endColumn()));
        assertEquals(
            List.of(
                OPENING, CLOSING, "AsciiDoc curly quotation mark ''`' where the straight mark this "
                    + "document writes every quotation with is due", "AsciiDoc curly quotation mark '`'' where the "
                        + "straight mark this document writes every quotation with is due", APOSTROPHE
            ),
            found.stream().sorted((first, second) -> first.span().startColumn() - second.span().startColumn())
                .map(Finding::message).toList()
        );
        assertEquals(
            List.of(Optional.of("\""), Optional.of("\""), Optional.of("'"), Optional.of("'"), Optional.of("'")),
            found.stream().sorted((first, second) -> first.span().startColumn() - second.span().startColumn())
                .map(Finding::replacement).toList()
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void reportsBothMarksInEveryAuthoredContext(Language language, @TempDir Path root) {
        String quotation = quotation(language);
        for (String context : CONTEXTS) {
            String body = context.formatted(quotation);
            List<Finding> found = checked(root, language, body, EMPTY);
            assertEquals(List.of(OPENING, CLOSING), found.stream().map(Finding::message).toList(), body);
            String before = body.substring(0, body.indexOf("\"`"));
            assertEquals(
                before.chars().filter(character -> character == '\n').count() + 3, found.getFirst().span().startLine()
            );
            assertEquals(before.length() - before.lastIndexOf('\n'), found.getFirst().span().startColumn(), body);
        }
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void leavesCodeLiteralsQuoteBlocksAndMarkedLanguagesAlone(Language language, @TempDir Path root) {
        String quotation = quotation(language);
        for (
            String context : List.of(
                "`%s`", "+%s+", "++%s++", "pass:[%s]", "[.lang-la]#%s#", "[source,text]\n----\n%s\n----",
                "....\n%s\n....", "++++\n%s\n++++", "[quote]\n____\n%s\n____", "// %s", "////\n%s\n////",
                ":note: %s\n\nText.", "[quote, %s]\n____\nText.\n____", "[.lang-la]\n%s"
            )
        ) {
            assertEquals(List.of(), checked(root, language, context.formatted(quotation), EMPTY), context);
        }
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void requiresBothQuoteCharactersOfAQuotationToBeShown(Language language, @TempDir Path root) {
        String body = language == Language.POLISH
            ? "Zobacz https://example.com/a\"`b`\"[warunki \"`dzierżawy`\"^] tutaj."
            : "See https://example.com/a\"`b`\"[the \"`lease`\" terms^] here.";
        List<Finding> found = checked(root, language, body, EMPTY);
        assertEquals(List.of(OPENING, CLOSING), found.stream().map(Finding::message).toList());
        assertEquals(
            body.indexOf("[") + body.substring(body.indexOf("[")).indexOf("\"`") + 1, found.getFirst().span()
                .startColumn()
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void reportsTheMarksAroundProtectedWordsButNotTheNotationInsideThem(Language language, @TempDir Path root) {
        String body = language == Language.POLISH
            ? "____\nZwiązek Kennedy`'ego ustala zasady.\n____\n\nPodręcznik nazywa to \"`Kennedy`'ego`\" wprost."
            : "____\nThe tenants`' union keeps the rules.\n____\n\nThe handbook says \"`tenants`' union`\" plainly.";
        assertEquals(
            List.of(OPENING, CLOSING), checked(root, language, body, EMPTY).stream().map(Finding::message).toList()
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void preservesDeclaredTitlesAndNamesWithoutHidingLaterMarks(Language language, @TempDir Path root) {
        assertEquals(List.of(), checked(root, language, "Exact \"`Lease`\" Title." + SOURCES, EMPTY));
        String name = quotation(language);
        String other = language == Language.POLISH ? "a \"`pożyczka`\" nie" : "and the \"`loan`\" does not";
        List<Finding> found = checked(root, language, name + ", " + other + ".", new Vocabulary(Set.of(name)));
        assertEquals(List.of(OPENING, CLOSING), found.stream().map(Finding::message).toList());
        assertEquals(name.length() + 2 + other.indexOf("\"`") + 1, found.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void readsLocatedAndUnlocatedSourceDescriptions(Language language, @TempDir Path root) {
        String quotation = quotation(language);
        for (
            String field : List.of(
                "Status:: " + quotation, "Status::\n" + quotation,
                "ifdef::backend-html5[]\nStatus:: " + quotation + "\nendif::[]"
            )
        ) {
            List<Finding> found = checked(root, language, SOURCES.replace("Status:: final", field), EMPTY);
            assertEquals(2, found.size(), field);
            assertTrue(found.stream().allMatch(finding -> finding.message().contains(NOTATION)), field);
            assertEquals(
                List.of(), checked(
                    root, language, SOURCES.replace("Status:: final", field), new Vocabulary(Set.of(quotation))
                )
            );
        }
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void reportsAnApostropheAfterASpanDelimiterAsTheRecordedLimitation(Language language, @TempDir Path root) {
        String body = language == Language.POLISH ? "Usługa [.abbr]#PIP#`'u jest bezpłatna."
            : "The [.abbr]#Acas#`'s service is free.";
        assertTrue(rendered(body).contains("&#8217;"), body);
        assertEquals(List.of(), checked(root, language, body, EMPTY));
    }

    private static String quotation(Language language) {
        return language == Language.POLISH ? "Ta \"`dzierżawa`\" obowiązuje" : "The \"`lease`\" applies";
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
        return new NoCurlyQuotes(names).findings(document);
    }
}
