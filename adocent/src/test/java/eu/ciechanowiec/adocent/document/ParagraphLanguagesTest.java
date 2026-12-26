package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.bibliography.BibliographyItems;
import eu.ciechanowiec.adocent.document.language.ParagraphLanguages;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.document.wording.AuthoredSourceFields;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Per-language readings keep native ownership, original columns and the existing wording protections.
 */
class ParagraphLanguagesTest {

    private static final Set<Integer> VERBATIM_LINES = Set.of(9, 10, 11);

    @TempDir
    private Path root;

    @Test
    void partitionsParagraphsWithoutReinterpretingInlineSpans() {
        ParsedDocument original = this.parsed(
            """
                Brama jest otwarta.

                [.lang-en]
                The label says [.lang-pl]#brama#.
                """
        );
        List<ParsedDocument> readings = new ParagraphLanguages(original).readings();
        List<Language> languages = readings.stream().map(reading -> reading.document().language()).toList();
        assertEquals(List.of(Language.POLISH, Language.ENGLISH), languages);
        String polish = new AuthorWording(readings.getFirst()).text();
        String english = new AuthorWording(readings.getLast()).text();
        assertTrue(polish.contains("Brama jest otwarta."));
        assertFalse(polish.contains("The label"));
        assertTrue(english.contains("The label says"));
        assertFalse(english.contains("brama"));
        assertFalse(english.contains("Brama jest"));
    }

    @Test
    void preservesEveryPhysicalSourceAddressAndLineWidth() {
        ParsedDocument original = this.parsed(
            "Brama jest otwarta.\n\n[.lang-en]\nThe gate is open.\n"
        );
        List<SourceLine> written = original.document().source().lines();
        for (ParsedDocument reading : new ParagraphLanguages(original).readings()) {
            List<SourceLine> projected = reading.document().source().lines();
            assertEquals(written.size(), projected.size());
            assertTrue(
                IntStream.range(0, written.size()).allMatch(
                    index -> sameAddress(written.get(index), projected.get(index))
                )
            );
        }
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    @SneakyThrows
    void retainsNativeSourceIdentitiesAndTheirLanguageWithoutExposingOrdinaryMetadata(Language language) {
        Path file = this.root.resolve("notes." + language.label() + ".adoc");
        Files.writeString(
            file, """
                = Test

                [.lang-en]
                The gate is open.

                [.lang-pl]
                Brama jest otwarta.

                [bibliography]
                == Sources

                . [[report,Report]]_Report_
                +
                [horizontal.source-fields]
                Title:: MetadataOnlyWord
                """
        );
        ProjectRepository repository = new ProjectRepository(this.root);
        ParsedDocument original = new DocumentParse(repository, repository.required(file), language).parsed();
        List<ParsedDocument> readings = new ParagraphLanguages(original).readings();
        assertEquals(2, readings.size());
        for (ParsedDocument reading : readings) {
            this.assertMetadataReading(reading, language);
        }
    }

    @Test
    void retainsTheOriginalReadingForInlineAndUnsupportedLanguages() {
        ParsedDocument original = this.parsed(
            "Etykieta: [.lang-en]#Payment Dates#.\n\n[.lang-fr]\nTexte.\n"
        );
        assertEquals(List.of(original), new ParagraphLanguages(original).readings());
        assertEquals(List.of(), new ParagraphLanguages(original).routedLines().stream().toList());
    }

    @Test
    void keepsVerbatimQuotationsProtectedInParagraphLanguageReadings() {
        ParsedDocument original = this.parsed(
            "[.lang-en]\n[quote]\n____\nThe colour is blue.\n____\n"
        );
        assertTrue(
            new ParagraphLanguages(original).readings().stream()
                .noneMatch(reading -> new AuthorWording(reading).text().contains("colour"))
        );
    }

    @Test
    void retainsTheNativeCellRoleInAnEnglishReading() {
        ParsedDocument original = this.parsed(
            "[.lang-en]\n[cols=\"1\"]\n|===\n|The gate is open.\n|===\n"
        );
        ParsedDocument english = new ParagraphLanguages(original).readings().stream()
            .filter(reading -> reading.document().language() == Language.ENGLISH)
            .findFirst().orElseThrow();
        assertFalse(english.document().body().paragraphs().isEmpty());
        assertTrue(english.document().body().paragraphs().stream().allMatch(paragraph -> paragraph.cell().isPresent()));
    }

    @Test
    void preservesCompleteFootnotesAndCodeInTheMarkedWordingView() {
        ParsedDocument original = this.parsed(
            """
                [.lang-en]
                The report is final.footnote:[The key is `a[b\\]` and the word is colouur.]
                """
        );
        ParsedDocument english = new ParagraphLanguages(original).readings().stream()
            .filter(reading -> reading.document().language() == Language.ENGLISH)
            .findFirst().orElseThrow();
        String wording = new AuthorWording(english).text();
        assertTrue(wording.contains("The report is final."));
        assertFalse(wording.contains("colouur"));
        assertFalse(wording.contains("a[b"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"----", "....", "////", "++++"})
    void preservesVerbatimExclusionsInEveryLanguageReading(String delimiter) {
        ParsedDocument original = this.parsed(
            """
                [.lang-en]
                The gate is open.

                [.lang-en]
                The report is final.

                %s
                Text.footnote:[First part; second part.]
                %s
                """.formatted(delimiter, delimiter)
        );
        List<ParsedDocument> readings = new ParagraphLanguages(original).readings();
        assertEquals(2, readings.size());
        assertTrue(
            readings.stream().allMatch(
                reading -> new AuthorWording(reading).excluded().containsAll(VERBATIM_LINES)
            )
        );
    }

    private static boolean sameAddress(SourceLine original, SourceLine projected) {
        return original.path().equals(projected.path()) && original.number() == projected.number()
            && original.text().length() == projected.text().length();
    }

    @SneakyThrows
    private ParsedDocument parsed(String body) {
        Path file = this.root.resolve("notes.pl.adoc");
        Files.writeString(file, "= Test\n\n" + body);
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(repository, repository.required(file), Language.POLISH).parsed();
    }

    private void assertMetadataReading(ParsedDocument reading, Language language) {
        assertEquals(language, reading.sourceLanguage());
        assertEquals(1, new BibliographyItems(reading).declared().size());
        assertFalse(new AuthorWording(reading).text().contains("MetadataOnlyWord"));
        assertEquals(
            language == reading.document().language() ? 1 : 0, new AuthoredSourceFields(reading).located().size()
        );
    }
}
