package eu.ciechanowiec.adocent.notation;

import eu.ciechanowiec.adocent.memory.BoundedMemory;
import java.util.Comparator;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Catalog-backed court numbers shared by source validation, Polish style and generic prose checks.
 *
 * @param text the original wording
 */
public record CaseSignatures(String text) {

    private static final BoundedMemory<String, List<CaseSignature>> READ = BoundedMemory.ofDocuments();

    /*
     * Every grammar asks for a digit, and most wordings hold none.
     */
    private static final Pattern DIGIT = Pattern.compile("[0-9]");

    /**
     * Reads known grammars, retaining case defects and a missing year inside parentheses.
     *
     * @return the longest noncontained occurrences in source order
     */
    public List<CaseSignature> candidates() {
        return DIGIT.matcher(this.text()).find()
            ? READ.recalled(this.text(), written -> new CaseSignatures(written).read()) : List.of();
    }

    private List<CaseSignature> read() {
        List<CaseSignature> found = LegalSourceCatalog.repertories().stream().flatMap(
            repertory -> repertory.candidates().matcher(this.text()).results()
                .map(match -> new CaseSignature(repertory, match))
        ).filter(signature -> signature.dated() || this.enclosed(signature)).toList();
        return found.stream().filter(
            signature -> found.stream().noneMatch(
                other -> other.holds(signature.match().start(), signature.match().end())
                    && other.match().group().length() > signature.match().group().length()
            )
        ).sorted(Comparator.comparingInt(signature -> signature.match().start()))
            .filter(signature -> first(signature, found))
            .map(signature -> resolved(signature, found)).toList();
    }

    /**
     * Gives complete identifier spans, including spelling and numeral defects owned by the Polish rule.
     * Invalid notation still identifies a case and supplies no quantity evidence.
     *
     * @return the original signature spans
     */
    public List<MatchResult> matches() {
        return this.candidates().stream().filter(CaseSignature::dated).map(CaseSignature::match).toList();
    }

    /**
     * Leaves wording outside complete signature boundaries available to ordinary checks.
     *
     * @param start the tested start
     * @param end   the tested end
     * @return whether the span is not part of a recognized signature
     */
    public boolean outside(int start, int end) {
        return this.candidates().stream().filter(CaseSignature::validNumerals)
            .noneMatch(signature -> signature.holds(start, end));
    }

    private boolean enclosed(CaseSignature signature) {
        MatchResult match = signature.match();
        String before = this.text().substring(0, match.start());
        String after = this.text().substring(match.end());
        boolean distinctive = !"eu".equals(signature.repertory().legalOrder())
            || before.matches("(?s).*(?:r\\.\\s*\\(|\\(sygn\\.\\s*(?:akt\\s+)?)\\s*");
        return distinctive && before.matches("(?s).*\\((?:sygn\\.\\s*(?:akt\\s+)?)?\\s*")
            && after.matches("(?s)^\\s*\\).*");
    }

    private static boolean first(CaseSignature signature, List<CaseSignature> found) {
        List<CaseSignature> same = sameSpan(signature, found);
        return same.stream().filter(CaseSignatures::nativeSpelling).findFirst()
            .orElseGet(same::getFirst).equals(signature);
    }

    private static CaseSignature resolved(CaseSignature signature, List<CaseSignature> found) {
        List<String> spellings = nativeSpelling(signature) ? List.of(signature.match().group())
            : sameSpan(signature, found).stream().flatMap(candidate -> candidate.canonical().stream()).distinct()
                .toList();
        return new CaseSignature(signature.repertory(), signature.match(), spellings);
    }

    private static boolean nativeSpelling(CaseSignature signature) {
        return signature.canonical().filter(signature.match().group()::equals).isPresent();
    }

    private static List<CaseSignature> sameSpan(CaseSignature signature, List<CaseSignature> found) {
        return found.stream().filter(
            other -> other.match().start() == signature.match().start()
                && other.match().end() == signature.match().end()
        ).toList();
    }
}
