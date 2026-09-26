package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.document.CrossReferences;
import eu.ciechanowiec.adocent.document.SourceFragment;
import eu.ciechanowiec.adocent.facts.BodyParagraph;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.ListGroup;
import eu.ciechanowiec.adocent.facts.ListMember;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.ReferenceScope;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Native paragraph and sibling-list scopes for reference checks, retained once per check.
 *
 * @param parsed     the parsed input
 * @param paragraphs complete native reference contexts
 */
record ReferenceParagraphs(ParsedDocument parsed, List<ReferenceParagraph> paragraphs) {

    private static final Pattern SEPARATORS = Pattern.compile("(?i)[\\s,;:.()]*(?:(?:and|or|i|lub)[\\s,;:.()]*)*");

    private static final Set<String> NAVIGATION_BLOCKS = Set.of("olist", "ulist", "paragraph");

    ReferenceParagraphs {
        paragraphs = List.copyOf(paragraphs);
    }

    ReferenceParagraphs(ParsedDocument parsed) {
        this(
            parsed, parsed.facts().structure().references().paragraphs().stream()
                .map(body -> paragraph(parsed.document(), body)).distinct().toList()
        );
    }

    List<ReferenceParagraph> all() {
        return this.paragraphs();
    }

    private static ReferenceParagraph paragraph(Document document, BodyParagraph body) {
        SourceFragment fragment = new SourceFragment(
            document.source(), body.position(), body.paragraph().span().startColumn(), body.lineCount(), body
                .lastColumn()
        );
        return new ReferenceParagraph(fragment, new CrossReferences(fragment.raw()).all());
    }

    /**
     * Distinguishes real reference-only lists from a single bare reference paragraph or cell.
     *
     * @param paragraph the reference source context
     * @return whether a native navigation list or clear inline enumeration owns it
     */
    boolean navigation(ReferenceParagraph paragraph) {
        boolean listed = this.group(paragraph).map(this::navigation).orElseGet(() -> paragraph.references().size() > 1);
        return onlyReferences(paragraph) && listed;
    }

    private boolean navigation(ListGroup group) {
        boolean supported = group.items().stream()
            .allMatch(member -> NAVIGATION_BLOCKS.containsAll(member.blockKinds()));
        boolean references = this.all().stream().filter(
            paragraph -> this.group(paragraph).filter(group::equals).isPresent()
        )
            .allMatch(ReferenceParagraphs::onlyReferences);
        return supported && references && this.groups().stream()
            .filter(child -> child.parent().filter(parent -> member(group, parent)).isPresent())
            .allMatch(this::navigation);
    }

    private static boolean member(ListGroup group, ListMember parent) {
        return group.items().stream().anyMatch(
            item -> item.position() == parent.position()
                && item.item().span().startColumn() == parent.item().span().startColumn()
        );
    }

    /**
     * Reads occurrence ownership without confusing repeated includes or neighboring cell lists.
     *
     * @param paragraph the native paragraph
     * @return the exact same-parent sibling group owning this occurrence
     */
    Optional<ListGroup> group(ReferenceParagraph paragraph) {
        return this.parsed().facts().structure().references().scopes().stream()
            .filter(
                scope -> scope.paragraphPosition() == paragraph.fragment().firstLine()
                    && scope.paragraphColumn() == paragraph.fragment().firstColumn()
            )
            .flatMap(scope -> this.groups().stream().filter(group -> matches(scope, group))).findFirst();
    }

    private List<ListGroup> groups() {
        return this.parsed().facts().structure().lists();
    }

    private static boolean matches(ReferenceScope scope, ListGroup group) {
        return scope.listPosition() == group.position()
            && scope.listColumn() == group.items().getFirst().item().span().startColumn();
    }

    private static boolean onlyReferences(ReferenceParagraph paragraph) {
        StringBuilder text = new StringBuilder(paragraph.fragment().raw());
        paragraph.references().forEach(
            reference -> text.replace(
                reference.start(), reference.end(), " ".repeat(reference.end() - reference.start())
            )
        );
        return !paragraph.references().isEmpty() && SEPARATORS.matcher(text).matches();
    }
}
