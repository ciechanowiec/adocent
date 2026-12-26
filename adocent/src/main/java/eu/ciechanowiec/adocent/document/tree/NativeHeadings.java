package eu.ciechanowiec.adocent.document.tree;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import eu.ciechanowiec.adocent.document.line.VerbatimRegions;
import eu.ciechanowiec.adocent.document.prose.AttributeText;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.parse.ParsedHeading;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.asciidoctor.ast.Section;
import org.asciidoctor.ast.StructuralNode;

/**
 * Native section ownership and inline title rendering from the existing parse.
 *
 * @param source     expanded source lines
 * @param root       the already parsed root
 * @param attributes the resolved native attributes
 */
@SuppressFBWarnings(
    justification = "The root is the live node of the parsed document, which readers walk in place and none can copy",
    value = "EI_EXPOSE_REP"
)
public record NativeHeadings(DocumentSource source, StructuralNode root, Map<String, String> attributes) {

    public NativeHeadings {
        attributes = Map.copyOf(attributes);
    }

    /**
     * Captures the title and actual sections without walking into examples or cell documents.
     *
     * @return the headings in source order
     */
    public List<ParsedHeading> all() {
        return Stream.concat(this.title().stream(), sections(this.root())).toList();
    }

    private Optional<ParsedHeading> title() {
        Set<Integer> excluded = new VerbatimRegions(this.source()).lines();
        AttributeText expanded = new AttributeText(this.attributes());
        String declared = this.attributes().getOrDefault("doctitle", "");
        int body = this.root().getBlocks().stream().flatMap(node -> SourceRecords.position(node).stream())
            .mapToInt(Integer::intValue).min().orElse(this.source().count() + 1);
        List<Integer> positions = IntStream.range(1, body)
            .filter(position -> !excluded.contains(position))
            .filter(position -> this.source().at(position).text().matches("^=\\s+\\S.*"))
            .filter(
                position -> expanded.filled(this.source().at(position).text().replaceFirst("^=\\s+", ""))
                    .equals(declared)
            ).boxed().toList();
        return Optional.ofNullable(this.root().getTitle())
            .filter(title -> !title.isBlank())
            .filter(_ -> positions.size() == 1)
            .map(title -> new ParsedHeading(positions.getFirst(), title, Optional.empty(), false, Optional.empty()));
    }

    private static Stream<ParsedHeading> sections(StructuralNode parent) {
        return parent.getBlocks().stream().filter(node -> "section".equals(node.getContext()))
            .flatMap(node -> Stream.concat(heading(node).stream(), sections(node)));
    }

    private static Optional<ParsedHeading> heading(StructuralNode node) {
        return SourceRecords.position(node).flatMap(
            position -> Optional.ofNullable(node.getTitle())
                .map(
                    title -> new ParsedHeading(
                        position, title, Optional.ofNullable(node.getId()),
                        node instanceof Section section
                            && "appendix".equals(section.getSectionName()),
                        node.isReftext() ? Optional.ofNullable(node.getReftext()) : Optional.empty()
                    )
                )
        );
    }
}
