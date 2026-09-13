package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.document.SourceFragment;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.DateNotation;
import java.util.List;
import java.util.Optional;

/**
 * Requires named-month dates in the document's language.
 */
record DateFormat() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return ConventionChecks.rule("DateFormat");
    }

    @Override
    public List<Finding> findings(Document document) {
        if (document.source().count() == 0) {
            return List.of();
        }
        SourceFragment wording = new DateWording(document).fragment();
        return DateNotation.defects(wording.raw(), document.language()).stream()
            .map(
                match -> new Finding(
                    wording.spanOf(match.start(), match.end()),
                    ("'%s' uses a date form outside the %s convention; "
                        + "use '%s', '%s', or a four-digit year as appropriate")
                        .formatted(
                            match.group().replaceAll("\\s+", " "),
                            document.language() == Language.POLISH ? "Polish" : "English",
                            DateNotation.fullExample(document.language()), DateNotation.monthExample(
                                document.language()
                            )
                        ),
                    Optional.empty()
                )
            )
            .distinct()
            .toList();
    }
}
