package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Exact inline excerpts supported by quotations or source titles already present in this document.
 *
 * @param evidence the explicitly quoted or titled originals available locally
 */
public record QuotationWording(Set<String> evidence) {

    private static final Pattern INLINE = Pattern.compile("\"([^\"\n]+)\"");

    /**
     * Copies the available originals.
     */
    public QuotationWording {
        evidence = Set.copyOf(evidence);
    }

    /**
     * Reads already declared citation and title originals from one document.
     *
     * @param source       the expanded sources supplying the original wording
     * @param bibliography the bibliography entries those sources declare
     */
    public QuotationWording(DocumentSource source, List<BibliographyEntry> bibliography) {
        this(cited(source, bibliography));
    }

    /**
     * Collects explicitly delimited citation payloads resolving to bibliography entries.
     *
     * @param source       the expanded sources supplying the citations
     * @param bibliography the bibliography entries those sources declare
     * @return the exact payloads and declared source titles
     */
    private static Set<String> cited(DocumentSource source, List<BibliographyEntry> bibliography) {
        String written = source.text();
        Set<String> sources = bibliography.stream()
            .map(entry -> entry.anchor().id()).collect(Collectors.toUnmodifiableSet());
        Set<Integer> excluded = new AuthorWording(source).excluded();
        Stream<String> citations = FootnoteMarkup.in(source, excluded).stream()
            .map(note -> new CitationBody(written.substring(note.bodyStart(), note.end() - 1), note.bodyStart()))
            .filter(body -> body.citation(sources)).flatMap(body -> body.items().stream())
            .flatMap(item -> item.quote().stream()).map(quote -> quote.replace("\\]", "]"));
        Stream<String> titles = bibliography.stream()
            .map(entry -> entry.fields().getOrDefault("Title", ""));
        return Stream.concat(citations, titles).filter(text -> !text.isBlank())
            .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Adds explicit quotation-block lines to the supplied citation originals.
     *
     * @param source the expanded sources containing quotation blocks
     * @return the combined local evidence
     */
    public QuotationWording withBlocks(DocumentSource source) {
        String[] originals = FootnoteMarkup.blanked(source, new VerbatimRegions(source).lines()).split("\n", -1);
        Stream<String> blocks = new QuotationLines(source).lines().stream()
            .map(number -> originals[number - 1]).filter(text -> !text.isBlank());
        return new QuotationWording(Stream.concat(this.evidence().stream(), blocks).collect(Collectors.toSet()));
    }

    /**
     * Blanks a single-line straight-quoted excerpt only when an available original contains it exactly.
     *
     * @param written the original inline wording
     * @return the same-length text with established excerpts blanked
     */
    public String masked(String written) {
        return INLINE.matcher(written).replaceAll(
            match -> this.evidence().stream().anyMatch(original -> original.contains(match.group(1)))
                ? " ".repeat(match.group().length()) : Matcher.quoteReplacement(match.group())
        );
    }
}
