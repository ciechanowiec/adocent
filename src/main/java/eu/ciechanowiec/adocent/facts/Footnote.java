package eu.ciechanowiec.adocent.facts;

import java.util.List;
import java.util.Optional;

/**
 * A footnote written in the sources, named or not, with its whole body and what that body cites.
 *
 * <p>Every footnote macro written outside verbatim blocks, comments and bibliography entries is one
 * of these, whether it declares an identifier or not. A footnote written with an empty pair of
 * brackets reuses a footnote defined earlier, so it carries no body of its own. The body is read up
 * to the bracket that closes the macro, so brackets nested inside it, such as those of a cross
 * reference, stay part of it.
 *
 * <p>The citations are the anchor identifiers of every cross reference the body makes into the
 * document itself, in either form a document may write one in: {@code <<id>>} and
 * {@code xref:id[]}. They are listed whether or not an anchor or a bibliography entry declares the
 * identifier, so a rule can compare them against {@link MarkupIndex#bibliography()} itself.
 *
 * @param id        the identifier the footnote declares or reuses, absent for an unnamed footnote
 * @param body      the whole wording inside the brackets as written, absent when the footnote reuses an
 *                  earlier one
 * @param reuse     whether the footnote reuses a footnote defined earlier
 * @param citations the anchor identifiers the body cross-references, in the order they are written
 * @param sentences the sentences of the body, each placed as {@link Placement#FOOTNOTE}
 * @param span      the place in the sources the whole macro was written at
 */
public record Footnote(
    Optional<String> id, Optional<String> body, boolean reuse, List<String> citations, List<Sentence> sentences,
    SourceSpan span
) implements DocumentElement {

    /**
     * Copies both lists so that the footnote stays the footnote it was built as.
     */
    public Footnote {
        citations = List.copyOf(citations);
        sentences = List.copyOf(sentences);
    }

    @Override
    public List<String> citations() {
        return List.copyOf(this.citations);
    }

    @Override
    public List<Sentence> sentences() {
        return List.copyOf(this.sentences);
    }
}
