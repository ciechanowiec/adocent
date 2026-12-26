package eu.ciechanowiec.adocent.document.wording;

import eu.ciechanowiec.adocent.document.bibliography.EntryBlock;
import eu.ciechanowiec.adocent.document.bibliography.SourceField;
import eu.ciechanowiec.adocent.document.bibliography.WrittenLine;
import eu.ciechanowiec.adocent.document.line.QuotationLines;
import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.parse.SourceFields;
import eu.ciechanowiec.adocent.facts.parse.SourceRecord;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Source fields, including titles, for rules that explicitly check authored metadata.
 *
 * @param parsed the language reading whose original language owns the metadata
 */
public record AuthoredSourceFields(ParsedDocument parsed) {

    /**
     * Opens titles and precisely owned fields while preserving syntax and uncertain field positions.
     *
     * @return the opt-in wording view with original source coordinates
     */
    public AuthorWording author() {
        AuthorWording ordinary = new AuthorWording(this.parsed());
        Set<Integer> uncertain = this.records().stream().flatMapToInt(this::uncertainLines)
            .boxed().collect(Collectors.toUnmodifiableSet());
        return new AuthorWording(
            this.source(), this.primary() ? Optional.of(uncertain) : ordinary.excludedLines(),
            ordinary.quotations(), Set.of()
        );
    }

    /**
     * Retains each proved field as an independent owner, including wrapped values.
     *
     * @return field fragments in their owning document language
     */
    public List<SourceFragment> located() {
        return this.records().stream().flatMap(sourceRecord -> sourceRecord.fields().stream())
            .flatMap(fields -> fields.values().stream()).filter(field -> !field.positions().isEmpty())
            .map(
                field -> new SourceFragment(
                    this.source(), field.positions().getFirst(), 1,
                    field.positions().getLast() - field.positions().getFirst() + 1,
                    this.source().at(field.positions().getLast()).text().length()
                )
            ).toList();
    }

    /**
     * Keeps native values when preprocessing prevents a precise source correspondence.
     *
     * @return unsubstituted field values carrying the owning record line for diagnostics
     */
    public List<SourceField> unlocated() {
        return this.records().stream().flatMap(
            sourceRecord -> sourceRecord.fields().stream().map(SourceFields::values).flatMap(List::stream)
                .filter(field -> field.positions().isEmpty())
                .map(field -> new SourceField(field.key(), field.value(), this.source().at(sourceRecord.position())))
        ).toList();
    }

    /*
     * Unlocated native values are checked once at their owner. Their written field run must stay
     * hidden from the ordinary-line pass even when a continuation mark obscured its native cursor.
     * Matching the retained value lines only protects that run. It establishes no diagnostic span.
     */
    private IntStream uncertainLines(SourceRecord sourceRecord) {
        return sourceRecord.fields().stream()
            .filter(fields -> fields.values().stream().anyMatch(field -> field.positions().isEmpty()))
            .flatMapToInt(fields -> this.uncertainLines(sourceRecord.position(), fields));
    }

    private IntStream uncertainLines(int position, SourceFields fields) {
        Set<String> values = fields.values().stream().flatMap(field -> field.value().lines())
            .map(String::strip).collect(Collectors.toUnmodifiableSet());
        int start = EntryBlock.field(this.source().at(position)).isPresent() ? position : position + 1;
        int end = this.parsed().document().body().paragraphs().stream()
            .mapToInt(paragraph -> paragraph.location().position()).filter(next -> next > position)
            .min().orElse(this.source().count() + 1);
        return IntStream.range(start, end)
            .takeWhile(number -> continuation(this.source().at(number), values));
    }

    private static boolean continuation(SourceLine line, Set<String> values) {
        String text = line.text().strip();
        boolean syntax = EntryBlock.continuing(line) || "+".equals(text) || text.startsWith("//");
        boolean value = !new WrittenLine(line).written() || values.contains(text);
        return syntax || value;
    }

    private List<SourceRecord> records() {
        Set<Integer> quoted = new QuotationLines(this.source()).lines();
        return this.parsed().facts().sourceRecords().stream().filter(_ -> this.primary())
            .filter(sourceRecord -> !quoted.contains(sourceRecord.position())).toList();
    }

    private boolean primary() {
        return this.parsed().document().language() == this.parsed().sourceLanguage();
    }

    private DocumentSource source() {
        return this.parsed().document().source();
    }
}
