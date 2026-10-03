package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Language readings keep native ownership, original columns and the existing wording protections.
 */
class ParagraphLanguagesTest {

    @TempDir
    private Path root;

    @Test
    void partitionsParagraphsWithoutReinterpretingInlineSpans() {
        ParsedDocument original = this.parsed(
            """
                Brama jest otwarta.

                [.lang-en]
                The label says [.lang-pl]#brama#.
                """, Language.POLISH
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
            "Brama jest otwarta.\n\n[.lang-en]\nThe gate is open.\n", Language.POLISH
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

    @Test
    void retainsTheOriginalReadingForInlineAndUnsupportedLanguages() {
        ParsedDocument original = this.parsed(
            "Etykieta: [.lang-en]#Payment Dates#.\n\n[.lang-fr]\nTexte.\n", Language.POLISH
        );
        assertEquals(List.of(original), new ParagraphLanguages(original).readings());
        assertEquals(List.of(), new ParagraphLanguages(original).routedLines().stream().toList());
    }

    @Test
    void keepsVerbatimQuotationsProtectedInParagraphLanguageReadings() {
        ParsedDocument original = this.parsed(
            "[.lang-en]\n[quote]\n____\nThe colour is blue.\n____\n", Language.POLISH
        );
        assertTrue(
            new ParagraphLanguages(original).readings().stream()
                .noneMatch(reading -> new AuthorWording(reading).text().contains("colour"))
        );
    }

    @Test
    void retainsTheNativeCellRoleInAnEnglishReading() {
        ParsedDocument original = this.parsed(
            "[.lang-en]\n[cols=\"1\"]\n|===\n|The gate is open.\n|===\n", Language.POLISH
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
                """, Language.POLISH
        );
        ParsedDocument english = new ParagraphLanguages(original).readings().stream()
            .filter(reading -> reading.document().language() == Language.ENGLISH)
            .findFirst().orElseThrow();
        String wording = new AuthorWording(english).text();
        assertTrue(wording.contains("The report is final."));
        assertFalse(wording.contains("colouur"));
        assertFalse(wording.contains("a[b"));
    }

    private static boolean sameAddress(SourceLine original, SourceLine projected) {
        return original.path().equals(projected.path()) && original.number() == projected.number()
            && original.text().length() == projected.text().length();
    }

    @SneakyThrows
    private ParsedDocument parsed(String body, Language language) {
        Path file = this.root.resolve(language == Language.POLISH ? "notes.pl.adoc" : "notes.adoc");
        Files.writeString(file, "= Test\n\n" + body);
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(repository, repository.required(file), language).parsed();
    }
}
