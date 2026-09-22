package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.Anchor;
import eu.ciechanowiec.adocent.api.Footnote;
import eu.ciechanowiec.adocent.api.Reference;
import eu.ciechanowiec.adocent.api.SourceSpan;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The anchors, cross references and footnotes written inline in a document.
 *
 * <p>None of these is a node of the parsed tree: the parser records an anchor in a catalog without a
 * place, drops a cross reference into converted output, and holds a footnote only once the document
 * is converted. All three are therefore read from the retained sources, which is also what keeps a
 * finding about one of them pointing at the file, line and column it was written at.
 *
 * @param scan the sweep of the sources the markup is read from
 */
record InlineMarkup(SourceScan scan) {

    private static final Pattern CROSS_REFERENCE = Pattern.compile("<<([^,>]+)(?:,([^>]*))?>>");

    private static final Pattern REFERENCE_MACRO = Pattern.compile("xref:([^\\[\\s]+)\\[([^]]*)]");

    private static final Pattern FOOTNOTE = Pattern.compile(
        "footnote:([\\p{Alnum}_][\\p{Alnum}_.-]*)\\[((?:\\\\.|[^]\\\\])*)]"
    );

    private static final Comparator<SourceSpan> ORDER = Comparator.comparingInt(SourceSpan::startLine).thenComparingInt(
        SourceSpan::startColumn
    );

    /**
     * Gives every anchor the document declares.
     *
     * @return the anchors, in the order they are written
     */
    List<Anchor> anchors() {
        return new SourceContexts(this.scan().source()).lines().stream()
            .filter(context -> context.block() == MarkupBlock.PROSE)
            .flatMap(context -> new AnchorDeclarations(context.written()).all().stream())
            .flatMap(declaration -> declaration.anchor().stream()).toList();
    }

    /**
     * Gives every cross reference the document makes, in either of the two forms it may be written in.
     *
     * @param declared the anchor IDs the document declares, against which each reference is resolved
     * @return the references, in the order they are written
     */
    List<Reference> references(Collection<String> declared) {
        return Stream.concat(
            this.scan().withoutPassthrough().found(CROSS_REFERENCE, (match, span) -> reference(match, span, declared))
                .stream(),
            this.scan().withoutPassthrough().found(REFERENCE_MACRO, (match, span) -> reference(match, span, declared))
                .stream()
        ).sorted(Comparator.comparing(Reference::span, ORDER)).toList();
    }

    /**
     * Gives every footnote the document writes, the ones reusing an earlier footnote included.
     *
     * @return the footnotes, in the order they are written
     */
    List<Footnote> footnotes() {
        return this.scan().found(FOOTNOTE, InlineMarkup::footnote);
    }

    private static Footnote footnote(MatchResult match, SourceSpan span) {
        String body = match.group(2);
        return new Footnote(
            match.group(1),
            text(match),
            body.isEmpty(),
            CROSS_REFERENCE.matcher(body).results().map(cited -> cited.group(1).strip()).toList(),
            span
        );
    }

    private static Reference reference(MatchResult match, SourceSpan span, Collection<String> declared) {
        String target = match.group(1).strip();
        String identifier = target.startsWith("#") ? target.substring(1) : target;
        return new Reference(target, text(match), declared.contains(identifier), span);
    }

    private static Optional<String> text(MatchResult match) {
        return Optional.ofNullable(match.group(2)).map(String::strip).filter(read -> !read.isEmpty());
    }
}
