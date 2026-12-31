package eu.ciechanowiec.adocent.languagetool.english;

import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import org.languagetool.rules.RuleMatch;

/**
 * The matches of the upstream grammar rules that every English filter of an upstream pattern keeps.
 *
 * <p>No English filter keeps or drops a match of another language, so the order of the chain is free.
 */
@UtilityClass
public final class EnglishMatches {

    /**
     * Keeps the matches that every English filter keeps.
     *
     * @param matches  the matches of one sentence, in the upstream sentence coordinates
     * @param standing whether the sentence stands alone, as a heading or a label does
     * @return the matches every English filter keeps
     */
    public static Stream<RuleMatch> kept(Stream<RuleMatch> matches, boolean standing) {
        return later(earlier(matches), standing);
    }

    /*
     * The filters are split alphabetically only to keep each chain readable.
     */
    private static Stream<RuleMatch> earlier(Stream<RuleMatch> matches) {
        return matches.filter(ApplicationCollocation::keeps)
            .filter(AttributiveParticiple::keeps)
            .filter(BareParticiple::keeps)
            .filter(CallableNoun::keeps)
            .filter(ClassificationObject::keeps)
            .filter(CodeModifiedNoun::keeps)
            .filter(CompoundSubject::keeps)
            .filter(CoordinatedNounModifiers::keeps)
            .filter(CoordinatedSeries::keeps)
            .filter(DeterminedParticiple::keeps)
            .filter(GerundObject::keeps)
            .filter(HyphenatedNoun::keeps)
            .filter(IdentifyingNumber::keeps)
            .filter(IntroducingVerb::keeps)
            .filter(LaterNounPhrase::keeps);
    }

    private static Stream<RuleMatch> later(Stream<RuleMatch> matches, boolean standing) {
        return matches.filter(MainClause::keeps)
            .filter(ModalInversion::keeps)
            .filter(ModifiedOther::keeps)
            .filter(NominalEnd::keeps)
            .filter(match -> NominalHead.keeps(match, standing))
            .filter(OutsideObject::keeps)
            .filter(ParallelQuestion::keeps)
            .filter(PluralSubject::keeps)
            .filter(PossessiveIts::keeps)
            .filter(PossessiveNoun::keeps)
            .filter(PrepositionalTo::keeps)
            .filter(RelativeAttachment::keeps)
            .filter(RelativeOne::keeps)
            .filter(SeparateNegation::keeps)
            .filter(SingularSubjectVerb::keeps)
            .filter(TerminalPlural::keeps);
    }
}
