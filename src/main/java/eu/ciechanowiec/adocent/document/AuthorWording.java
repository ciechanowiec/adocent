package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.document.QuotationWording.QuotedReading;
import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.CommonField;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.LegalField;
import eu.ciechanowiec.adocent.facts.LegalType;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceRecord;
import eu.ciechanowiec.adocent.memory.BoundedMemory;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The document read as only the wording its author wrote for a reader.
 *
 * <p>A rule about wording is about what a reader reads, and a document carries a great deal that no
 * reader ever reads as wording: comments, attribute entries, URLs, macros, monospaced spans,
 * verbatim blocks, and the bibliography entries and citation locators that state where a claim came
 * from. Each of those is blanked out here, once, so that no rule has to work out again which of them
 * it was meant to skip. A cross-reference and a link
 * are the one exception a reader makes: the words
 * they show are read, and only the naming behind those words is blanked.
 *
 * <p>A quotation in AsciiDoc quotation marks, such as {@code "`word`"}, is wording, and its quote
 * characters are punctuation, so only the backticks of its quotation marks are blanked, unless a
 * source the document cites holds the quotation, whose words are then blanked. An AsciiDoc apostrophe,
 * as in {@code patients`'}, reads as one apostrophe right after its word. Neither backtick opens a
 * monospaced span.
 *
 * <p>Blanking replaces every excluded character with a space rather than removing it, so the masked
 * sources are line for line and column for column the sources they were masked from. A rule may
 * therefore look for wording in the masked view and report what it finds at the place the view gives,
 * and the place is the place the wording really was written at.
 *
 * @param source        the expanded sources to read the wording of
 * @param excludedLines assessed exclusions, absent for a source-only reading
 * @param quotations    established local citation payloads and source titles
 * @param titles        declared titles protected only at exact italicized occurrences
 */
public record AuthorWording(
    DocumentSource source, Optional<Set<Integer>> excludedLines, Set<String> quotations, Set<String> titles
) {

    private static final List<Pattern> WHOLE_LINE = List.of(
        Pattern.compile("^//"),
        Pattern.compile("^:!?[\\p{Alnum}_][^:]*:"),
        Pattern.compile("^\\[(?!\\[).*]\\s*$"),
        Pattern.compile("^\\[\\[" + AnchorIdentifier.TOKEN + "]?\\s*$"),
        Pattern.compile("^(?:_{4,}|--)\\s*$")
    );

    /*
     * The two views of a document, read once while the document is recent. Reading them costs a
     * pass over every line with every pattern, and finding the bibliography inside that pass costs a
     * pass of its own, while more than a hundred rules read the same document through them. The
     * sources are a value, so a document read twice is remembered under the same key, and a lint run
     * holds one document.
     */
    private static final BoundedMemory<AuthorWording, Views> VIEWED = BoundedMemory.ofDocuments();

    /**
     * Copies the occurrence set that distinguishes this view from other readings of the same source.
     */
    public AuthorWording {
        excludedLines = excludedLines.map(Set::copyOf);
        quotations = Set.copyOf(new QuotationWording(quotations).withBlocks(source).evidence());
        titles = Set.copyOf(titles);
    }

    /**
     * Retains the source-only wording view for inputs without a native document model.
     *
     * @param source the source lines to read
     */
    public AuthorWording(DocumentSource source) {
        this(source, Optional.empty(), Set.of(), Set.of());
    }

    /**
     * Keeps written-source exclusions when reading an already masked language projection.
     *
     * @param parsed the assembled document and its native facts
     */
    public AuthorWording(ParsedDocument parsed) {
        this(
            parsed.wording().orElse(parsed.document().source()),
            Optional.of(exclusions(parsed)),
            new QuotationWording(parsed.document().source(), parsed.document().markup().bibliography())
                .withBlocks(parsed.document().source()).evidence(),
            titles(parsed.document().markup().bibliography())
        );
    }

    /**
     * Masks only bibliography metadata owned by the given native records, before the model is built.
     *
     * <p>The model is built with this view at hand, so the view is read from exactly what the parsed
     * document carries later and gives the same reading as the view read from that document.
     *
     * @param source       the expanded sources to read the wording of
     * @param records      the native bibliography ownership of the same parse
     * @param bibliography the bibliography entries the sources declare
     */
    public AuthorWording(DocumentSource source, List<SourceRecord> records, List<BibliographyEntry> bibliography) {
        this(
            source, Optional.of(metadata(records)),
            new QuotationWording(source, bibliography).evidence(),
            titles(bibliography)
        );
    }

    private static Set<String> titles(Collection<BibliographyEntry> bibliography) {
        return bibliography.stream()
            .flatMap(
                entry -> Stream.concat(
                    Stream.of(entry.fields().getOrDefault(CommonField.TITLE, "")),
                    entry.type().filter(type -> type == LegalType.EU_RULING).stream()
                        .map(_ -> entry.fields().getOrDefault(LegalField.CASE_NAME, ""))
                )
            )
            .filter(title -> !title.isBlank()).collect(Collectors.toUnmodifiableSet());
    }

    private static Set<Integer> exclusions(ParsedDocument parsed) {
        return parsed.wording().isPresent()
            ? new AuthorWording(
                parsed.document().source(), parsed.facts().sourceRecords(), parsed.document().markup().bibliography()
            ).excluded()
            : metadata(parsed.facts().sourceRecords());
    }

    private static Set<Integer> metadata(Collection<SourceRecord> records) {
        return records.stream()
            .flatMap(
                sourceRecord -> Stream.concat(
                    Stream.of(sourceRecord.position()), sourceRecord.fields().stream()
                        .flatMap(fields -> fields.metadataLines().stream())
                )
            ).collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Gives the sources with everything that is not author-written wording blanked out.
     *
     * @return the masked sources, line for line and column for column the sources they mask
     */
    public DocumentSource masked() {
        return this.views().masked();
    }

    /**
     * Exposes matching block-language wording under all the ordinary prose protections.
     *
     * @param language the block language whose paragraphs will be selected
     * @return same-position wording with citations, quotes, code and inline language spans protected
     */
    public DocumentSource masked(Language language) {
        Set<Integer> exposed = new LanguageMarks(this.source()).blocks().entrySet().stream()
            .filter(entry -> entry.getValue().equals(language.label()))
            .map(Map.Entry::getKey).collect(Collectors.toUnmodifiableSet());
        return viewsOf(this, exposed, false, QuotedReading.PUNCTUATED).masked();
    }

    /**
     * Keeps the author's own quotations in the wording without their quotation marks, for the checks
     * of single words and phrases.
     *
     * <p>The other views read the quote characters of a quotation in AsciiDoc quotation marks as
     * punctuation. Here the quotation marks are blanked whole, and the words between them are
     * protected like any other wording. A quotation a source the document cites holds exactly stays
     * blanked, because its words are not the author's to change.
     *
     * @return the protected author wording with the author's own quotations visible
     */
    public DocumentSource maskedWithQuotations() {
        return viewsOf(this, Set.of(), false, QuotedReading.OPENED).masked();
    }

    /**
     * Leaves the quotations in AsciiDoc quotation marks out of the wording, for the checks of the
     * grammar of the sentence around them.
     *
     * <p>A quotation is wording, yet the grammar of the sentence quoting it is not the grammar of the
     * quotation, and a quotation of someone else keeps the punctuation its source wrote. Here the words
     * of every quotation are blanked, while its quote characters stay as punctuation.
     *
     * @return the protected author wording with every quotation in AsciiDoc quotation marks blanked
     */
    public DocumentSource maskedWithoutQuotations() {
        return viewsOf(this, Set.of(), false, QuotedReading.MUTED).masked();
    }

    /**
     * Exposes inline language wording to document-wide checks of explicit acronym introductions.
     *
     * <p>Roles and delimiters become spaces after quotes, citations, code and other notation have
     * been protected. Native prose owners and source positions remain unchanged.
     *
     * @return protected author wording with inline language content visible
     */
    public DocumentSource maskedAcrossInlineLanguages() {
        return viewsOf(this, Set.of(), true, QuotedReading.PUNCTUATED).masked();
    }

    /**
     * Opens inline and unsupported language marks for checks with explicit notation exceptions.
     *
     * @param language the checking language whose whole blocks remain visible
     * @return same-position wording with foreign supported blocks, quotations and code protected
     */
    public DocumentSource maskedAcrossInlineLanguages(Language language) {
        Set<Integer> exposed = new LanguageMarks(this.source()).blocks().entrySet().stream()
            .filter(
                entry -> entry.getValue().equals(language.label())
                    || Stream.of(Language.values()).noneMatch(known -> known.label().equals(entry.getValue()))
            ).map(Map.Entry::getKey).collect(Collectors.toUnmodifiableSet());
        return viewsOf(this, exposed, true, QuotedReading.MUTED).masked();
    }

    /**
     * Exposes language-marked wording for the Polish legal expression list alone.
     *
     * <p>The caller supplies the written language projection, so paragraphs routed to another
     * supported language stay absent. Quotations, code, metadata and exact titles stay protected.
     *
     * @return same-position wording with language marks opened and quotations muted
     */
    public DocumentSource maskedAcrossLanguages() {
        return viewsOf(this, new LanguageMarks(this.source()).blocks().keySet(), true, QuotedReading.MUTED).masked();
    }

    /**
     * Opens inline language marks under the protections used by the legal expression list.
     *
     * @param text the original ordinary footnote body
     * @return same-position authored wording with quotations muted
     */
    public String inlineAcrossLanguages(String text) {
        return this.inline(text, new Exposure(true, QuotedReading.MUTED));
    }

    /**
     * Gives the one-based numbers of lines excluded from live markup discovery.
     *
     * <p>These are the lines masking blanks out whole rather than in part: a verbatim block and its
     * delimiters, a comment, an attribute entry, a block attribute list, and a bibliography entry. A
     * structure rule reads markup a wording rule leaves out, so it reads the lines themselves rather
     * than the masked text. Native quotation content remains live markup even though its wording
     * is protected in the masked view.
     *
     * @return the numbers of the lines that carry no live markup
     */
    public Set<Integer> excluded() {
        return this.views().excluded();
    }

    /**
     * Gives the masked sources as one text, with the line breaks they were written with kept.
     *
     * @return the text of the masked sources
     */
    public String text() {
        return this.masked().text();
    }

    /**
     * Retains quoted claim wording while masking footnotes and non-wording syntax.
     *
     * @return same-position claim text, independently of quotation wording exemptions
     */
    public String claimText() {
        return this.views().claims();
    }

    private Views views() {
        return VIEWED.recalled(this, wording -> viewsOf(wording, Set.of(), false, QuotedReading.PUNCTUATED));
    }

    private static Views viewsOf(
        AuthorWording wording, Set<Integer> exposed, boolean inlineLanguages, QuotedReading quotations
    ) {
        DocumentSource source = wording.source();
        Set<Integer> silent = wording.excludedIn();
        String[] footnotes = FootnoteMarkup.blanked(source, silent).split("\n", -1);
        Set<Integer> quotes = Stream.concat(
            new QuotationLines(source).lines().stream(),
            new LanguageMarks(source).blocks().keySet().stream().filter(position -> !exposed.contains(position))
        ).collect(Collectors.toUnmodifiableSet());
        String claims = IntStream.rangeClosed(1, source.count())
            .mapToObj(
                number -> silent.contains(number) ? blank(footnotes[number - 1]) : new InlineNotation(
                    footnotes[number - 1], false, QuotedReading.PUNCTUATED
                ).masked()
            ).collect(Collectors.joining("\n"));
        DocumentSource masked = new DocumentSource(
            IntStream.rangeClosed(1, source.count())
                .mapToObj(
                    number -> wording.line(
                        source.at(number), footnotes[number - 1], silent.contains(number) || quotes.contains(number),
                        new Exposure(inlineLanguages, quotations)
                    )
                ).toList()
        );
        return new Views(masked, silent, claims);
    }

    private Set<Integer> excludedIn() {
        Set<Integer> silent = this.silencedIn();
        return IntStream.rangeClosed(1, this.source().count())
            .filter(number -> silent.contains(number) || nonProseLine(this.source().at(number).text()))
            .boxed()
            .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Recognizes a complete comment, attribute, anchor or other non-prose source line.
     *
     * @param text the original source line
     * @return whether the line supplies no author-written wording
     */
    public static boolean nonProseLine(String text) {
        return WHOLE_LINE.stream().anyMatch(pattern -> pattern.matcher(text.stripLeading()).find());
    }

    private Set<Integer> silencedIn() {
        Collection<Integer> silent = new LinkedHashSet<>(new VerbatimRegions(this.source()).lines());
        silent.addAll(this.excludedLines().orElseGet(() -> new Bibliography(this.source()).lines()));
        return Set.copyOf(silent);
    }

    private SourceLine line(SourceLine written, String text, boolean whole, Exposure exposure) {
        return new SourceLine(
            written.path(), written.number(), whole ? blank(text) : this.inline(text, exposure)
        );
    }

    /**
     * Masks notation and evidenced excerpts inside an otherwise authored span.
     *
     * @param text the original inline text
     * @return the same-length wording with protected positions blanked
     */
    public String inline(String text) {
        return this.inline(text, new Exposure(false, QuotedReading.PUNCTUATED));
    }

    private String inline(String text, Exposure exposure) {
        QuotationWording quoted = new QuotationWording(this.quotations());
        String excerpted = quoted.masked(text);
        String shown = exposure.quotations() == QuotedReading.OPENED ? quoted.opened(excerpted) : quoted.marked(
            excerpted
        );
        return new TitleWording(this.titles()).masked(
            text, new InlineNotation(shown, exposure.inlineLanguages(), exposure.quotations()).masked()
        );
    }

    private static String blank(CharSequence text) {
        return text.toString().replaceAll("[^\n]", " ");
    }

    private record Views(DocumentSource masked, Set<Integer> excluded, String claims) {
    }

    /*
     * What a view shows besides the wording every view shows: the content of inline language spans,
     * and how it reads the quotations in AsciiDoc quotation marks.
     */
    private record Exposure(boolean inlineLanguages, QuotedReading quotations) {
    }
}
