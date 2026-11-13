package eu.ciechanowiec.adocent.notation;

import eu.ciechanowiec.adocent.memory.BoundedMemory;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The catalog identifiers whose letters and numbers name a document rather than forming words.
 *
 * <p>A recognized case signature, journal address, European Union act number and authority's file mark
 * each identify a ruling, an act or a case. Their letters, such as {@code WE} in {@code 95/46/WE} or
 * {@code DKN} in {@code DKN.5131.17.2024}, are neither a preposition nor an acronym, and their numbers
 * are no date.
 *
 * @param text the original wording
 */
public record LegalIdentifiers(String text) {

    private static final BoundedMemory<String, List<MatchResult>> READ = BoundedMemory.ofDocuments();

    private static final Pattern EU_ACT_NUMBER = Pattern.compile(
        "(?U)(?<![\\p{L}\\p{N}_/])(?:" + LegalSourceCatalog.euActNumber().pattern()
            + ")(?![\\p{L}\\p{N}_]|/[\\p{L}\\p{N}])"
    );

    /**
     * Reads every European Union act number standing as a whole word, as in {@code (UE) 2016/679},
     * {@code 2006/112/WE} or {@code (WE) nr 1/2003}.
     *
     * @return the act numbers at their original offsets
     */
    public List<MatchResult> euActNumbers() {
        return EU_ACT_NUMBER.matcher(this.text()).results().toList();
    }

    /**
     * Says whether one recognized identifier holds the whole range.
     *
     * @param start the opening offset
     * @param end   the exclusive closing offset
     * @return whether a signature, journal address, act number or file mark contains the range
     */
    public boolean holds(int start, int end) {
        return READ.recalled(this.text(), LegalIdentifiers::spans).stream()
            .anyMatch(match -> match.start() <= start && end <= match.end());
    }

    /*
     * A document reads every candidate of a long text against the same identifiers, so they are read
     * once per text rather than once per candidate.
     */
    private static List<MatchResult> spans(String text) {
        Stream<MatchResult> signatures = new CaseSignatures(text).candidates().stream()
            .filter(CaseSignature::validNumerals).map(CaseSignature::match);
        return Stream.of(
            signatures, new JournalReferences(text).matches(), new AdministrativeReferences(text).matches().stream(),
            new LegalIdentifiers(text).euActNumbers().stream()
        ).flatMap(spans -> spans).toList();
    }
}
