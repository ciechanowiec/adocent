package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.api.BibliographyEntry;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import eu.ciechanowiec.adocent.rule.citation.CitedFootnote;
import eu.ciechanowiec.adocent.rule.citation.CitedItem;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Every quote the document takes from an archived source, searched for in that source.
 *
 * <p>A quote is checkable when three things hold: the item carries one, the entry it cites is an
 * archived file, and the file that entry names is there to be read. A quote of anything else is
 * outside what a machine can check, and a named file that is not there is already reported by the
 * rule about the archive, so neither is looked at twice.
 *
 * <p>The search is over whitespace-collapsed text on both sides and is otherwise exact, because a
 * quote is verbatim wording and the line breaks and indentation a source happens to carry are not
 * part of it. Text the recognition models read is searched with every whitespace character removed
 * from both sides instead, because the models predict the spaces between words rather than measure
 * them, and a space they lost is not a letter the source lacks. Nothing else about the two texts is
 * normalized: a quote that differs from its source in a letter or a case differs from its source.
 *
 * @param reading the document and the project the quotes are read in
 */
record QuoteEvidence(SourceReading reading) {

    private static final Pattern RUN = Pattern.compile("\\s+");

    private static final Pattern ANY_SPACE = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

    private static final String NOTHING = "";

    private static final Pattern ESCAPED_BRACKET = Pattern.compile("\\\\]");

    private static final String SPACE = " ";

    /**
     * Searches every checkable quote of the document for in the source it was taken from.
     *
     * @return one check per checkable quote, in the order the quotes are written
     */
    List<QuoteCheck> checks() {
        Map<String, BibliographyEntry> archived = this.reading()
            .archived()
            .stream()
            .collect(Collectors.toMap(entry -> entry.anchor().id(), Function.identity(), (first, _) -> first));
        return new CitationReading(this.reading().document())
            .citations()
            .stream()
            .flatMap(footnote -> footnote.items().stream().map(item -> this.checked(footnote, item, archived)))
            .flatMap(Optional::stream)
            .toList();
    }

    private Optional<QuoteCheck> checked(
        CitedFootnote footnote, CitedItem item, Map<String, BibliographyEntry> archived
    ) {
        Optional<BibliographyEntry> cited = item.reference().flatMap(id -> Optional.ofNullable(archived.get(id)));
        Optional<String> path = cited.flatMap(this.reading()::named);
        return item.quote()
            .flatMap(quote -> cited.flatMap(this.reading()::file).map(file -> searched(file, quote)))
            .map(outcome -> new QuoteCheck(footnote, item, path.orElse(SPACE), outcome));
    }

    private static QuoteOutcome searched(Path file, CharSequence quote) {
        ReadText source = new ExtractedText(file).read();
        Optional<String> read = source.text().map(text -> comparable(text, source.recognized()));
        String wanted = comparable(searchable(quote), source.recognized());
        if (read.filter(text -> text.contains(wanted)).isPresent()) {
            return QuoteOutcome.VERIFIED;
        }
        return read.isEmpty() ? QuoteOutcome.UNREADABLE : absent(source);
    }

    private static String comparable(CharSequence text, boolean recognized) {
        return recognized ? ANY_SPACE.matcher(text).replaceAll(NOTHING) : collapsed(text);
    }

    /*
     * A quote that is not in the text was either not written there or not recognized there, and
     * only the reading that recognized the text can tell the author which of the two it is.
     */
    private static QuoteOutcome absent(ReadText source) {
        return source.recognized() ? QuoteOutcome.UNRECOGNIZED : QuoteOutcome.MISSING;
    }

    private static String collapsed(CharSequence text) {
        return RUN.matcher(text).replaceAll(SPACE).strip();
    }

    private static String searchable(CharSequence quote) {
        return collapsed(ESCAPED_BRACKET.matcher(quote).replaceAll("]"));
    }
}
