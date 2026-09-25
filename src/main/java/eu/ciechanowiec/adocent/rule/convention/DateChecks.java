package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;

/**
 * The convention rules that read a date or a time of day.
 *
 * <p>They are assembled apart from the rest of the group so that no one type has to name all
 * seventeen convention rules. What holds them together is the subject they read: the form a date is
 * written in, and the form the hour of a day is written in beside it.
 *
 * @param vocabulary the exact names whose date strings are preserved
 */
record DateChecks(Vocabulary vocabulary) {

    /**
     * Gives the rules of this batch.
     *
     * @return the rules, each ready to read a document
     */
    List<BuiltInCheck> all() {
        return List.of(
            new DateFormat(this.vocabulary()),
            new TimeZone(this.vocabulary()),
            new Duration(this.vocabulary()),
            new Clock(),
            new DateCase(),
            new DateSpacing(),
            new DateRedundancy(),
            new DateMidnight()
        );
    }
}
