package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.document.CitedItem;
import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.host.Gathered;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import eu.ciechanowiec.adocent.rule.citation.CitedFootnote;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.Semaphore;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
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
 * part of it. Superscripts keep their distinction from ordinary characters, with Unicode digits and
 * caret notation compared alike. Text the recognition models read is searched with every whitespace character removed
 * from both sides instead, because the models predict the spaces between words rather than measure
 * them, and a space they lost is not a letter the source lacks. Nothing else about the two texts is
 * normalized: a quote that differs from its source in a letter or a case differs from its source. A
 * quote that leaves wording out and marks each omission with {@code [...]} is found where the passages
 * it keeps stand in the text in the order it keeps them.
 *
 * <p>A quote found in a file read as written text is also measured against a locator naming lines of
 * that file, a quote found in a workbook against a locator naming its cells, and a quote found in a
 * stored message against a locator naming one message of the thread, a quote found in the text layer
 * of a page-described document against a locator naming its pages, and a quote found in an editable
 * document against a locator naming one of its sections, because the lines, the cells, the messages,
 * the pages and the sections are what such files are addressed by and flattening the text for the
 * search would otherwise lose them.
 *
 * <p>Polish and European Union acts use their statutory units in place of ordinary format locators.
 * Their body is indexed once with source boundaries and superscripts retained, and a malformed or
 * structurally unresolved locator is reported even when its quotation occurs elsewhere in the file.
 *
 * @param reading the document and the project the quotes are read in
 */
record QuoteEvidence(SourceReading reading) {

    private static final String SPACE = " ";

    private static final String UNREAD = "An archived source could not be read";

    private static final int READERS = ForkJoinPool.getCommonPoolParallelism();

    private static final Comparator<Path> HEAVIEST_FIRST = Comparator
        .comparing((Path file) -> ArchiveKind.of(file) != ArchiveKind.PORTABLE_DOCUMENT)
        .thenComparing(Comparator.comparingLong(QuoteEvidence::size).reversed())
        .thenComparing(Function.identity());

    /**
     * Searches every checkable quote of the document for in the source it was taken from.
     *
     * <p>A source is read once however many quotes are taken from it, because reading one costs a
     * call, a walk or a pass of the recognition models, and a document quotes one source many times.
     * The sources are read side by side, each on a virtual thread of its own, because recognizing a
     * picture is the slowest reading there is and no reading depends on another: the models are
     * opened once for every reader, and each of them reads one picture at a time on one thread, so a
     * picture is read as the same text whichever reader read it. No more sources are read at once
     * than the common pool has threads, since the readings are bound by the processor, and a source
     * is handed out only once an earlier reading has made room for it. The heaviest sources are
     * handed out first, a page-described document before a picture and a larger file before a
     * smaller one, so that the last reading to finish is a short one rather than the longest one
     * started last. The quotes are then searched in the order they are written.
     *
     * @return one check per checkable quote, in the order the quotes are written
     */
    List<QuoteCheck> checks() {
        Map<String, BibliographyEntry> archived = this.reading()
            .archived()
            .stream()
            .collect(Collectors.toMap(entry -> entry.anchor().id(), Function.identity(), (first, _) -> first));
        List<Quoted> quoted = new CitationReading(this.reading().parsed())
            .citations()
            .stream()
            .flatMap(footnote -> footnote.items().stream().map(item -> this.quoted(footnote, item, archived)))
            .flatMap(Optional::stream)
            .toList();
        RecognitionCache cache = new RecognitionCache(this.reading().repository());
        Semaphore readers = new Semaphore(READERS);
        Map<Path, Gathered<Searched>> readings = quoted.stream()
            .map(Quoted::file)
            .distinct()
            .sorted(HEAVIEST_FIRST)
            .collect(
                Collectors.toMap(
                    Function.identity(),
                    file -> handedOut(readers, () -> Searched.of(file, cache)),
                    (first, _) -> first,
                    LinkedHashMap::new
                )
            );
        Map<Path, Positions> positions = positions(quoted, readings);
        return quoted.stream()
            .map(
                quote -> quote.checked(
                    searched(readings, quote.file()), Optional.ofNullable(positions.get(quote.file())).orElseThrow()
                )
            ).toList();
    }

