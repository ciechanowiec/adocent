package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ConventionMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Objects to an amount that writes both the currency symbol and the name of the currency.
 *
 * <p>An English amount may group its digits with commas, as in {@code $4,200 dollars}.
 *
 * <p>A Polish amount is read with the forms Polish writes it in: a grouped or decimal-comma number,
 * the symbol {@code zł} or {@code $} on either side of it, and the currency name in any case, such
 * as {@code złotych} or {@code dolarów}. The adjective {@code dolarowy} names no currency of an
 * amount, so it is left alone.
 */
record Currency() implements BuiltInCheck {

    private static final BannedWording ENGLISH = new BannedWording(
        Pattern.compile("(?i)\\$(?:\\d{1,3}(?:,\\d{3})+|\\d*) ?(?:dollars|usd|us dollars)")
    );

    private static final String AMOUNT = "\\d+(?:[ \\u00A0]\\d{3})*(?:,\\d+)?";

    private static final String ZLOTY = "(?:pln|złot(?:y|e|ych|ego|emu|ym|ymi))";

    private static final String DOLLAR = "(?:usd|dolar(?:a|owi|em|ze|y|ów|om|ami|ach)?)";

    private static final BannedWording POLISH = new BannedWording(
        Pattern.compile(
            "(?iu)(?<![\\p{L}\\p{N}_])(?:%1$s ?zł ?%2$s|pln ?%1$s ?zł|(?:\\$ ?%1$s|%1$s ?\\$) ?%3$s)%4$s"
                .formatted(AMOUNT, ZLOTY, DOLLAR, "(?![\\p{L}\\p{N}_])")
        )
    );

    @Override
    public RuleId id() {
        return ConventionChecks.rule("Currency");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return (parsed.document().language() == Language.POLISH ? POLISH : ENGLISH).found(
            parsed, WordingCatalog.carried().text(
                ConventionMessage.CURRENCY_SYMBOL_AND_NAME, parsed.document().language()
            )
        );
    }
}
