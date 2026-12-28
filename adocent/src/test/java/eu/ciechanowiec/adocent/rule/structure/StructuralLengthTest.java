package eu.ciechanowiec.adocent.rule.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.StructureHeadingMessage;
import eu.ciechanowiec.adocent.rule.structure.heading.HeadingLength;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureWorkspace;
import eu.ciechanowiec.adocent.rule.structure.section.SectionBodyLength;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Structural length limits apply to real words in both languages and both accent encodings.
 */
@ParameterizedClass
@CsvSource({"ENGLISH,naïve", "POLISH,właściwości"})
class StructuralLengthTest {

    private static final String COMPOSED = "NFC";

    private static final String DECOMPOSED = "NFD";

    private static final String PART = "part.adoc";

    private static final int SECTION_CAP = 600;

    private static final int HEADING_CAP = 8;

    private final Language language;

    private final String word;

    @TempDir
    private Path root;

    StructuralLengthTest(Language language, String word) {
        this.language = language;
        this.word = word;
    }

    @ParameterizedTest
    @EnumSource(value = Normalizer.Form.class, names = {COMPOSED, DECOMPOSED})
    void acceptsASectionExactlyAtTheDefaultLimit(Normalizer.Form form) {
        assertEquals(
            List.of(),
            this.workspace().messages(section(this.words(SECTION_CAP, form)), SectionBodyLength::new)
        );
    }

    @ParameterizedTest
    @EnumSource(value = Normalizer.Form.class, names = {COMPOSED, DECOMPOSED})
    void reportsASectionOneWordAboveTheDefaultLimit(Normalizer.Form form) {
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(
                    StructureHeadingMessage.LONG_SECTION_BODY, this.language, SECTION_CAP + 1, SECTION_CAP
                )
            ),
            this.workspace().messages(section(this.words(SECTION_CAP + 1, form)), SectionBodyLength::new)
        );
    }

    @ParameterizedTest
    @EnumSource(value = Normalizer.Form.class, names = {COMPOSED, DECOMPOSED})
    void acceptsAHeadingExactlyAtTheDefaultLimit(Normalizer.Form form) {
        assertEquals(
            List.of(), this.workspace().messages("= Test\n\n== " + this.words(HEADING_CAP, form), HeadingLength::new)
        );
    }

    @ParameterizedTest
    @EnumSource(value = Normalizer.Form.class, names = {COMPOSED, DECOMPOSED})
    void reportsAHeadingOneWordAboveTheDefaultLimit(Normalizer.Form form) {
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(
                    StructureHeadingMessage.LONG_HEADING, this.language, HEADING_CAP + 1, HEADING_CAP
                )
            ),
            this.workspace().messages("= Test\n\n== " + this.words(HEADING_CAP + 1, form), HeadingLength::new)
        );
    }

    @ParameterizedTest
    @EnumSource(value = Normalizer.Form.class, names = {COMPOSED, DECOMPOSED})
    void retainsConfiguredLimitsForBothRules(Normalizer.Form form) {
        String settings = """
            rules:
              Structure.HeadingLength:
                maxWords: 2
              Structure.SectionBodyLength:
                maxWords: 2
            """;
        String words = this.words(3, form);
        assertEquals(
            List.of(WordingCatalog.carried().formatted(StructureHeadingMessage.LONG_HEADING, this.language, 3, 2)),
            this.workspace().messages(settings, "= Test\n\n== " + words, HeadingLength::new)
        );
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(StructureHeadingMessage.LONG_SECTION_BODY, this.language, 3, 2)
            ),
            this.workspace().messages(settings, section(words), SectionBodyLength::new)
        );
    }

    @ParameterizedTest
    @EnumSource(value = Normalizer.Form.class, names = {COMPOSED, DECOMPOSED})
    void excludesCodeTablesFootnotesAndCommentsFromSectionWords(Normalizer.Form form) {
        String displayed = this.words(SECTION_CAP + 1, form);
        String body = this.words(SECTION_CAP, form) + "footnote:[" + displayed + "].\n\n"
            + "----\n" + displayed + "\n----\n\n"
            + "|===\n|" + displayed + "\n|===\n\n"
            + "`" + displayed + "`\n\n// " + displayed;
        assertEquals(List.of(), this.workspace().messages(section(body), SectionBodyLength::new));
    }

    @ParameterizedTest
    @EnumSource(value = Normalizer.Form.class, names = {COMPOSED, DECOMPOSED})
    void excludesCodeAndAnchorsFromHeadingWords(Normalizer.Form form) {
        String heading = this.words(HEADING_CAP, form) + " `" + this.words(HEADING_CAP + 1, form) + "` [[alias]]";
        assertEquals(List.of(), this.workspace().messages("= Test\n\n== " + heading, HeadingLength::new));
    }

    @ParameterizedTest
    @EnumSource(value = Normalizer.Form.class, names = {COMPOSED, DECOMPOSED})
    void excludesATypedLabelFromHeadingWords(Normalizer.Form form) {
        for (String label : List.of("IV. ", "a) ", "(b) ", "2.1. ")) {
            assertEquals(
                List.of(),
                this.workspace().messages("= Test\n\n== " + label + this.words(HEADING_CAP, form), HeadingLength::new)
            );
        }
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(
                    StructureHeadingMessage.LONG_HEADING, this.language, HEADING_CAP + 1, HEADING_CAP
                )
            ),
            this.workspace().messages("= Test\n\n== IV. " + this.words(HEADING_CAP + 1, form), HeadingLength::new)
        );
    }

    @ParameterizedTest
    @EnumSource(value = Normalizer.Form.class, names = {COMPOSED, DECOMPOSED})
    void countsEachSubsectionBodySeparately(Normalizer.Form form) {
        String body = this.words(SECTION_CAP, form);
        String document = section(body) + "\n\n=== Child\n\n" + body;
        assertEquals(List.of(), this.workspace().messages(document, SectionBodyLength::new));
    }

    /*
     * The lines of the included file move the section to another place in the expanded sources than the one
     * its lines have in the file.
     */
    @SneakyThrows
    @Test
    void countsTheWordsOfASectionWrittenBelowAnInclude() {
        Files.writeString(this.root.resolve(PART), (this.word + "\n\n").repeat(9));
        assertEquals(List.of(this.tooLong()), this.belowAnInclude());
    }

    @Test
    void countsTheWordsOfASectionWrittenBelowAnIncludeOfAMissingFile() {
        assertEquals(List.of(this.tooLong()), this.belowAnInclude());
    }

    private List<String> belowAnInclude() {
        String document = "= Test\n\ninclude::" + PART + "[]\n\n== Section\n\n"
            + this.words(SECTION_CAP + 1, Normalizer.Form.NFC);
        return this.workspace().messages(document, SectionBodyLength::new);
    }

    private String tooLong() {
        return WordingCatalog.carried().formatted(
            StructureHeadingMessage.LONG_SECTION_BODY, this.language, SECTION_CAP + 1, SECTION_CAP
        );
    }

    private String words(int count, Normalizer.Form form) {
        return (Normalizer.normalize(this.word, form) + " ").repeat(count).strip();
    }

    private StructureWorkspace workspace() {
        return new StructureWorkspace(this.root, this.language);
    }

    private static String section(String body) {
        return "= Test\n\n== Section\n\n" + body;
    }
}
