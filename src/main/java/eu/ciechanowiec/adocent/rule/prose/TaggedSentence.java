package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Paragraph;
import eu.ciechanowiec.adocent.api.Sentence;
import eu.ciechanowiec.adocent.api.SourceSpan;
import eu.ciechanowiec.adocent.document.ParagraphShape;
import eu.ciechanowiec.adocent.document.WordedSpan;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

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
 */
record TaggedSentence(Sentence sentence, String wording, List<TaggedToken> tokens, boolean standing) {

    private static final Pattern GAPS = Pattern.compile("\\s+");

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
                    parsed -> new Untagged(parsed, worded.wording(parsed.span()), standing(paragraph))
                )
            )
            .toList();
        return untagged.parallelStream().map(read -> read.tagged(tagging)).toList();
    }

    private static boolean standing(Paragraph paragraph) {
        return new ParagraphShape(paragraph).standing();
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
    private record Untagged(Sentence parsed, String masked, boolean alone) {

        TaggedSentence tagged(TaggedWording tagging) {
            return new TaggedSentence(this.parsed(), this.masked(), tagging.tokens(this.masked()), this.alone());
        }
    }
}
