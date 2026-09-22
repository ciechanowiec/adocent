package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.document.SourceFragment;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.DateNotation;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Optional;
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
    public List<Finding> findings(Document document) {
        if (document.source().count() == 0) {
            return List.of();
        }
        SourceFragment wording = new DateWording(document).fragment();
        return DateNotation.defects(wording.raw(), document.language()).stream()
            .filter(match -> this.vocabulary().outsideName(document.source().text(), match.start(), match.end()))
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
