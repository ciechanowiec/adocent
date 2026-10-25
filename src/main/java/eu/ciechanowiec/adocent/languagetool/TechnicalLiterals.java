package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.document.TechnicalToken;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.languagetool.rules.RuleMatch;

/**
 * The technical literals of one sentence, such as a file name or an option written as prose.
 *
 * <p>A file name such as {@code KSeF.Client.Tests.Core\E2E\KsefTokenE2ETests.cs} written outside
 * monospace is one defect: the guideline sets a technical literal in monospace. The spelling rules
 * read it as several words and object to each piece they do not know, with corrections and language
 * marks that would break the name. Their objections inside one literal are therefore reported once,
 * over the whole literal, with the repair it needs and no correction. What counts as a literal is
 * what {@link TechnicalToken} describes. A misspelled word outside a literal keeps its message.
 *
 * <p>The rule asking for a space between two sentences reads a period inside a name joined at least
 * twice, and the period of an abbreviation such as {@code Dz.U.}, as the end of a sentence. Neither
 * ends one, so the objection is dropped there.
 *
 * @param written the sentence as the sources hold it
 * @param tokens  the technical literals of the sentence
 */
record TechnicalLiterals(String written, List<TechnicalToken> tokens) {

    private static final Set<String> SPELLING = Set.of(
        "MORFOLOGIK_RULE_EN_US", "MORFOLOGIK_RULE_PL_PL", "NIETYPOWA_KOMBINACJA_DUZYCH_I_MALYCH_LITER"
    );

    private static final String SPACING = "SENTENCE_WHITESPACE";

    TechnicalLiterals {
        tokens = List.copyOf(tokens);
    }

    TechnicalLiterals(String written) {
        this(written, TechnicalToken.in(written).stream().filter(TechnicalToken::literal).toList());
    }

    /**
     * Keeps a match unless it asks for a space after a period that ends no sentence.
     *
     * @param match the match to judge, located on the sentence as written
     * @return whether the match remains a finding
     */
    boolean keeps(RuleMatch match) {
        return !SPACING.equals(match.getRule().getId()) || !TechnicalToken.joining(this.written(), match.getFromPos());
    }

    /**
     * Reports the spelling objections inside each literal once, over the whole literal.
     *
     * @param matches the matches of the sentence, located on the sentence as written
     * @return each match with the message it is reported with when that is not its own
     */
    List<Spelled> spelled(Collection<RuleMatch> matches) {
        List<Spelled> spelled = new ArrayList<>();
        List<TechnicalToken> reported = new ArrayList<>();
        matches.forEach(match -> this.spelled(match, spelled, reported));
        return List.copyOf(spelled);
    }

    private void spelled(RuleMatch match, Collection<Spelled> spelled, Collection<TechnicalToken> reported) {
        Optional<TechnicalToken> literal = this.literal(match);
        if (literal.isEmpty()) {
            spelled.add(new Spelled(match, Optional.empty()));
        } else if (!reported.contains(literal.get())) {
            reported.add(literal.get());
            spelled.add(whole(match, literal.get()));
        }
    }

    private Optional<TechnicalToken> literal(RuleMatch match) {
        return SPELLING.contains(match.getRule().getId())
            ? this.tokens().stream().filter(token -> token.holds(match.getFromPos(), match.getToPos())).findFirst()
            : Optional.empty();
    }

    private static Spelled whole(RuleMatch match, TechnicalToken literal) {
        match.setOffsetPosition(literal.start(), literal.end());
        match.setSuggestedReplacements(List.of());
        return new Spelled(
            match, Optional.of("Set the technical literal '%s' in monospace".formatted(literal.shown()))
        );
    }

    /**
     * A match together with the message it is reported with instead of its own.
     *
     * @param match the match
     * @param said  the message replacing the match's own, if any
     */
    public record Spelled(RuleMatch match, Optional<String> said) {
    }
}
