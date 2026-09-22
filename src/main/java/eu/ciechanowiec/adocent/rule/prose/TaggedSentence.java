package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.Paragraph;
import eu.ciechanowiec.adocent.api.Sentence;
import eu.ciechanowiec.adocent.api.SourceSpan;
import eu.ciechanowiec.adocent.document.ParagraphShape;
import eu.ciechanowiec.adocent.document.WordedSpan;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * One sentence of a document with its words tagged by the grammar engine.
 *
 * <p>The words are read from the author-written wording, with the contexts a rule about wording
 * leaves out masked to spaces, so a word inside a monospaced span or a macro is never tagged. A
 * sentence written in a table cell, or on a list-item line without the shape of a sentence, is not
 * a standing sentence, and a rule about how a sentence opens leaves such a fragment alone.
 *
 * <p>The sentences are tagged side by side, because the engine tags one sentence at a time and a
 * document has as many sentences as it has, while a sentence is tagged the same whichever thread
 * handed it over. The order the sentences are written in is kept.
 *
 * @param sentence the sentence as the parse found it
 * @param wording  the masked author-written wording of the sentence, with line breaks folded
 * @param tokens   the tagged words of the wording
 * @param standing whether the sentence stands as a sentence of running prose
 * @param opening  whether the sentence is the first one of the paragraph it stands in
 */
record TaggedSentence(
    Sentence sentence, String wording, List<TaggedToken> tokens, boolean standing, boolean opening
) {

    private static final Pattern GAPS = Pattern.compile("\\s+");

    private static final List<String> FINITE = List.of("VBZ", "VBP", "VBD", "MD");

    private static final String ADVERB = "RB";

    private static final String NOUN = "NN";

    private static final int OPENER = 0;

    private static final String SPACE = " ";

    TaggedSentence {
        tokens = List.copyOf(tokens);
    }

    /**
     * Reads every sentence of a document, tagged.
     *
     * @param document the document to read
     * @return the sentences in the order the document writes them
     */
    static List<TaggedSentence> of(Document document) {
        WordedSpan worded = WordedSpan.of(document);
        TaggedWording tagging = new TaggedWording(document.language());
        List<Untagged> untagged = new ProseReading(document).paragraphs().stream()
            .flatMap(
                paragraph -> paragraph.sentences().stream().map(
                    parsed -> new Untagged(
                        parsed,
                        worded.wording(parsed.span()),
                        standing(paragraph, document.language()),
                        parsed.equals(paragraph.sentences().getFirst())
                    )
                )
            )
            .toList();
        return untagged.parallelStream().map(read -> read.tagged(tagging)).toList();
    }

    private static boolean standing(Paragraph paragraph, Language language) {
        return new ParagraphShape(paragraph, language).standing();
    }

    /**
     * Reads one token by its position.
     *
     * @param index the position of the token, first token first
     * @return the token, or nothing when the sentence has fewer tokens
     */
    Optional<TaggedToken> at(int index) {
        return index < this.tokens().size() ? Optional.of(this.tokens().get(index)) : Optional.empty();
    }

    /**
     * Tells whether the word after the opening one is a finite verb the sentence gives no noun
     * reading, with at most adverbs written between the two.
     *
     * <p>A word the engine reads as a noun as well as a verb is taken as the noun, because a
     * sentence such as one about this process running nightly names its noun. The two rules about an
     * opening demonstrative read this one question, one of them for the answer and the other for its
     * opposite, so that neither a sentence answering it nor a sentence refusing it is read by both.
     *
     * @return whether it is
     */
    boolean verbAfterOpener() {
        int next = IntStream.range(OPENER + 1, this.tokens().size())
            .filter(index -> !this.tokens().get(index).tagged(ADVERB))
            .findFirst()
            .orElse(this.tokens().size());
        return this.at(next)
            .filter(token -> !token.tagged(NOUN))
            .filter(token -> FINITE.stream().anyMatch(token::tagged))
            .isPresent();
    }

    /**
     * Raises a finding over the whole sentence.
     *
     * @param message what the finding says
     * @return the finding
     */
    Finding found(String message) {
        return Finding.at(this.sentence(), message);
    }

    /**
     * Raises a finding over the words from one token to another.
     *
     * <p>A token is placed by an offset into the wording, whose line breaks are folded to single
     * spaces, so the columns are counted only for a sentence written on one line. A wrapped sentence
     * is reported as a whole.
     *
     * @param from    the first token of the finding
     * @param until   the last token of the finding
     * @param message what the finding says
     * @return the finding
     */
    Finding found(TaggedToken from, TaggedToken until, String message) {
        SourceSpan whole = this.sentence().span();
        SourceSpan span = whole.startLine() == whole.endLine()
            ? new SourceSpan(
                whole.path(),
                whole.startLine(),
                whole.startColumn() + from.start(),
                whole.endLine(),
                whole.startColumn() + until.end() - 1
            )
            : whole;
        return new Finding(span, message, Optional.empty());
    }

    /**
     * Quotes the words from one token to another.
     *
     * @param from  the first token
     * @param until the last token
     * @return the wording between them, with every run of whitespace collapsed to one space
     */
    String quoted(TaggedToken from, TaggedToken until) {
        return GAPS.matcher(this.wording().substring(from.start(), until.end())).replaceAll(SPACE).strip();
    }

    /*
     * One sentence read but not yet tagged.
     */
    private record Untagged(Sentence parsed, String masked, boolean alone, boolean first) {

        TaggedSentence tagged(TaggedWording tagging) {
            return new TaggedSentence(
                this.parsed(), this.masked(), tagging.tokens(this.masked()), this.alone(), this.first()
            );
        }
    }
}
