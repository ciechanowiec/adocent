package eu.ciechanowiec.adocent.rule.source.quote;

import eu.ciechanowiec.adocent.rule.source.act.ActLocatorPolicy;
import eu.ciechanowiec.adocent.rule.source.act.ActUnits;
import eu.ciechanowiec.adocent.rule.source.extraction.ExtractedText;
import eu.ciechanowiec.adocent.rule.source.extraction.ReadText;
import eu.ciechanowiec.adocent.rule.source.extraction.RecognitionCache;
import eu.ciechanowiec.adocent.rule.source.pdf.SourcePages;
import eu.ciechanowiec.adocent.rule.source.search.ArchiveKind;
import eu.ciechanowiec.adocent.rule.source.search.ComparedText;
import eu.ciechanowiec.adocent.rule.source.search.LineEndHyphens;
import eu.ciechanowiec.adocent.rule.source.search.SourceLines;
import eu.ciechanowiec.adocent.rule.source.search.SuperscriptText;
import eu.ciechanowiec.adocent.rule.source.section.SourceSections;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The text of one source in the form the quotes are searched for in, read once and searched for every
 * quote taken from that source, with the lines of a file read as written text kept for the locators
 * that name them.
 *
 * @param text    the text the quotes are searched for in, absent where the source cannot be read
 * @param written the text as written, kept where a locator may name its lines
 * @param printed the text layer of a document, kept where a locator may name its pages
 * @param read    the reading the text was taken from
 * @param columns the recognized text once more with each table read column by column, where it shows one
 */
record SearchedSource(
    Optional<String> text, Optional<String> written, Optional<String> printed, ReadText read, Optional<String> columns
) {

    private static final Pattern APOSTROPHE = Pattern.compile("[\\u2018\\u2019]");

    private static final Pattern ANY_SPACE = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

    private static final String NOTHING = "";

    /*
     * A single file of the plain kind is text as it is written, so the text is kept as read for
     * its lines, while every other kind is text some reading took out of a container, a page or
     * a picture. The lines of a page or a recognized picture are the layout's rather than the
     * wording's, so the words they divide are joined before anything is searched in them.
     */
    static SearchedSource of(Path file, RecognitionCache cache) {
        ReadText source = new ExtractedText(file, cache).read();
        boolean written = SourceLines.numbered(file) && !source.recognized();
        boolean paged = ArchiveKind.of(file) == ArchiveKind.PORTABLE_DOCUMENT;
        boolean printed = paged && !source.recognized();
        Optional<String> laid = laid(source, paged);
        return new SearchedSource(
            laid.map(said -> comparable(said, source.recognized())),
            source.text().filter(_ -> written),
            laid.filter(_ -> printed),
            source,
            source.columns().map(LineEndHyphens::joined).map(said -> comparable(said, true))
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
        boolean verified = Stream.of(this.text(), this.columns()).flatMap(Optional::stream)
            .anyMatch(said -> this.carried(said, quote) || this.ordered(said, omissions.marked()));
        return verified ? QuoteOutcome.VERIFIED : this.unverified(omissions);
    }

    private QuoteOutcome unverified(QuoteOmissions omissions) {
        boolean mismarked = !this.read().recognized() && omissions.variant().isPresent()
            && this.ordered(this.text().orElse(NOTHING), omissions.variants());
        return mismarked ? QuoteOutcome.MISMARKED : this.absent();
    }

    /*
     * The passages a verified quote was found by: the whole quote where the text carries it as
     * written, and otherwise the passages between its omissions.
     */
    List<String> kept(CharSequence quote) {
        return this.carried(this.text().orElse(NOTHING), quote) ? List.of(wanted(quote, false))
            : new QuoteOmissions(quote).marked().stream().map(passage -> wanted(passage, false)).toList();
    }

    private boolean carried(String said, CharSequence quote) {
        return said.contains(wanted(quote, this.read().recognized()));
    }

    /*
     * The passages stand in the text in the order the quote keeps them, none overlapping another.
     */
    private boolean ordered(String said, List<String> passages) {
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
        String normalized = SuperscriptText.comparable(ComparedText.folded(text.toString()));
        return recognized ? unspaced(normalized) : ComparedText.collapsed(normalized);
    }

    /*
     * Recognition reads a typographic apostrophe as a typewriter one or the reverse, and it drops spaces, so
     * neither says anything of the wording.
     */
    private static String unspaced(CharSequence text) {
        return APOSTROPHE.matcher(ANY_SPACE.matcher(text).replaceAll(NOTHING)).replaceAll("'");
    }
}
