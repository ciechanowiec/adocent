package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.DateNotation;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Set;

/**
 * Requires named-month dates in the document's language.
 *
 * @param vocabulary the exact names whose date strings are preserved
 */
record DateFormat(Vocabulary vocabulary) implements BuiltInCheck {

    /**
     * Reads dates without project vocabulary names.
     */
    DateFormat() {
        this(new Vocabulary(Set.of()));
    }

    @Override
    public RuleId id() {
        return ConventionChecks.rule("DateFormat");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        return new DateWording(parsed).findings(
            this.vocabulary(), text -> DateNotation.defects(text, document.language()),
            ("'%%s' uses a date form outside the %s convention; "
                + "use '%s', '%s', or a four-digit year as appropriate")
                .formatted(
                    document.language() == Language.POLISH ? "Polish" : "English",
                    DateNotation.fullExample(document.language()), DateNotation.monthExample(document.language())
                )
        );
    }
}
