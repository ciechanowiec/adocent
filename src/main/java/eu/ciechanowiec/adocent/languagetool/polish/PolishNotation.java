package eu.ciechanowiec.adocent.languagetool.polish;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.notation.ActAbbreviationCandidate;
import eu.ciechanowiec.adocent.notation.LegalReferenceGrammar;
import eu.ciechanowiec.adocent.notation.LegalUnit;
import eu.ciechanowiec.adocent.notation.LegalUnitSpan;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.rule.wording.OptionalEnding;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.languagetool.rules.RuleMatch;
import org.languagetool.rules.spelling.SpellingCheckRule;

/**
 * A Polish sentence whose point references and alternative endings the grammar checker leaves alone.
 *
 * <p>A quotation of a Polish act may keep a designation and a closing parenthesis, as in
 * {@code art. 6 ust. 1 lit. f)} or {@code pkt 3)}. The parenthesis belongs to the quoted designation and has
 * no mate, so the engine reads it as a stray bracket and the letter before it as a misspelled word.
 * A designation of one or two lowercase letters, or a number with up to three lowercase letters, is
 * therefore a reference when it follows a catalog unit label, such as {@code lit.}, {@code pkt} or
 * {@code art.} with its number, and a match lying within it is left out. Nothing else is a reference,
 * so a label typed at the start of a paragraph and a parenthesis that really is unpaired are reported.
 *
 * <p>The engine still reads the sentence as written rather than with the reference replaced. A
 * replacement would change what the words around the reference are read beside, and the engine would
 * object to punctuation the author placed correctly after the parenthesis.
 *
 * <p>A unit reference names a provision rather than counting anything. The numeral rules read its last
 * designation as the count of the noun after it, as in {@code art. 32 ust. 1 i 2 Konstytucji} or
 * {@code art. 5 ust. 5 ustawy}, and ask for another case of the act's name, so a numeral finding on the
 * word directly after a reference is left out. The same word after an ordinary number stays checked.
 *
 * <p>An alternative ending in parentheses, as in {@code pracowałeś(-aś)}, is objected to by the
 * convention check on optional endings. What the engine says about the word with that ending, that
 * the ending is misspelled or wants a space before it, is a second and less exact objection to the
 * same thing, so it is left out. A misspelling of the word alone, reaching no part of the
 * parenthesis, is kept.
 *
 * @param text       the sentence as a reader is shown it
 * @param references the point references, each with its designation
 * @param endings    the words written with an alternative ending
 * @param units      the catalog-backed unit references whose spelling is known in context
 */
public record PolishNotation(
    String text, List<MatchResult> references, List<MatchResult> endings, List<LegalUnitSpan> units
) {

    private static final Pattern REFERENCE = Pattern.compile(
        "(?<![\\p{L}\\p{N}_])(?:" + PolishLegalNotation.units().stream().map(PolishNotation::quotedLabel)
            .collect(Collectors.joining("|")) + ")\\s+((?:\\p{Ll}{1,2}|\\d+\\p{Ll}{0,3})\\))"
    );

    private static final int DESIGNATION = 1;

    private static final Set<String> NUMERAL_RULES = Set.of(
        "SKLADNIA_LICZEBNIKA", "NIEZGODNOSC_PRZYPADKU_PO_LICZEBNIKU"
    );

    /**
     * Copies the recognized occurrences for the lifetime of this sentence.
     */
    public PolishNotation {
        references = List.copyOf(references);
        endings = List.copyOf(endings);
        units = List.copyOf(units);
    }

    private static String quotedLabel(LegalUnit unit) {
        return Pattern.quote(unit.keyword()) + ("number-superscript-letter".equals(unit.designation())
            ? "(?:\\s+\\d+\\p{Ll}{0,3})?" : "");
    }

    /**
     * Reads one sentence of a document in the given language.
     *
     * @param text     the sentence as a reader is shown it
     * @param language the language of the document
     * @return the sentence with its Polish notation recognized, or with none in English
     */
    public static PolishNotation of(String text, Language language) {
        if (language != Language.POLISH) {
            return new PolishNotation(text, List.of(), List.of(), List.of());
        }
        return new PolishNotation(
            text, REFERENCE.matcher(text).results().toList(), OptionalEnding.polish(text),
            new LegalReferenceGrammar(text).units()
        );
    }

    /**
     * Gives the sentence without the parenthesis that closes each point reference.
     *
     * @return the sentence whose remaining brackets are the ones that should pair
     */
    public String paired() {
        StringBuilder paired = new StringBuilder(this.text());
        this.references().reversed().forEach(reference -> paired.deleteCharAt(reference.end(DESIGNATION) - 1));
        return paired.toString();
    }

    /**
     * Keeps every match except one lying within a designation or objecting to an ending.
     *
     * @param match the upstream finding, measured in the sentence as written
     * @return whether the finding concerns wording this notation leaves to the author
     */
    public boolean keeps(RuleMatch match) {
        boolean referenced = this.references().stream().anyMatch(
            reference -> reference.start(DESIGNATION) <= match.getFromPos()
                && match.getToPos() <= reference.end(DESIGNATION)
        );
        boolean ended = this.endings().stream().anyMatch(
            ending -> ending.start() <= match.getFromPos() && match.getToPos() <= ending.end()
                && match.getToPos() > ending.start(OptionalEnding.ENDING)
        );
        boolean known = this.legalSpelling(match) || this.interruptedOpening(match) || this.designated(match);
        return !(referenced || ended || known);
    }

    /*
     * A stray period inside one reference, as in "art. 50a. ust. 1", is reported by the Polish
     * reference rule, which names the period. The engine's objection to "ust." as a lowercase sentence
     * opening is a second and less exact report of the same period.
     */
    private boolean interruptedOpening(RuleMatch match) {
        return "UPPERCASE_SENTENCE_START".equals(match.getRule().getId()) && IntStream.range(1, this.units().size())
            .anyMatch(
                at -> this.units().get(at - 1).strayPeriodBefore(this.text(), this.units().get(at))
                    && this.units().get(at).match().start() == match.getFromPos()
            );
    }

    /*
     * The last designation of a unit reference names a provision, as "2" in "art. 32 ust. 1 i 2
     * Konstytucji" does. The numeral rules read it as the count of the noun after it and ask for
     * another case, which would misname the act.
     */
    private boolean designated(RuleMatch match) {
        return NUMERAL_RULES.contains(match.getRule().getId()) && this.units().stream().anyMatch(
            span -> span.match().end() <= match.getFromPos()
                && this.text().substring(span.match().end(), match.getFromPos()).isBlank()
        );
    }

    private boolean legalSpelling(RuleMatch match) {
        boolean unit = this.units().stream().filter(LegalUnitSpan::validDesignations)
            .anyMatch(span -> span.match().start() <= match.getFromPos() && match.getToPos() <= span.match().end());
        boolean abbreviation = new ActAbbreviationCandidate(this.text()).dotted().stream()
            .anyMatch(span -> span.start() <= match.getFromPos() && match.getToPos() <= span.end());
        return match.getRule() instanceof SpellingCheckRule && (unit || abbreviation);
    }
}
