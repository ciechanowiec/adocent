package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.document.inline.CrossReferences;
import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.parse.BodyParagraph;
import eu.ciechanowiec.adocent.facts.parse.ListGroup;
import eu.ciechanowiec.adocent.facts.parse.ListMember;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Native paragraph and sibling-list scopes for reference checks, retained once per check.
 *
 * @param parsed     the parsed input
 * @param paragraphs complete native reference contexts
 * @param owners     the sibling-list group owning each paragraph, keyed by the paragraph's first line and column
 */
record ReferenceParagraphs(
    ParsedDocument parsed, List<ReferenceParagraph> paragraphs, Map<SourcePlace, ListGroup> owners
) {

    private static final Pattern SEPARATORS = Pattern.compile("(?i)[\\s,;:.()]*(?:(?:and|or|i|lub)[\\s,;:.()]*)*");

    /*
     * A link to another page, written as a macro or as a bare address, which a list of section links
     * may hold beside its cross-references, as a table of contents ends with a link to a later page.
     */
    private static final Pattern LINK = Pattern.compile(
        "(?:link:[^\\s\\[]*|(?:https?|ftp|mailto):[^\\s\\[]*)\\[[^]]*]|https?://[^\\s\\[]+"
    );

    private static final Set<String> NAVIGATION_BLOCKS = Set.of("olist", "ulist", "paragraph");

    ReferenceParagraphs {
        paragraphs = List.copyOf(paragraphs);
        owners = Map.copyOf(owners);
    }

    ReferenceParagraphs(ParsedDocument parsed) {
        this(
            parsed, parsed.facts().structure().references().paragraphs().stream()
                .map(body -> paragraph(parsed.document(), body)).distinct().toList(),
            owners(parsed)
        );
    }

    /*
     * Every rule asks for the group of every paragraph, and the group of a list asks the same of every
     * paragraph again, so the owning groups are matched once here rather than on every question.
     */
    private static Map<SourcePlace, ListGroup> owners(ParsedDocument parsed) {
        Map<SourcePlace, ListGroup> lists = parsed.facts().structure().lists().stream().collect(
            Collectors.toMap(
                group -> new SourcePlace(group.position(), group.items().getFirst().item().span().startColumn()),
                group -> group, (first, _) -> first
            )
        );
        return parsed.facts().structure().references().scopes().stream().flatMap(
            scope -> Optional.ofNullable(lists.get(new SourcePlace(scope.listPosition(), scope.listColumn())))
                .map(group -> Map.entry(new SourcePlace(scope.paragraphPosition(), scope.paragraphColumn()), group))
                .stream()
        ).collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (first, _) -> first));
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
        ).allMatch(paragraph -> onlyReferences(paragraph) || onlyLink(paragraph));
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
        return Optional.ofNullable(
            this.owners().get(new SourcePlace(paragraph.fragment().firstLine(), paragraph.fragment().firstColumn()))
        );
    }

    private List<ListGroup> groups() {
        return this.parsed().facts().structure().lists();
    }

    private static boolean onlyLink(ReferenceParagraph paragraph) {
        String raw = paragraph.fragment().raw();
        return paragraph.references().isEmpty() && LINK.matcher(raw).find()
            && SEPARATORS.matcher(LINK.matcher(raw).replaceAll(" ")).matches();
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
