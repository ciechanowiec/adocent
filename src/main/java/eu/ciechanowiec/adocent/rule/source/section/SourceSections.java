package eu.ciechanowiec.adocent.rule.source.section;

import eu.ciechanowiec.adocent.facts.message.SourceLocatorMessage;
import eu.ciechanowiec.adocent.rule.source.locator.LineAddress;
import eu.ciechanowiec.adocent.rule.source.locator.LocatorPlace;
import eu.ciechanowiec.adocent.rule.source.locator.Worded;
import eu.ciechanowiec.adocent.rule.source.markup.DocumentParagraph;
import eu.ciechanowiec.adocent.rule.source.search.ArchiveKind;
import eu.ciechanowiec.adocent.rule.source.search.SourceLines;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The sections of an archived editable document, measured against a locator naming one.
 *
 * <p>The sections are the ones the document marks itself: a word-processed document by the outline
 * level of a paragraph or of its style, an open-format text by its heading elements. A heading
 * formatted by hand to look like one is ordinary text, and a number the document's list numbering
 * shows beside a heading is not text of the heading at all, so neither is read as a heading or as its
 * number.
 *
 * <p>The paragraphs of the body are laid end to end and collapsed exactly as the whole-file search
 * collapses them, so the text of a section is a stretch of the text the quote was found in. The notes
 * a word-processed document keeps apart from its body belong to no section.
 *
 * @param paragraphs the paragraphs of the body holding any text, collapsed
 * @param headings   the headings, in the order they are written
 * @param written    the original body paragraphs, retaining boundaries and readable superscripts
 */
public record SourceSections(SourceLines paragraphs, List<SectionHeading> headings, String written) {

    private static final char APART = '\f';

    private static final String ODT = ".odt";

    private static final int SHOWN = 3;

    private static final Pattern SPACE = Pattern.compile("\\s+");

    private static final String NOTHING = "";

    public SourceSections {
        headings = List.copyOf(headings);
    }

    /**
     * Says whether a file is read by its sections.
     *
     * @param file the archived file
     * @return whether it is a word-processed document or an open-format text
     */
    public static boolean headed(Path file) {
        return ArchiveKind.of(file) == ArchiveKind.WORD
            || file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(ODT);
    }

    /**
     * Lays out the sections of the paragraphs of a body.
     *
     * <p>A paragraph holding no text is left out, as it is left out of the text of the document, so
     * it neither opens nor ends a section. A form feed cannot be written in the markup the paragraphs
     * are read from, so it sets the paragraphs apart without being mistaken for text of one.
     *
     * @param paragraphs the paragraphs, in the order they are written
     * @param styles     the paragraph styles that make a paragraph a heading
     * @return the sections
     */
    public static SourceSections of(List<DocumentParagraph> paragraphs, HeadingStyles styles) {
        List<DocumentParagraph> written = paragraphs.stream()
            .filter(paragraph -> !paragraph.text().isBlank())
            .toList();
        int[] levels = written.stream()
            .mapToInt(paragraph -> paragraph.level().or(() -> paragraph.style().flatMap(styles::level)).orElse(0))
            .toArray();
        List<SectionHeading> headings = new ArrayList<>();
        Deque<SectionHeading> open = new ArrayDeque<>();
        for (int index = 0; index < written.size(); index++) {
            int level = levels[index];
            if (level > 0) {
                closed(open, headings, level, index);
                String name = SectionAddress.collapsed(written.get(index).name());
                open.push(new SectionHeading(index + 1, 0, level, name));
            }
        }
        closed(open, headings, 1, written.size());
        headings.sort(Comparator.comparingInt(SectionHeading::first));
        String laid = written.stream().map(DocumentParagraph::text).collect(Collectors.joining(String.valueOf(APART)));
        return new SourceSections(SourceLines.split(laid, APART), headings, laid);
    }

    /*
     * A heading of a given level ends every open section of that level or a lower one, each on the
     * paragraph before it.
     */
    private static void closed(Deque<SectionHeading> open, List<SectionHeading> headings, int level, int before) {
        while (!open.isEmpty() && open.peek().level() >= level) {
            SectionHeading ended = open.pop();
            headings.add(new SectionHeading(ended.first(), before, ended.level(), ended.name()));
        }
    }

