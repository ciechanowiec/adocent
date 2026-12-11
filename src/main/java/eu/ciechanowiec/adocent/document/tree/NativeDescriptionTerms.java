package eu.ciechanowiec.adocent.document.tree;

import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.document.prose.ProseContext;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.DescriptionTerm;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.asciidoctor.ast.DescriptionList;
import org.asciidoctor.ast.ListItem;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.ast.Table;

/**
 * Original description-list term and delimiter locations from an already parsed document.
 *
 * <p>Descriptions can contain further blocks, lists and independent AsciiDoc cell documents.
 * Those descendants keep their own source contexts. A missing cursor or a source mismatch supplies
 * no term fact rather than a guessed location. The parser keeps any blanks written between a term
 * and its delimiter as part of the term, so they are dropped before the term is located.
 *
 * @param root    the native document or descendant being read
 * @param context its outer or independent cell source context
 */
record NativeDescriptionTerms(StructuralNode root, ProseContext context) {

    private static final Pattern DELIMITER = Pattern.compile("\\h*(:{2,})(?=\\h|$)");

    /**
     * Retains located terms, including terms inside quotations, descriptions and table cells.
     *
     * @return the native terms, with original delimiter locations
     */
    List<DescriptionTerm> all() {
        return within(this.root(), this.context()).toList();
    }

    private Stream<DescriptionTerm> terms(DescriptionList list) {
        return list.getItems().stream().flatMap(
            entry -> Stream.concat(
                entry.getTerms().stream().flatMap(term -> this.located(term).stream()),
                Optional.ofNullable(entry.getDescription()).stream()
                    .flatMap(description -> within(description, this.context()))
            )
        );
    }

    private static Stream<DescriptionTerm> within(StructuralNode node, ProseContext context) {
        if (node instanceof DescriptionList nested) {
            return new NativeDescriptionTerms(nested, context).terms(nested);
        }
        return Stream.concat(
            node.getBlocks().stream().flatMap(child -> within(child, context)),
            cells(node, context)
        );
    }

    private static Stream<DescriptionTerm> cells(StructuralNode node, ProseContext context) {
        if (!(node instanceof Table table)) {
            return Stream.empty();
        }
        TableCells cells = new TableCells(context);
        return cells.located(table).stream().flatMap(
            cell -> Optional.ofNullable(cell.node().getInnerDocument()).stream()
                .flatMap(inner -> within(inner, cells.inside(cell)))
        );
    }

    private Optional<DescriptionTerm> located(ListItem term) {
        String text = term.getSource().stripTrailing();
        return SourceRecords.position(term)
            .filter(position -> position <= this.context().spans().source().count())
            .filter(_ -> !text.contains("\n"))
            .flatMap(position -> this.located(term, position, text));
    }

    private Optional<DescriptionTerm> located(ListItem term, int position, String text) {
        SourceFragment fragment = this.context().spans().fragmentOf(term, List.of(text));
        return Optional.of(fragment)
            .filter(found -> found.firstLine() == position && found.raw().equals(text))
            .flatMap(found -> delimited(found, text));
    }

    private static Optional<DescriptionTerm> delimited(SourceFragment fragment, String text) {
        SourceLine written = fragment.source().at(fragment.firstLine());
        int after = fragment.firstColumn() - 1 + text.length();
        Matcher delimiter = DELIMITER.matcher(written.text()).region(after, written.text().length());
        if (!delimiter.lookingAt()) {
            return Optional.empty();
        }
        int column = delimiter.start(1) + 1;
        return Optional.of(
            new DescriptionTerm(
                text, fragment.firstLine(),
                new SourceSpan(written.path(), written.number(), column, written.number(), column)
            )
        );
    }
}
