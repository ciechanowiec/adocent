package eu.ciechanowiec.adocent.convert.tree;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.convert.rendering.ConversionResources;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.asciidoctor.ast.Block;
import org.asciidoctor.ast.Cursor;
import org.asciidoctor.ast.Document;
import org.asciidoctor.ast.Section;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.extension.Treeprocessor;

/**
 * Export-only section removal and citation preparation in the native tree.
 *
 * <p>Source locations identify the configured heading before inline substitutions, including in
 * included files. Removing the section before rendering also removes its table-of-contents entry.
 * The configured HTML footer may belong to that section in the native tree, so it is retained.
 */
public final class ExportTree extends Treeprocessor {

    private static final String PASSTHROUGH = "++++";

    private final CitationTree citations;

    private final Path root;

    private final Set<SourceLine> headings;

    private final Optional<String> footer;

    /**
     * Prepares the export tree of one conversion.
     *
     * @param citations the citation display repair the tree applies
     * @param resources the resources of the conversion, which name the configured fragments
     * @param parsed    the parsed document the configuration is resolved for
     */
    public ExportTree(CitationTree citations, ConversionResources resources, ParsedDocument parsed) {
        this.citations = citations;
        this.root = resources.repository().root();
        EffectiveConfiguration configuration = new EffectiveConfiguration(
            resources.configured().configuration(), new RuleCatalog(), parsed.document().language()
        );
        Optional<String> heading = configuration.fragment("about").flatMap(text -> text.lines().findFirst());
        this.headings = resources.configured().includeAbout() ? Set.of()
            : parsed.document().source().lines().stream()
                .filter(line -> heading.filter(line.text().stripTrailing()::equals).isPresent())
                .collect(Collectors.toUnmodifiableSet());
        this.footer = configuration.fragment("htmlFooter").map(
            text -> text.lines().dropWhile(line -> !PASSTHROUGH.equals(line)).skip(1)
                .takeWhile(line -> !PASSTHROUGH.equals(line)).collect(Collectors.joining("\n"))
        );
    }

    @Override
    public Document process(Document document) {
        List<StructuralNode> retained = document.getBlocks().stream()
            .flatMap(node -> this.excluded(node) ? this.footerIn(node) : Stream.of(node)).toList();
        document.getBlocks().clear();
        document.getBlocks().addAll(retained);
        ParagraphHeaderTree.mark(document);
        return this.citations.process(document);
    }

    private boolean excluded(StructuralNode node) {
        return node instanceof Section && node.getLevel() == 1
            && Optional.ofNullable(node.getSourceLocation()).filter(this::configuredHeading).isPresent();
    }

    private boolean configuredHeading(Cursor location) {
        return Optional.ofNullable(location.getFile()).map(Path::of).map(Path::toAbsolutePath)
            .filter(
                file -> this.headings.stream().anyMatch(
                    line -> line.number() == location.getLineNumber()
                        && this.root.resolve(line.path()).normalize().equals(file.normalize())
                )
            ).isPresent();
    }

    private Stream<StructuralNode> footerIn(StructuralNode node) {
        return node.getBlocks().stream().flatMap(
            child -> child instanceof Section ? this.footerIn(child)
                : Stream.of(child).filter(this::isFooter)
        );
    }

    private boolean isFooter(StructuralNode node) {
        return node instanceof Block block && "pass".equals(node.getContext())
            && this.footer.filter(block.getSource()::equals).isPresent();
    }
}
