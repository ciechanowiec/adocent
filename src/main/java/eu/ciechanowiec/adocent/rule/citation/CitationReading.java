package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.document.AuthorWording;
import eu.ciechanowiec.adocent.document.FootnoteMarkup;
import eu.ciechanowiec.adocent.document.FootnoteOccurrence;
import eu.ciechanowiec.adocent.document.SourceFragment;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * One document as every citation rule reads it.
 *
 * <p>Openers are discovered outside code and excluded source lines. Once an opener is found, its
 * complete body is read from the original source, including wrapped lines and literal backticks.
 * Expanded offsets identify occurrences. The retained fragment maps findings back to original files.
 *
 * @param document the parsed document to read the citations of
 */
public record CitationReading(Document document) {

    private static final String GROUP = "Citation";

    private static final Pattern BOUNDARY = Pattern.compile("[.!?]\\s+");

    private static final Pattern CELL = Pattern.compile("\\|");

    /**
     * Names one rule of the citation group.
     *
     * @param name the name of the rule inside the group
     * @return the rule ID the catalog carries that rule under
     */
    static RuleId rule(String name) {
        return RuleId.of(GROUP, name);
    }

    /**
     * Gives complete footnotes, including ordinary notes and reuses, in expanded source order.
     *
     * @return the footnotes as written, without substitutions inside their bodies
     */
    public List<CitedFootnote> footnotes() {
        DocumentSource source = this.document().source();
        if (source.count() == 0) {
            return List.of();
        }
        AuthorWording author = new AuthorWording(this.document());
        SourceFragment fragment = new SourceFragment(
            source, 1, 1, source.count(), source.at(source.count()).text().length()
        );
        Set<String> sources = this.document().markup().bibliography().stream()
            .map(entry -> entry.anchor().id()).collect(Collectors.toUnmodifiableSet());
        List<FootnoteOccurrence> occurrences = FootnoteMarkup.in(source, author.excluded());
        List<CitedFootnote> footnotes = new ArrayList<>();
        String raw = source.text();
        String authored = author.text();
        LocatedCitation located = new LocatedCitation(fragment, sources);
        int previous = 0;
        for (FootnoteOccurrence occurrence : occurrences) {
            String body = raw.substring(occurrence.bodyStart(), occurrence.end() - 1);
            String claim = authored.substring(
                claimed(authored, occurrence.start(), previous), occurrence.start()
            );
            footnotes.add(located.footnote(occurrence, body, claim));
            previous = occurrence.end();
        }
        return List.copyOf(footnotes);
    }

    /**
     * Gives footnotes whose opening reference resolves to an actual bibliography entry.
     *
     * @return the citation definitions in expanded source order
     */
    public List<CitedFootnote> citations() {
        return this.footnotes().stream().filter(CitedFootnote::citation).toList();
    }

    private static int claimed(String scanned, int marker, int previous) {
        int line = scanned.lastIndexOf('\n', marker - 1) + 1;
        String prefix = scanned.substring(line, marker);
        int sentence = boundary(BOUNDARY, prefix);
        int cell = prefix.stripLeading().startsWith("|") ? boundary(CELL, prefix) : 0;
        return Math.max(line + Math.max(sentence, cell), previous);
    }

    private static int boundary(Pattern pattern, CharSequence scanned) {
        return pattern.matcher(scanned).results().mapToInt(MatchResult::end).max().orElse(0);
    }

    private record LocatedCitation(SourceFragment source, Set<String> sources) {

        private CitedFootnote footnote(FootnoteOccurrence occurrence, String body, String claim) {
            boolean citation = CitedFootnote.citation(body, this.sources());
            return new CitedFootnote(
                this.source(), occurrence.start(), occurrence.identifier(), body, occurrence.bodyStart(), claim,
                citation
            );
        }
    }
}