    /**
     * Measures a quote against the section a locator names.
     *
     * @param address the section the locator names
     * @param quote   the quote, collapsed as the paragraphs are
     * @param written the locator as it was written
     * @param path    the archive path of the document, as the entry writes it
     * @return what is wrong with the locator, absent when it leads to the quote or is not assessed
     */
    public Optional<Worded> fault(SectionAddress address, String quote, String written, String path) {
        List<SectionHeading> named = this.named(address);
        return named.isEmpty() ? this.nowhere(address, written, path) : this.misplaced(named, quote, written, path);
    }

    /*
     * A quote that no named section carries is reported only when the body carries it somewhere, since
     * a quote standing in a note of a word-processed document alone stands in no section at all, and
     * only when some place of it is not a clause typed as part of a named section.
     */
    private Optional<Worded> misplaced(List<SectionHeading> named, String quote, String written, String path) {
        return Optional.of(named)
            .filter(sections -> sections.stream().noneMatch(section -> this.carries(section, quote)))
            .map(_ -> this.paragraphs().spans(quote))
            .filter(spans -> !spans.isEmpty() && !this.clauses(named, spans))
            .map(this::places)
            .map(
                places -> places.isEmpty() ? Worded.of(SourceLocatorMessage.SECTION_SCATTERED, written, path)
                    : Worded.of(SourceLocatorMessage.SECTION_ELSEWHERE, written, path, Worded.listed(places))
            );
    }

    /*
     * A name no heading carries is said to name no section only when it is a plain name the body does
     * not mention either.
     */
    private Optional<Worded> nowhere(SectionAddress address, String written, String path) {
        return Optional.of(address)
            .filter(SectionAddress::plain)
            .filter(plain -> !this.mentions(plain.name()))
            .map(plain -> Worded.of(SourceLocatorMessage.SECTION_NONE, written, path, plain.name()));
    }

    /*
     * The headings known by the name or number exactly as written, and only when there are none, the
     * ones known by it in another letter case.
     */
    private List<SectionHeading> named(SectionAddress address) {
        List<SectionHeading> exact = this.headings().stream().filter(heading -> heading.named(address, true)).toList();
        return exact.isEmpty()
            ? this.headings().stream().filter(heading -> heading.named(address, false)).toList()
            : exact;
    }

    private boolean carries(SectionHeading section, String quote) {
        return this.paragraphs().carries(quote, new LineAddress(section.first(), section.last()));
    }

    /*
     * Whether the body mentions a name anywhere, in any letter case and whatever spaces stand in it,
     * since an open-format text sets pieces of one word apart with a space where their format changes.
     */
    private boolean mentions(String name) {
        return bare(this.paragraphs().collapsed()).contains(bare(name));
    }

    private static String bare(String text) {
        return SPACE.matcher(text).replaceAll(NOTHING).toLowerCase(Locale.ROOT);
    }

    /*
     * Whether every place of the quote is a section whose typed number continues the typed number of a
     * named section, as clause 9.3(a) continues clause 9.3 when a document heads both at one level.
     */
    private boolean clauses(Collection<SectionHeading> named, Collection<LineAddress> spans) {
        List<String> numbers = named.stream().map(SectionHeading::number).flatMap(Optional::stream).toList();
        return !numbers.isEmpty() && spans.stream()
            .map(this::innermost)
            .allMatch(place -> place.filter(heading -> numbers.stream().anyMatch(heading::continues)).isPresent());
    }

    private Optional<SectionHeading> innermost(LineAddress span) {
        return this.headings().stream().filter(heading -> heading.holds(span)).reduce((_, inner) -> inner);
    }

    /*
     * The innermost section holding each span whole, each section once, as many as a message can name.
     */
    private List<LocatorPlace> places(Collection<LineAddress> spans) {
        return spans.stream()
            .map(this::innermost)
            .flatMap(Optional::stream)
            .map(SectionHeading::described)
            .distinct()
            .limit(SHOWN)
            .toList();
    }
}
