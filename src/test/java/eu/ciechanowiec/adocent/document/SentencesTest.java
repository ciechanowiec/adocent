package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Placement;
import eu.ciechanowiec.adocent.facts.Sentence;
import eu.ciechanowiec.adocent.facts.Word;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SentencesTest {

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
        assertEquals(List.of("Drugie", "zdanie"), found.get(1).words().stream().map(Word::text).toList());
    }

    /*
     * The segmenter the platform offers refuses to end a sentence before a lowercase word, and a
     * sentence opening on a macro opens on one, so it read the two sentences below as one and every
     * rule measuring a sentence was handed the pair of them.
     */
    @Test
    void endsASentenceBeforeOneThatOpensOnAMacro(@TempDir Path workspace) {
        String written = "The run stops. xref:#adocent[_adocent_] checks the rule.";
        DocumentSource source = new Fixtures(workspace).sources("%s%n".formatted(written));
        assertEquals(
            List.of("The run stops.", "xref:#adocent[_adocent_] checks the rule."),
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
                new Fixtures(workspace).sources("%s%n".formatted(written)),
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
                    new Fixtures(workspace).sources("%s%n".formatted(written)),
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
                    new Fixtures(workspace).sources("%s%n".formatted(written)),
                    1, 1, 1, written.length()
                )
            ).stream().map(Sentence::text).toList()
        );
    }

    @Test
    void endsNoSentenceAtAnAbbreviationEndingInAFullStop(@TempDir Path workspace) {
        String written = "Acme Corp. agrees to it.";
        DocumentSource source = new Fixtures(workspace).sources("%s%n".formatted(written));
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
        DocumentSource source = fragment.source();
        ProseContext context = new ProseContext(
            new NodeSpan(source), NONE, language, ProseWording.of(new AuthorWording(source))
        );
        return new Sentences(fragment, Placement.BODY, context).all();
    }
}
