package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.api.BibliographyEntry;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import eu.ciechanowiec.adocent.rule.citation.CitedFootnote;
import eu.ciechanowiec.adocent.rule.citation.CitedItem;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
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

    private static final String SPACE = " ";

    private static final Comparator<Path> HEAVIEST_FIRST = Comparator
        .comparing((Path file) -> ArchiveKind.of(file) != ArchiveKind.PORTABLE_DOCUMENT)
        .thenComparing(Comparator.comparingLong(QuoteEvidence::size).reversed())
        .thenComparing(Function.identity());

    /**
     * Searches every checkable quote of the document for in the source it was taken from.
     *
     * <p>A source is read once however many quotes are taken from it, because reading one costs a
     * call, a walk or a pass of the recognition models, and a document quotes one source many times.
     * The sources are read side by side, because recognizing a picture is the slowest reading there
     * is and no reading depends on another: the models are opened once for every reader, and each
     * of them reads one picture at a time on one thread, so a picture is read as the same text
     * whichever reader read it. The heaviest sources are handed out first, a page-described
     * document before a picture and a larger file before a smaller one, so that the last reading
     * to finish is a short one rather than the longest one started last. The quotes are then
     * searched in the order they are written.
     *
     * @return one check per checkable quote, in the order the quotes are written
     */
    List<QuoteCheck> checks() {
        Map<String, BibliographyEntry> archived = this.reading()
            .archived()
            .stream()
            .collect(Collectors.toMap(entry -> entry.anchor().id(), Function.identity(), (first, _) -> first));
        List<Quoted> quoted = new CitationReading(this.reading().document())
            .citations()
            .stream()
            .flatMap(footnote -> footnote.items().stream().map(item -> this.quoted(footnote, item, archived)))
            .flatMap(Optional::stream)
            .toList();
        RecognitionCache cache = new RecognitionCache(this.reading().repository());
        Map<Path, CompletableFuture<Searched>> readings = quoted.stream()
            .map(Quoted::file)
            .distinct()
            .sorted(HEAVIEST_FIRST)
            .collect(
                Collectors.toMap(
                    Function.identity(),
                    file -> CompletableFuture.supplyAsync(() -> Searched.of(file, cache)),
                    (first, _) -> first,
                    LinkedHashMap::new
                )
            );
        CompletableFuture.allOf(readings.values().toArray(CompletableFuture[]::new)).join();
        return quoted.stream()
            .map(quote -> quote.checked(searched(readings, quote).outcome(quote.quote())))
            .toList();
    }

    /*
     * Every quoted file was handed out to be read, so the reading of one is always there to be asked.
     */
    private static Searched searched(Map<Path, CompletableFuture<Searched>> readings, Quoted quote) {
        return Optional.ofNullable(readings.get(quote.file())).orElseThrow().join();
    }

    /*
     * A file whose size cannot be asked is read as an empty one, which is what a reading of it comes
     * to as well.
     */
    private static long size(Path file) {
        try {
            return Files.size(file);
        } catch (IOException _) {
            return 0L;
        }
    }

    private Optional<Quoted> quoted(
        CitedFootnote footnote, CitedItem item, Map<String, BibliographyEntry> archived
    ) {
        Optional<BibliographyEntry> cited = item.reference().flatMap(id -> Optional.ofNullable(archived.get(id)));
        Optional<String> path = cited.flatMap(this.reading()::named);
        return item.quote()
            .flatMap(
                quote -> cited.flatMap(this.reading()::file)
                    .map(file -> new Quoted(footnote, item, path.orElse(SPACE), file, quote))
            );
    }

    private record Quoted(CitedFootnote footnote, CitedItem item, String path, Path file, String quote) {

        QuoteCheck checked(QuoteOutcome outcome) {
            return new QuoteCheck(this.footnote(), this.item(), this.path(), outcome);
        }
    }

    /*
     * The text of one source in the form the quotes are searched for in, read once and searched
     * for every quote taken from that source.
     */
    private record Searched(Optional<String> text, boolean recognized) {

        private static final Pattern RUN = Pattern.compile("\\s+");

        private static final Pattern ANY_SPACE = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

        private static final String NOTHING = "";

        private static final Pattern ESCAPED_BRACKET = Pattern.compile("\\\\]");

        static Searched of(Path file, RecognitionCache cache) {
            ReadText source = new ExtractedText(file, cache).read();
            return new Searched(source.text().map(read -> comparable(read, source.recognized())), source.recognized());
        }

        QuoteOutcome outcome(CharSequence quote) {
            String wanted = comparable(searchable(quote), this.recognized());
            if (this.text().filter(read -> read.contains(wanted)).isPresent()) {
                return QuoteOutcome.VERIFIED;
            }
            return this.text().isEmpty() ? QuoteOutcome.UNREADABLE : this.absent();
        }

        /*
         * A quote that is not in the text was either not written there or not recognized there,
         * and only the reading that recognized the text can tell the author which of the two it is.
         */
        private QuoteOutcome absent() {
            return this.recognized() ? QuoteOutcome.UNRECOGNIZED : QuoteOutcome.MISSING;
        }

        private static String comparable(CharSequence text, boolean recognized) {
            return recognized ? ANY_SPACE.matcher(text).replaceAll(NOTHING) : collapsed(text);
        }

        private static String collapsed(CharSequence text) {
            return RUN.matcher(text).replaceAll(SPACE).strip();
        }

        private static String searchable(CharSequence quote) {
            return collapsed(ESCAPED_BRACKET.matcher(quote).replaceAll("]"));
        }
    }
}
