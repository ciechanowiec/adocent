package eu.ciechanowiec.adocent.document.tree;

import eu.ciechanowiec.adocent.document.bibliography.EntryBlock;
import eu.ciechanowiec.adocent.document.bibliography.SourceField;
import eu.ciechanowiec.adocent.document.bibliography.WrittenLine;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.parse.SourceFieldValue;
import eu.ciechanowiec.adocent.facts.parse.SourceFields;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.asciidoctor.ast.DescriptionList;
import org.asciidoctor.ast.DescriptionListEntry;
import org.asciidoctor.ast.ListItem;

/**
 * Actual description-list content, retained independently of physical cursor certainty.
 *
 * @param source the expanded sources
 * @param list   the native source description list
 * @param extent the proved source-record extent
 */
record ParsedSourceFields(DocumentSource source, DescriptionList list, SourceRecordLines extent) {

    /**
     * Preserves every native term and value even when original positions cannot be proved.
     *
     * @return the established record and its independent location/layout evidence
     */
    SourceFields read() {
        boolean located = !this.extent().preprocessed() && this.list().getItems().stream()
            .flatMap(entry -> entry.getTerms().stream()).allMatch(term -> this.position(term).isPresent());
        List<SourceFieldValue> values = this.list().getItems().stream()
            .flatMap(entry -> entry.getTerms().stream().map(term -> this.value(term, entry, located))).toList();
        List<Integer> metadata = Stream.concat(
            this.extent().metadata().stream(),
            values.stream().flatMap(value -> value.positions().stream())
        ).distinct().sorted().toList();
        return new SourceFields(
            values.stream().findFirst().flatMap(value -> value.positions().stream().findFirst()),
            "horizontal".equals(this.list().getStyle()) && this.list().hasRole("source-fields"), values, metadata
        );
    }

    private SourceFieldValue value(ListItem term, DescriptionListEntry entry, boolean located) {
        Optional<ListItem> description = Optional.ofNullable(entry.getDescription());
        String value = term.equals(entry.getTerms().getLast())
            ? description.map(ListItem::getSource).orElse("").strip() : "";
        Optional<Integer> position = this.position(term).filter(_ -> located);
        Optional<Boolean> layout = nativeLayout(term, entry, value);
        return position.map(number -> this.placed(number, entry, value, layout))
            .orElseGet(() -> new SourceFieldValue(List.of(), term.getSource(), value, layout));
    }

    private SourceFieldValue placed(int position, DescriptionListEntry entry, String value, Optional<Boolean> layout) {
        SourceField field = EntryBlock.field(this.source().at(position)).orElseThrow();
        Optional<ListItem> description = Optional.ofNullable(entry.getDescription());
        Optional<List<Integer>> lines = description.filter(_ -> entry.getTerms().size() == 1)
            .flatMap(SourceRecords::position)
            .map(start -> this.lines(start, value, position)).orElseGet(() -> Optional.of(List.of()));
        boolean inline = description.flatMap(SourceRecords::position).map(line -> line == position).orElse(true);
        boolean plain = description.map(node -> node.getBlocks().isEmpty()).orElse(true);
        boolean oneLine = inline && plain && lines.isPresent() && field.value().equals(value);
        return new SourceFieldValue(
            Stream.concat(Stream.of(position), lines.stream().flatMap(List::stream)).distinct().toList(),
            field.key(), value, layout.or(() -> lines.map(_ -> oneLine))
        );
    }

    private static Optional<Boolean> nativeLayout(ListItem term, DescriptionListEntry entry, String value) {
        Optional<ListItem> description = Optional.ofNullable(entry.getDescription());
        boolean shared = entry.getTerms().size() > 1 || value.contains("\n");
        boolean attached = description.map(node -> !node.getBlocks().isEmpty()).orElse(false);
        boolean separate = SourceRecords.position(term).flatMap(
            position -> description.flatMap(SourceRecords::position).map(found -> !found.equals(position))
        ).orElse(false);
        return shared || attached || separate ? Optional.of(false) : Optional.empty();
    }

    private Optional<Integer> position(ListItem term) {
        return SourceRecords.position(term).filter(position -> position <= this.source().count())
            .filter(
                position -> EntryBlock.field(this.source().at(position))
                    .filter(field -> field.key().equals(term.getSource())).isPresent()
            );
    }

    private Optional<List<Integer>> lines(int start, String value, int term) {
        List<String> text = value.lines().toList();
        List<Integer> positions = IntStream.range(start, this.extent().end()).boxed()
            .filter(number -> !this.source().at(number).text().stripLeading().startsWith("//"))
            .filter(number -> new WrittenLine(this.source().at(number)).written())
            .limit(text.size()).toList();
        boolean matches = positions.size() == text.size() && IntStream.range(0, text.size())
            .allMatch(index -> this.written(positions.get(index), term).strip().equals(text.get(index).strip()));
        return Optional.of(positions).filter(_ -> matches);
    }

    private String written(int position, int term) {
        return position == term ? EntryBlock.field(this.source().at(position)).orElseThrow().value()
            : this.source().at(position).text();
    }
}
