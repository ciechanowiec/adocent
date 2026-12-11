package eu.ciechanowiec.adocent.languagetool.polish;

import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;

/**
 * The matches of the upstream grammar rules that every Polish filter of an upstream pattern keeps.
 *
 * <p>No Polish filter keeps or drops a match of another language, so the order of the chain is free.
 */
@UtilityClass
public final class PolishMatches {

    /**
     * Keeps the matches that every Polish filter keeps.
     *
     * @param matches the matches of one sentence, in the upstream sentence coordinates
     * @return the matches every Polish filter keeps
     */
    public static Stream<RuleMatch> kept(Stream<RuleMatch> matches) {
        return matches.filter(ClausalNegation::keeps)
            .filter(CodeBoundaryRepetition::keeps)
            .filter(CompoundCardinal::keeps)
            .filter(CoordinatedGenitiveNumber::keeps)
            .filter(DatedRange::keeps)
            .filter(GenitiveModifier::keeps)
            .filter(GroupedGenitiveNumber::keeps)
            .filter(IncubationPeriod::keeps)
            .filter(InsertedDesignation::keeps)
            .filter(InstrumentalPhrase::keeps)
            .filter(IntroducedConjunction::keeps)
            .filter(NamedEnumeration::keeps)
            .filter(NumberedStage::keeps)
            .filter(PolishAgreement::keeps)
            .filter(PostposedModifier::keeps)
            .filter(PrepositionalRelative::keeps)
            .filter(PurposeComparison::keeps)
            .filter(RangedCause::keeps)
            .filter(SeparateAlternatives::keeps)
            .filter(SeparatePairs::keeps);
    }
}
