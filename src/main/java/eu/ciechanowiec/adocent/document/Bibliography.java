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
 * which is a shape nothing else in the document has, so an entry is found by that shape rather than
 * by first finding the section it is written in. The fields written under an entry follow it until a
 * line appears that is neither blank, nor a block attribute, nor a field of its own.
 *
 * @param source  the expanded sources the entries are read from
 * @param anchors the anchors declared anywhere in the document
 */
record Bibliography(DocumentSource source, List<Anchor> anchors) {

    private static final Pattern ENTRY = Pattern.compile(
        "^\\.\\s*\\[\\[([\\p{Alnum}_][\\p{Alnum}_:.-]*),\\s*([^]]*)]]\\s*_?(.*?)_?\\s*$"
    );

    private static final Pattern FIELD = Pattern.compile("^([^:]{1,64}?)::\\s*(.*)$");

    private static final Pattern ATTRIBUTE = Pattern.compile("^\\[.*]$");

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

    private List<Integer> entryLines() {
        return IntStream.rangeClosed(1, this.source().count())
            .boxed()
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
            head.group(2).strip(),
            fields,
            classOf(fields.keySet()),
            Optional.ofNullable(fields.get("Type")),
            Optional.ofNullable(fields.get("Status")),
            this.source().spanIn(number, 1, Math.max(1, this.source().at(number).text().length()))
        );
    }

    private List<Integer> fieldLines(int number) {
        return IntStream.rangeClosed(number + 1, this.source().count())
            .boxed()
            .takeWhile(line -> continuing(this.source().at(line).text().strip()))
            .filter(line -> FIELD.matcher(this.source().at(line).text().strip()).matches())
            .toList();
    }

    private Map<String, String> fields(int number) {
        return this.fieldLines(number).stream()
            .map(line -> FIELD.matcher(this.source().at(line).text().strip()))
            .filter(Matcher::matches)
            .collect(
                Collectors.collectingAndThen(
                    Collectors.toMap(
                        field -> field.group(1).strip(),
                        field -> field.group(2).strip(),
                        (_, repeated) -> repeated,
                        LinkedHashMap::new
                    ),
                    Collections::unmodifiableMap
                )
            );
    }

    private static boolean continuing(CharSequence text) {
        return text.isEmpty() || ATTRIBUTE.matcher(text).matches() || FIELD.matcher(text).matches();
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