    /*
     * The lines, cells, messages, pages and sections of every quoted file, each taken only for a file
     * some locator addresses by them.
     */
    private static Map<Path, Positions> positions(
        Collection<Quoted> quoted, Map<Path, Gathered<Searched>> readings
    ) {
        Map<Path, Optional<SourceLines>> lined = addressed(
            quoted, Quoted::addressed, file -> searched(readings, file).lines()
        );
        Map<Path, Optional<WorkbookCells>> gridded = addressed(
            quoted, Quoted::sheeted, file -> searched(readings, file).read().cells()
        );
        Map<Path, Optional<MailMessages>> threaded = addressed(
            quoted, Quoted::messaged, file -> searched(readings, file).read().messages()
        );
        Map<Path, Optional<SourcePages>> paged = addressed(
            quoted, Quoted::paged, file -> searched(readings, file).pages()
        );
        Map<Path, Optional<SourceSections>> sectioned = addressed(
            quoted, Quoted::sectioned, file -> searched(readings, file).read().sections()
        );
        Map<Path, Optional<ActUnits>> acts = addressed(
            quoted, Quoted::act, file -> searched(readings, file).act(file)
        );
        return readings.keySet()
            .stream()
            .collect(
                Collectors.toMap(
                    Function.identity(),
                    file -> new Positions(
                        Optional.ofNullable(lined.get(file)).flatMap(Function.identity()),
                        Optional.ofNullable(gridded.get(file)).flatMap(Function.identity()),
                        Optional.ofNullable(threaded.get(file)).flatMap(Function.identity()),
                        Optional.ofNullable(paged.get(file)).flatMap(Function.identity()),
                        Optional.ofNullable(sectioned.get(file)).flatMap(Function.identity()),
                        Optional.ofNullable(acts.get(file)).flatMap(Function.identity())
                    )
                )
            );
    }

    /*
     * The positions of the files some quote is addressed within, taken once for each such file, so a
     * file no locator addresses is never split into lines. The cells of a workbook are the ones its
     * text was read from.
     */
    private static <T> Map<Path, Optional<T>> addressed(
        Collection<Quoted> quoted, Predicate<Quoted> addressing, Function<Path, Optional<T>> positions
    ) {
        return quoted.stream()
            .filter(addressing)
            .map(Quoted::file)
            .distinct()
            .collect(Collectors.toMap(Function.identity(), positions));
    }

    /*
     * The reading is handed out once a reader is free, and it frees its reader however it ends. The
     * reader is taken by the one handing the readings out, so they start in the order they are handed
     * out in.
     */
    private static Gathered<Searched> handedOut(Semaphore readers, Supplier<Searched> reading) {
        readers.acquireUninterruptibly();
        return Gathered.started(
            () -> {
                try {
                    return reading.get();
                } finally {
                    readers.release();
                }
            }, UNREAD
        );
    }

