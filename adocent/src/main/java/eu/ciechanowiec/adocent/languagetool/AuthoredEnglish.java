package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.airness.Justification;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.languagetool.language.AmericanEnglish;
import org.languagetool.markup.AnnotatedText;
import org.languagetool.rules.CleanOverlappingFilter;
import org.languagetool.rules.RuleMatch;

/**
 * American English whose matches write out their suggestions only when somebody reads them.
 *
 * <p>The spelling rule raises a match for every word its dictionary doesn't hold, and in technical
 * prose nearly all of them are names, code and acronyms that adocent then accepts. It leaves writing
 * out the suggestions to whoever asks for them, because searching the dictionary for the words close
 * to an unknown one costs more than everything else a sentence is checked for. Two steps the engine
 * takes after its rules ask for the suggestions of every match all the same: English adjusts the
 * spaces of each suggestion, and the filter of overlapping matches reads the suggestions of every two
 * matches that follow each other. Both steps are taken here with the outcome they have in the engine,
 * and neither asks for a suggestion that decides nothing.
 *
 * <p>An engine of this language is started without the filter of its own, because the filter runs
 * here, over the matches close enough to each other for one to displace the other. It reads no
 * suggestion of a match that stands alone.
 */
@SuppressWarnings("regexpmultiline")
@Justification("LanguageTool takes the steps after its rules only through the methods of a language it checks")
final class AuthoredEnglish extends AmericanEnglish {

    /*
     * The filter compares two matches that overlap, touch or are one character apart, and keeps two
     * matches further apart whatever they say.
     */
    private static final int APART = 1;

    /**
     * Creates the language beside the one the engine library registers, which only the library may
     * create.
     */
    AuthoredEnglish() {
        super(true);
    }

    @Override
    public List<RuleMatch> filterRuleMatches(List<RuleMatch> matches, AnnotatedText text, Set<String> enabled) {
        return matches.stream().map(match -> this.adjusted(match, text, enabled)).toList();
    }

    @Override
    public List<RuleMatch> filterRuleMatchesAfterOverlapping(List<RuleMatch> matches) {
        CleanOverlappingFilter filter = new CleanOverlappingFilter(this, false);
        List<RuleMatch> kept = clusters(matches).stream()
            .flatMap(cluster -> filter.filter(cluster).stream())
            .toList();
        return super.filterRuleMatchesAfterOverlapping(kept);
    }

    /**
     * Closes nothing, because the engine closes only a statistical model of the language here, and adocent
     * never has it load one.
     */
    @Override
    public void close() {
        // No model of the language was loaded.
    }

    private RuleMatch adjusted(RuleMatch match, AnnotatedText text, Set<String> enabled) {
        RuleMatch adjusted = new RuleMatch(match);
        adjusted.setLazySuggestedReplacements(
            () -> super.filterRuleMatches(List.of(match), text, enabled).stream()
                .flatMap(read -> read.getSuggestedReplacementObjects().stream()).toList()
        );
        return adjusted;
    }

    /*
     * The matches arrive ordered by where they start, so a match starting beyond the reach of every
     * match before it opens a cluster of its own.
     */
    private static List<List<RuleMatch>> clusters(List<RuleMatch> matches) {
        List<List<RuleMatch>> clusters = new ArrayList<>();
        int reach = 0;
        for (RuleMatch match : matches) {
            if (clusters.isEmpty() || match.getFromPos() > reach + APART) {
                clusters.add(new ArrayList<>());
            }
            clusters.getLast().add(match);
            reach = Math.max(reach, match.getToPos());
        }
        return clusters;
    }
}
