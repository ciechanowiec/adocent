package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * Definition spelling and quotation boundaries shared by recognition and repair.
 */
@UtilityClass
final class DefinitionSyntax {

    static final String NAME = PolishLegalNotation.definedTermPattern();

    private static final Pattern QUOTED = Pattern.compile(
        "\"[^\"]*\"|\\u201e[^\\u201d\\u201c]*[\\u201d\\u201c]|\\u201c[^\\u201d]*\\u201d"
            + "|(?<![\\p{L}\\p{M}\\p{N}_])'[^']*'(?![\\p{L}\\p{M}\\p{N}_])"
            + "|[\\u2018\\u201a][^\\u2019]*\\u2019"
    );

    private static final Pattern WORD_BEFORE = Pattern.compile("(?U)[\\p{L}\\p{M}\\p{N}]\\s+$");

    private static final Pattern WORD = Pattern.compile("\\p{L}[\\p{L}\\p{M}-]*");

    static boolean outsideQuotation(String text, MatchResult match) {
        return QUOTED.matcher(text).results()
            .noneMatch(quote -> quote.start() < match.start() && match.end() <= quote.end());
    }

    static boolean afterName(String text, int start) {
        String before = text.substring(0, start);
        for (String company : PolishLegalNotation.companyAbbreviations()) {
            before = before.replace(company, company.replace('.', ' '));
        }
        return WORD_BEFORE.matcher(before).find();
    }

    static Optional<String> canonical(String name) {
        List<String> words = WORD.matcher(name).results()
            .map(MatchResult::group).toList();
        String first = words.getFirst();
        if (DefinitionInflections.differsInCase(first, first) && !DefinitionInflections.alreadyNominative(first)) {
            return Optional.empty();
        }
        return canonicalWords(words);
    }

    private static Optional<String> corrected(String word, boolean complement) {
        return complement ? Optional.of(word) : DefinitionInflections.nominative(word);
    }

    private static Optional<String> canonicalWords(List<String> words) {
        String first = words.getFirst();
        List<String> canonical = new ArrayList<>();
        boolean complement = false;
        for (String word : words) {
            complement = complement || DefinitionInflections.differsInCase(first, word);
            Optional<String> corrected = corrected(word, complement);
            if (corrected.isEmpty()) {
                return Optional.empty();
            }
            canonical.add(corrected.orElseThrow());
        }
        return Optional.of(String.join(" ", canonical));
    }
}