    /*
     * Every quoted file was handed out to be read, so the reading of one is always there to be asked.
     */
    private static Searched searched(Map<Path, Gathered<Searched>> readings, Path file) {
        return Optional.ofNullable(readings.get(file)).orElseThrow().joined();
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
                    .map(
                        file -> new Quoted(
                            footnote, item, path.orElse(SPACE), file, quote, cited.filter(ActLocatorPolicy::applies)
                                .isPresent()
                        )
                    )
            );
    }

    private record Quoted(CitedFootnote footnote, CitedItem item, String path, Path file, String quote, boolean act) {

        /*
         * Whether the locator is a line address of the file, which is what the lines of a file are
         * read for, so a file no locator addresses by its lines is never split into them.
         */
        boolean addressed() {
            return this.location().address().isPresent();
        }

        /*
         * Whether the locator is a sheet address of a workbook, which is what the cells of a
         * workbook are read for.
         */
        boolean sheeted() {
            return this.location().sheet().isPresent();
        }

        /*
         * Whether the locator is a message address of a stored message, which is what the messages of
         * a stored message are kept for.
         */
        boolean messaged() {
            return this.location().message().isPresent();
        }

        /*
         * Whether the locator is a page address of a page-described document, which is what the text
         * of such a document is split into pages for.
         */
        boolean paged() {
            return this.location().page().isPresent();
        }

        /*
         * Whether the locator is a section address of an editable document, which is what the
         * sections of such a document are kept for.
         */
        boolean sectioned() {
            return this.location().section().isPresent();
        }

        /*
         * Only a quote found in text read line by line, cell by cell, message by message, page by page
         * or section by section is measured against its locator, because only there does a line, a
         * cell, a message, a page or a section of the text stand where one of the file does.
         */
        QuoteCheck checked(Searched searched, Positions positions) {
            QuoteOutcome outcome = searched.outcome(this.quote());
            Optional<LocatorFault> fault = Optional.of(outcome)
                .filter(QuoteOutcome.VERIFIED::equals)
                .flatMap(
                    _ -> searched.kept(this.quote()).stream().map(wanted -> this.fault(searched, positions, wanted))
                        .flatMap(Optional::stream).findFirst()
                );
            return new QuoteCheck(this.footnote(), this.item(), this.path(), outcome, fault);
        }

        /*
         * Every passage a quote keeps lies where its locator leads, so the first passage that does not
         * is the fault of the whole quote.
         */
        private Optional<LocatorFault> fault(Searched searched, Positions positions, String wanted) {
            return this.act()
                ? new ActQuoteLocation(this.location()).fault(positions.acts(), searched.read(), wanted)
                : positions.fault(this.location(), wanted);
        }

        private QuoteLocation location() {
            return new QuoteLocation(this.item(), this.path(), this.file());
        }
    }

    /*
     * The lines, cells, messages, pages or sections of the file a quote was found in, each kept only
     * when some locator of the document addresses the file by them.
     */
    private record Positions(
        Optional<SourceLines> lines, Optional<WorkbookCells> cells, Optional<MailMessages> messages,
        Optional<SourcePages> pages, Optional<SourceSections> sections, Optional<ActUnits> acts
    ) {

        Optional<LocatorFault> fault(QuoteLocation location, String wanted) {
            return this.lines()
                .flatMap(read -> location.fault(read, wanted))
                .or(() -> this.cells().flatMap(grid -> location.fault(grid, wanted)))
                .or(() -> this.messages().flatMap(thread -> location.fault(thread, wanted)))
                .or(() -> this.pages().flatMap(document -> location.fault(document, wanted)))
                .or(() -> this.sections().flatMap(document -> location.fault(document, wanted)));
        }
    }

    /*
     * The text of one source in the form the quotes are searched for in, read once and searched
     * for every quote taken from that source, with the lines of a file read as written text kept
     * for the locators that name them.
     */
    private record Searched(Optional<String> text, Optional<String> written, Optional<String> printed, ReadText read) {

        private static final Pattern RUN = Pattern.compile("\\s+");

        private static final Pattern ANY_SPACE = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

        private static final String NOTHING = "";

        /*
         * A single file of the plain kind is text as it is written, so the text is kept as read for
         * its lines, while every other kind is text some reading took out of a container, a page or
         * a picture. The lines of a page or a recognized picture are the layout's rather than the
         * wording's, so the words they divide are joined before anything is searched in them.
         */
        static Searched of(Path file, RecognitionCache cache) {
            ReadText source = new ExtractedText(file, cache).read();
            boolean written = SourceLines.numbered(file) && !source.recognized();
            boolean paged = ArchiveKind.of(file) == ArchiveKind.PORTABLE_DOCUMENT;
            boolean printed = paged && !source.recognized();
            Optional<String> laid = laid(source, paged);
            return new Searched(
                laid.map(said -> comparable(said, source.recognized())),
                source.text().filter(_ -> written),
                laid.filter(_ -> printed),
                source
            );
        }

        /*
         * The text of a page or of a recognized picture, with the words its lines divide joined, and the
         * text of every other reading as it was read.
         */
        private static Optional<String> laid(ReadText source, boolean paged) {
            return paged || source.recognized() ? source.text().map(LineEndHyphens::joined) : source.text();
        }

        /*
         * The lines are split out of the text only when a locator asks for them.
         */
        Optional<SourceLines> lines() {
            return this.written().map(SourceLines::of);
        }

        /*
         * The pages are split out of the text layer of a document only when a locator asks for them,
         * and a document whose pages were recognized has no text layer to split.
         */
        Optional<SourcePages> pages() {
            return this.printed().map(SourcePages::of);
        }

        Optional<ActUnits> act(Path file) {
            Optional<String> body = ArchiveKind.of(file) == ArchiveKind.WORD
                ? this.read().sections().map(SourceSections::written) : this.read().text();
            boolean paged = ArchiveKind.of(file) == ArchiveKind.PORTABLE_DOCUMENT;
            return body.filter(_ -> ActLocatorPolicy.supported(file) && !this.read().recognized())
                .map(said -> ActUnits.of(said, paged));
        }

        /*
         * A quote is verified as written, or by the passages it keeps between omissions marked with
         * the one marker. A quote the text carries only once another mark of an omission is read as
         * one is told apart, because its marker, and not its wording, is what departs from the source.
         */
        QuoteOutcome outcome(CharSequence quote) {
            if (this.text().isEmpty()) {
                return QuoteOutcome.UNREADABLE;
            }
            QuoteOmissions omissions = new QuoteOmissions(quote);
            boolean verified = this.carried(quote) || this.ordered(omissions.marked());
            return verified ? QuoteOutcome.VERIFIED : this.unverified(omissions);
        }

        private QuoteOutcome unverified(QuoteOmissions omissions) {
            boolean mismarked = !this.read().recognized() && omissions.variant().isPresent()
                && this.ordered(omissions.variants());
            return mismarked ? QuoteOutcome.MISMARKED : this.absent();
        }

        /*
         * The passages a verified quote was found by: the whole quote where the text carries it as
         * written, and otherwise the passages between its omissions.
         */
        List<String> kept(CharSequence quote) {
            return this.carried(quote) ? List.of(wanted(quote, false))
                : new QuoteOmissions(quote).marked().stream().map(passage -> wanted(passage, false)).toList();
        }

        private boolean carried(CharSequence quote) {
            String wanted = wanted(quote, this.read().recognized());
            return this.text().filter(said -> said.contains(wanted)).isPresent();
        }

        /*
         * The passages stand in the text in the order the quote keeps them, none overlapping another.
         */
        private boolean ordered(List<String> passages) {
            String said = this.text().orElse(NOTHING);
            int from = 0;
            for (String passage : passages) {
                String wanted = wanted(passage, this.read().recognized());
                int found = said.indexOf(wanted, from);
                if (found < 0) {
                    return false;
                }
                from = found + wanted.length();
            }
            return !passages.isEmpty();
        }

        /*
         * A quote that is not in the text was either not written there or not recognized there,
         * and only the reading that recognized the text can tell the author which of the two it is.
         */
        private QuoteOutcome absent() {
            return this.read().recognized() ? QuoteOutcome.UNRECOGNIZED : QuoteOutcome.MISSING;
        }

        static String wanted(CharSequence quote, boolean recognized) {
            return comparable(QuoteOmissions.searchable(quote), recognized);
        }

        private static String comparable(CharSequence text, boolean recognized) {
            String normalized = SuperscriptText.comparable(text.toString());
            return recognized ? ANY_SPACE.matcher(normalized).replaceAll(NOTHING) : collapsed(normalized);
        }

        private static String collapsed(CharSequence text) {
            return RUN.matcher(text).replaceAll(SPACE).strip();
        }
    }
}
