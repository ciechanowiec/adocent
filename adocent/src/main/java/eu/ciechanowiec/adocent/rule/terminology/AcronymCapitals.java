package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.CommonMessage;
import eu.ciechanowiec.adocent.rule.wording.AcronymOccurrences;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The other spellings of acronyms that have one spelling, in capitals without periods.
 *
 * <p>Each letter may be followed by a period, so {@code N.I.P.} is read as a spelling of {@code NIP}
 * as well as {@code Nip} and {@code nip}. A period after undotted capitals ends a sentence and leaves
 * the acronym as written. An ending joined by a hyphen, as in {@code NIP-u}, keeps the acronym whole.
 *
 * @param wording     the author-written wording in the offset space of the occurrences
 * @param terms       the acronyms written only in capitals
 * @param occurrences the acronym occurrences that place an offset in its source
 * @param language    the language of the checked text
 */
record AcronymCapitals(String wording, Collection<String> terms, AcronymOccurrences occurrences, Language language) {

    /**
     * Copies the acronyms so that the findings read the acronyms the rule was given.
     */
    AcronymCapitals {
        terms = List.copyOf(terms);
    }

    /**
     * Gives a finding for each other spelling of a listed acronym.
     *
     * @return the findings, each naming the acronym's one spelling
     */
    Stream<Finding> findings() {
        return this.terms().stream().flatMap(this::variants)
            .sorted(Comparator.comparingInt(finding -> finding.span().startColumn()))
            .sorted(Comparator.comparingInt(finding -> finding.span().startLine()));
    }

    private Stream<Finding> variants(String term) {
        String letters = term.codePoints().mapToObj(Character::toString).map(Pattern::quote)
            .collect(Collectors.joining("\\.?"));
        Pattern spelled = Pattern.compile(
            "(?<![\\p{L}\\p{N}_.])" + letters + "\\.?(?![\\p{L}\\p{N}_])", Pattern.CASE_INSENSITIVE
                | Pattern.UNICODE_CASE
        );
        return spelled.matcher(this.wording()).results().filter(match -> !term.equals(undotted(match.group())))
            .map(match -> this.finding(match, term));
    }

    private static String undotted(String written) {
        return written.indexOf('.') == written.length() - 1 ? written.substring(0, written.length() - 1) : written;
    }

    private Finding finding(MatchResult match, String term) {
        return new Finding(
            this.occurrences().span(match),
            WordingCatalog.carried().formatted(
                CommonMessage.WRITE_INSTEAD, this.language(), term, undotted(match.group())
            ),
            Optional.empty()
        );
    }
}
