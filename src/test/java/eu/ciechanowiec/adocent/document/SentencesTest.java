package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Sentence;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.CsvSource;

class SentencesTest {

    private static final String LINE = "%s%n";

    private static final AttributeText NONE = new AttributeText(Map.of());

    /* The last column of the line the English prose is written on. */
    private static final int WORDS_END = 17;

    /* The last column of the line the Polish prose is written on. */
    private static final int POLISH_END = 31;

    @Test
    void findsNoSentenceInAStretchOfWhitespaceAlone(@TempDir Path workspace) {
        DocumentSource source = new Fixtures(workspace).sources("   \nWord written.   \n");
        assertEquals(List.of(), sentencesOf(new SourceFragment(source, 1, 1, 1, 3)));
    }

    @Test
    void leavesTheWhitespaceAfterASentenceOutOfIt(@TempDir Path workspace) {
        DocumentSource source = new Fixtures(workspace).sources("   \nWord written.   \n");
        List<Sentence> found = sentencesOf(new SourceFragment(source, 2, 1, 1, WORDS_END));
        assertEquals(List.of("Word written."), found.stream().map(Sentence::text).toList());
        assertEquals(Fixtures.span("plain.adoc 2:1-2:13"), found.getFirst().span());
    }

    @Test
    void splitsPolishProseByThePolishSentenceBoundaries(@TempDir Path workspace) {
        DocumentSource source = new Fixtures(workspace).sources("Pierwsze zdanie. Drugie zdanie.\n");
        List<Sentence> found = sentencesOf(new SourceFragment(source, 1, 1, 1, POLISH_END), Language.POLISH);
        assertEquals(List.of("Pierwsze zdanie.", "Drugie zdanie."), found.stream().map(Sentence::text).toList());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            POLISH|Przepis art. 299 § 1 zd. 2 reguluje umowę.|To wyjątek.
            ENGLISH|Article 299 paragraph 1 sentence 2 governs the agreement.|This is an exception.
            POLISH|Przepis art. 4 pkt 4 ppkt b reguluje umowę.|To wyjątek.
            ENGLISH|Article 4 point 4 subsection (b) governs the agreement.|This is an exception.
            POLISH|Przepis lit. a tiret drugie reguluje umowę.|To wyjątek.
            ENGLISH|Letter (a) second indent governs the agreement.|This is an exception.
            POLISH|Przepis zd. pierwsze reguluje umowę.|To wyjątek.
            ENGLISH|The first sentence governs the agreement.|This is an exception.
            """
    )
    void keepsAUnitLabelWithItsDesignationAndTheNextSentenceSeparate(
        Language language, String first, String second, @TempDir Path workspace
    ) {
        String written = first + " " + second;
        DocumentSource source = new Fixtures(workspace).sources(written);
        List<Sentence> found = sentencesOf(new SourceFragment(source, 1, 1, 1, written.length()), language);
        assertEquals(List.of(first, second), found.stream().map(Sentence::text).toList());
        assertEquals(first.length() + 2, found.getLast().span().startColumn());
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/sentence-boundaries/splits.csv")
    void splitsAtUnicodeWordBoundariesWithOriginalColumns(
        Language language, String first, String second, @TempDir Path workspace
    ) {
        String written = first + " " + second;
        DocumentSource source = new Fixtures(workspace).sources(written);
        List<Sentence> found = sentencesOf(new SourceFragment(source, 1, 1, 1, written.length()), language);
        assertEquals(List.of(first, second), found.stream().map(Sentence::text).toList());
        assertEquals(1, found.getFirst().span().startColumn());
        assertEquals(first.length(), found.getFirst().span().endColumn());
        assertEquals(first.length() + 2, found.getLast().span().startColumn());
        assertEquals(written.length(), found.getLast().span().endColumn());
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/sentence-boundaries/splits.csv")
    void keepsAttachedFootnotesAndOriginalLinesAtUnicodeBoundaries(
        Language language, String first, String second, @TempDir Path workspace
    ) {
        String attached = first + "footnote:evidence[Source. More evidence.]";
        DocumentSource source = new Fixtures(workspace).sources(attached + "\n" + second);
        List<Sentence> found = sentencesOf(new SourceFragment(source, 1, 1, 2, second.length()), language);
        assertEquals(List.of(attached, second), found.stream().map(Sentence::text).toList());
        assertEquals(1, found.getFirst().span().startLine());
        assertEquals(1, found.getFirst().span().endLine());
        assertEquals(attached.length(), found.getFirst().span().endColumn());
        assertEquals(2, found.getLast().span().startLine());
        assertEquals(2, found.getLast().span().endLine());
        assertEquals(1, found.getLast().span().startColumn());
        assertEquals(second.length(), found.getLast().span().endColumn());
    }

    /*
     * A reference renders as one run of words, so the punctuation inside the words it shows ends no
     * sentence, while a sentence ending on the bracket that closes a link still ends there. A reader
     * sees no mark of emphasis or bold either, so a mark opening words at an abbreviation keeps the
     * abbreviation whole, and a sentence still ends before a mark that opens the next one.
     */
    @ParameterizedTest
    @CsvFileSource(resources = {"/sentence-boundaries/references.csv", "/sentence-boundaries/emphasized.csv"})
    void endsNoSentenceInsideAReferenceOrAtAnEmphasizedAbbreviation(
        Language language, String first, String second, @TempDir Path workspace
    ) {
        String written = first + " " + second;
        DocumentSource source = new Fixtures(workspace).sources(written);
        List<Sentence> found = sentencesOf(new SourceFragment(source, 1, 1, 1, written.length()), language);
        assertEquals(List.of(first, second), found.stream().map(Sentence::text).toList());
        assertEquals(first.length(), found.getFirst().span().endColumn());
        assertEquals(first.length() + 2, found.getLast().span().startColumn());
    }

    /*
     * A closing mark stays where it is written, so punctuation closing emphasized words before a
     * comma or a lowercase word ends no sentence.
     */
    @ParameterizedTest
    @CsvFileSource(resources = "/sentence-boundaries/emphasized-whole.csv")
    void continuesASentenceAfterPunctuationClosingEmphasis(
        Language language, String written, @TempDir Path workspace
    ) {
        DocumentSource source = new Fixtures(workspace).sources(written);
        assertEquals(
            List.of(written),
            sentencesOf(new SourceFragment(source, 1, 1, 1, written.length()), language).stream()
                .map(Sentence::text).toList()
        );
    }

    /*
     * The words of a link may end in a question mark followed by a space and the caret asking for a
     * new window. Ending a sentence after the question mark would leave the link unclosed in it.
     */
    @ParameterizedTest
    @CsvFileSource(resources = "/sentence-boundaries/linked.csv")
    void keepsALinkEndingInPunctuationBeforeItsCaretInOneSentence(
        Language language, String written, @TempDir Path workspace
    ) {
        DocumentSource source = new Fixtures(workspace).sources(written);
        assertEquals(
            List.of(written),
            sentencesOf(new SourceFragment(source, 1, 1, 1, written.length()), language).stream()
                .map(Sentence::text).toList()
        );
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/sentence-boundaries/abbreviations.csv")
    void preservesGenuineAndAmbiguousAbbreviationRules(
        Language language, String written, @TempDir Path workspace
    ) {
        DocumentSource source = new Fixtures(workspace).sources(written);
        assertEquals(
            List.of(written),
            sentencesOf(new SourceFragment(source, 1, 1, 1, written.length()), language).stream()
                .map(Sentence::text).toList()
        );
    }

    /*
     * The segmenter the platform offers refuses to end a sentence before a lowercase word, and a
     * sentence opening on a macro opens on one, so it read the two sentences below as one and every
     * rule measuring a sentence was handed the pair of them.
     */
    @Test
    void endsASentenceBeforeOneThatOpensOnAMacro(@TempDir Path workspace) {
        String written = "The run stops. xref:#adocent[_adocent_] checks the rule.";
        DocumentSource source = new Fixtures(workspace).sources(LINE.formatted(written));
        assertEquals(
            List.of("The run stops.", "xref:#adocent[_adocent_] checks the rule."),
            sentencesOf(new SourceFragment(source, 1, 1, 1, written.length())).stream()
                .map(Sentence::text)
                .toList()
        );
    }

    @Test
    void keepsAFullStopInsideAMonospacedSpanOutOfTheSentenceBoundaries(@TempDir Path workspace) {
        String written = "`Structure.NumberingDepth` counts nesting. The run uses `java.util.List` too.";
        DocumentSource source = new Fixtures(workspace).sources(LINE.formatted(written));
        assertEquals(
            List.of("`Structure.NumberingDepth` counts nesting.", "The run uses `java.util.List` too."),
            sentencesOf(new SourceFragment(source, 1, 1, 1, written.length())).stream()
                .map(Sentence::text)
                .toList()
        );
    }

    @Test
    void closesAOneCharacterMonospacedSpanAtItsOwnDelimiter(@TempDir Path workspace) {
        String written = "The part before `@` is compared. A display name is compared in `From` too.";
        DocumentSource source = new Fixtures(workspace).sources(LINE.formatted(written));
        assertEquals(
            List.of("The part before `@` is compared.", "A display name is compared in `From` too."),
            sentencesOf(new SourceFragment(source, 1, 1, 1, written.length())).stream()
                .map(Sentence::text)
                .toList()
        );
    }

    @Test
    void endsASentenceBeforeOneThatOpensOnAMonospacedSpan(@TempDir Path workspace) {
        String written = "The run stops. `Markup.LinkText` checks the link.";
        DocumentSource source = new Fixtures(workspace).sources(LINE.formatted(written));
        assertEquals(
            List.of("The run stops.", "`Markup.LinkText` checks the link."),
            sentencesOf(new SourceFragment(source, 1, 1, 1, written.length())).stream()
                .map(Sentence::text)
                .toList()
        );
    }

    @Test
    void endsASentenceBeforeAnAttachedFootnoteAndTheNextSentence(@TempDir Path workspace) {
        String first = "First sentence.footnote:evidence[Supporting evidence.]";
        String written = first + " Second sentence.";
        List<Sentence> found = sentencesOf(
            new SourceFragment(
                new Fixtures(workspace).sources(LINE.formatted(written)),
                1, 1, 1, written.length()
            )
        );
        assertEquals(List.of(first, "Second sentence."), found.stream().map(Sentence::text).toList());
        assertEquals(1, found.getFirst().span().startColumn());
        assertEquals(first.length(), found.getFirst().span().endColumn());
        assertEquals(first.length() + 2, found.getLast().span().startColumn());
    }

    @Test
    void endsASentenceAfterSeveralAdjacentFootnotes(@TempDir Path workspace) {
        String first = "First sentence.footnote:first[One.]footnote:second[]";
        String written = first + " Second sentence.";
        assertEquals(
            List.of(first, "Second sentence."),
            sentencesOf(
                new SourceFragment(
                    new Fixtures(workspace).sources(LINE.formatted(written)),
                    1, 1, 1, written.length()
                )
            ).stream().map(Sentence::text).toList()
        );
    }

    @Test
    void endsNoSentenceAtPunctuationInsideAnAttachedFootnote(@TempDir Path workspace) {
        String written = "The claim footnote:evidence[Source sentence.] continues here.";
        assertEquals(
            List.of(written),
            sentencesOf(
                new SourceFragment(
                    new Fixtures(workspace).sources(LINE.formatted(written)),
                    1, 1, 1, written.length()
                )
            ).stream().map(Sentence::text).toList()
        );
    }

    @Test
    void endsNoSentenceAtAnAbbreviationEndingInAFullStop(@TempDir Path workspace) {
        String written = "Acme Corp. agrees to it.";
        DocumentSource source = new Fixtures(workspace).sources(LINE.formatted(written));
        assertEquals(
            List.of(written),
            sentencesOf(new SourceFragment(source, 1, 1, 1, written.length())).stream()
                .map(Sentence::text)
                .toList()
        );
    }

    private static List<Sentence> sentencesOf(SourceFragment fragment) {
        return sentencesOf(fragment, Language.ENGLISH);
    }

    private static List<Sentence> sentencesOf(SourceFragment fragment, Language language) {
        return new Sentences(fragment, new ProseContext(new NodeSpan(fragment.source()), NONE, language)).all();
    }
}
