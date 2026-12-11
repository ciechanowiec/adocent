package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.document.bibliography.CitationBody;
import eu.ciechanowiec.adocent.document.inline.FootnoteMarkup;
import eu.ciechanowiec.adocent.document.inline.FootnoteOccurrence;
import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.memory.BoundedMemory;
import eu.ciechanowiec.adocent.notation.CaseSignatures;
import eu.ciechanowiec.adocent.notation.JournalReferences;
import eu.ciechanowiec.adocent.notation.LegalUnitReferences;
import eu.ciechanowiec.adocent.rule.wording.DateNotation;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * One document as every citation rule reads it.
 *
 * <p>Openers are discovered outside code and excluded source lines. Once an opener is found, its
 * complete body is read from the original source, including wrapped lines and literal backticks.
 * Expanded offsets identify occurrences. The retained fragment maps findings back to original files.
 *
 * @param parsed the parsed document to read the citations of
 */
public record CitationReading(ParsedDocument parsed) {

    private static final String GROUP = "Citation";

    /*
     * The footnotes of a document, read once while the document is recent. Bounding the claim of
     * each footnote reads the document up to it, and every citation rule reads the same footnotes.
     * The parsed document is a value, so a document read twice is remembered under the same key.
     */
    private static final BoundedMemory<ParsedDocument, List<CitedFootnote>> READ = BoundedMemory.ofDocuments();

    private static final Pattern BOUNDARY = Pattern.compile("(?U)[.!?]\\s+");

    private static final Pattern DATED = Pattern.compile(
        "(?U)\\b[0-9]{1,2}\\s+\\p{L}+\\s+[0-9]{4}\\s+r\\."
    );

    private static final Pattern CELL = Pattern.compile("\\|");

    private static final Pattern PARAGRAPH = Pattern.compile(
        "\\n\\h*\\n|(?m)^(?:[.*]+ |={1,6} )|(?m)^(?:\\+|\\|===)\\h*$"
    );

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
        return READ.recalled(this.parsed(), read -> new CitationReading(read).read());
    }

    private List<CitedFootnote> read() {
        DocumentSource source = this.document().source();
        if (source.count() == 0) {
            return List.of();
        }
        AuthorWording author = new AuthorWording(this.parsed());
        SourceFragment fragment = new SourceFragment(
            source, 1, 1, source.count(), source.at(source.count()).text().length()
        );
        Set<String> sources = this.document().markup().bibliography().stream()
            .map(entry -> entry.anchor().id()).collect(Collectors.toUnmodifiableSet());
        List<FootnoteOccurrence> occurrences = FootnoteMarkup.in(source, author.excluded());
        List<CitedFootnote> footnotes = new ArrayList<>();
        String raw = source.text();
        String authored = author.claimText();
        LocatedCitation located = new LocatedCitation(fragment, sources);
        int previous = 0;
        for (FootnoteOccurrence occurrence : occurrences) {
            String body = raw.substring(occurrence.bodyStart(), occurrence.end() - 1);
            String claim = authored.substring(
                claimed(raw, authored, occurrence.start(), previous), occurrence.start()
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

    /**
     * Retains the first definition of every named footnote, including ordinary notes.
     *
     * @return definitions keyed by native footnote name
     */
    Map<String, CitedFootnote> definitions() {
        return this.footnotes().stream().filter(footnote -> !footnote.reuse())
            .filter(footnote -> !footnote.identifier().isBlank())
            .collect(
                Collectors.toUnmodifiableMap(CitedFootnote::identifier, footnote -> footnote, (first, _) -> first)
            );
    }

    private static int claimed(String raw, String scanned, int marker, int previous) {
        int paragraph = boundary(PARAGRAPH, raw.substring(0, marker));
        int beginning = Math.max(paragraph, previous);
        String prefix = scanned.substring(beginning, marker);
        List<MatchResult> references = Stream.of(
            new LegalUnitReferences(prefix).matches().stream(), new CaseSignatures(prefix).matches().stream(),
            DATED.matcher(prefix).results().filter(match -> continuedDate(prefix, match)).filter(
                match -> DateNotation.partial(
                    match.group().replaceAll("(?U)\\s+", " "), Language.POLISH
                )
            )
        ).flatMap(matches -> matches).toList();
        JournalReferences journals = new JournalReferences(prefix);
        int sentence = BOUNDARY.matcher(prefix).results()
            .filter(match -> !journals.contains(match.start(), match.end()))
            .filter(match -> references.stream().noneMatch(reference -> within(match.start(), reference)))
            .filter(match -> !prefix.substring(match.end()).isBlank())
            .mapToInt(MatchResult::end).max().orElse(0);
        String scope = scanned.substring(paragraph, marker);
        int cell = scope.stripLeading().startsWith("|") ? paragraph + boundary(CELL, scope) : beginning;
        return Math.max(beginning + sentence, cell);
    }

    private static boolean continuedDate(String prefix, MatchResult date) {
        String after = prefix.substring(date.end()).replaceFirst("(?U)^\\s+", "");
        boolean lowercase = !after.isEmpty() && Character.isLowerCase(after.codePointAt(0));
        boolean signature = after.startsWith("(") && new CaseSignatures(after).matches().stream()
            .anyMatch(found -> found.start() == 1);
        return lowercase || signature;
    }

    private static boolean within(int offset, MatchResult reference) {
        return reference.start() <= offset && offset < reference.end();
    }

    private static int boundary(Pattern pattern, CharSequence scanned) {
        return pattern.matcher(scanned).results().mapToInt(MatchResult::end).max().orElse(0);
    }

    Document document() {
        return this.parsed().document();
    }

    private record LocatedCitation(SourceFragment source, Set<String> sources) {

        private CitedFootnote footnote(FootnoteOccurrence occurrence, String body, String claim) {
            boolean citation = new CitationBody(body, occurrence.bodyStart()).citation(this.sources());
            return new CitedFootnote(
                this.source(), occurrence.start(), occurrence.identifier(), body, occurrence.bodyStart(), claim,
                citation
            );
        }
    }
}
