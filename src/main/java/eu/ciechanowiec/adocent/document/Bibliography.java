package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.Anchor;
import eu.ciechanowiec.adocent.api.BibliographyEntry;
import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.SourceClass;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The bibliography entries a document writes.
 *
 * <p>An entry is a numbered list item that declares an anchor and repeats its own reference label,
 * and it is written in the bibliography section rather than anywhere the document pleases. Body
 * prose writes that same shape whenever it opens a numbered definition with an anchor, so the
 * section is found first and the shape is read only inside it. The fields written under an entry
 * follow it until a line appears that is neither blank, nor a block attribute, nor a field of its
 * own.
 *
 * @param source  the expanded sources the entries are read from
 * @param anchors the anchors declared anywhere in the document
 */
record Bibliography(DocumentSource source, List<Anchor> anchors) {

    private static final Pattern ENTRY = Pattern.compile(
        "^\\.\\s*\\[\\[([\\p{Alnum}_][\\p{Alnum}_:.-]*)(?:,\\s*([^]]*))?]]\\s*_?(.*?)_?\\s*$"
    );

    private static final List<Map.Entry<SourceClass, List<String>>> CLASSES = List.of(
        Map.entry(SourceClass.ARCHIVED_FILE, List.of("Archived as", "SHA-256")),
        Map.entry(SourceClass.REQUEST, List.of("Request of", "By")),
        Map.entry(SourceClass.NOT_ARCHIVABLE, List.of("Not archived")),
        Map.entry(SourceClass.WEB_SOURCE, List.of("URL", "Accessed"))
    );

    /**
     * Copies the anchors so that the entries stay the entries they were read against.
     */
    Bibliography {
        anchors = List.copyOf(anchors);
    }

    @Override
    public List<Anchor> anchors() {
        return List.copyOf(this.anchors);
    }

    /**
     * Gives every bibliography entry the document writes.
     *
     * @return the entries, in the order they are written
     */
    List<BibliographyEntry> all() {
        return this.entryLines().stream()
            .flatMap(number -> this.head(number).map(head -> this.entry(number, head)).stream())
            .toList();
    }

    /**
     * Gives the lines of the sources that the entries and their fields are written on.
     *
     * @return the one-based numbers of those lines
     */
    Set<Integer> lines() {
        return this.entryLines().stream()
            .flatMap(number -> Stream.concat(Stream.of(number), this.fieldLines(number).stream()))
            .collect(Collectors.toUnmodifiableSet());
    }

    /*
     * An entry written inside a listing, a literal or a comment block is an example of the notation
     * rather than a source this document rests on, so the lines of those blocks are left out, and so
     * is every line the bibliography section does not reach. The section is found once, because
     * finding it reads the whole document, and the lines under its heading are the ones read for
     * entries.
     */
    private List<Integer> entryLines() {
        Set<Integer> verbatim = new VerbatimRegions(this.source()).lines();
        return new SourcesSection(this.source())
            .heading()
            .map(
                heading -> IntStream.range(this.source().lines().indexOf(heading) + 1, this.source().count())
                    .map(index -> index + 1)
            )
            .orElseGet(IntStream::empty)
            .boxed()
            .filter(number -> !verbatim.contains(number))
            .filter(number -> this.head(number).isPresent())
            .toList();
    }

    private Optional<MatchResult> head(int number) {
        Matcher written = ENTRY.matcher(this.source().at(number).text());
        return Stream.of(written).filter(Matcher::matches).map(Matcher::toMatchResult).findFirst();
    }

    private BibliographyEntry entry(int number, MatchResult head) {
        Map<String, String> fields = this.fields(number);
        return new BibliographyEntry(
            this.anchor(head.group(1), number),
            Optional.ofNullable(head.group(2)).map(String::strip).orElse(""),
            fields,
            classOf(fields.keySet()),
            Optional.ofNullable(fields.get("Type")),
            Optional.ofNullable(fields.get("Status")),
            this.source().spanIn(number, 1, Math.max(1, this.source().at(number).text().length()))
        );
    }

    private List<Integer> fieldLines(int number) {
        return new EntryBlock(this.source(), number)
            .fields()
            .stream()
            .map(field -> field.line().number())
            .toList();
    }

    private Map<String, String> fields(int number) {
        return new EntryBlock(this.source(), number)
            .fields()
            .stream()
            .collect(
                Collectors.collectingAndThen(
                    Collectors.toMap(
                        SourceField::key,
                        SourceField::value,
                        (_, repeated) -> repeated,
                        LinkedHashMap::new
                    ),
                    Collections::unmodifiableMap
                )
            );
    }

    private static SourceClass classOf(Collection<String> labels) {
        return CLASSES.stream()
            .filter(declared -> labels.containsAll(declared.getValue()))
            .map(Map.Entry::getKey)
            .findFirst()
            .orElse(SourceClass.UNCLASSIFIED);
    }

    private Anchor anchor(String declared, int number) {
        return this.anchors().stream()
            .filter(found -> found.id().equals(declared))
            .findFirst()
            .orElseGet(() -> new Anchor(declared, Optional.empty(), this.source().spanIn(number, 1, 1)));
    }
}
