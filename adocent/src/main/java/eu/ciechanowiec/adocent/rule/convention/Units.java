package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ConventionMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Objects to a unit written hard against the number it measures.
 *
 * <p>The units are matched case for case, because the case of a unit symbol is part of the symbol:
 * a megabyte and a millibit are told apart by nothing else.
 *
 * <p>A unit ends its word, so letters that go on after it make the word something else, such as the
 * ordinal {@code 21st}. A year from 1000 to 2090 that ends in zero and takes an {@code s}, such as
 * {@code 1970s}, names a decade or a century rather than a count of seconds.
 */
record Units() implements BuiltInCheck {

    private static final BannedWording SWEEP = new BannedWording(
        Pattern.compile(
            "(?U)\\b\\d+(?:B|kB|MB|GB|TB)(?!\\p{L})|\\b(?!(?:1\\d\\d|20\\d)0s\\b)\\d+(?:ns|ms|s|min|h|d)(?!\\p{L})"
        )
    );

    @Override
    public RuleId id() {
        return ConventionChecks.rule("Units");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(
            parsed, WordingCatalog.carried().text(ConventionMessage.UNIT_SPACE, parsed.document().language())
        );
    }
}
