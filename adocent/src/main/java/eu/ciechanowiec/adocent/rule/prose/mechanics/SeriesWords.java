package eu.ciechanowiec.adocent.rule.prose.mechanics;

import java.util.Set;
import lombok.experimental.UtilityClass;

/**
 * The words that tell an introduction before a comma from the first item of a series.
 */
@UtilityClass
final class SeriesWords {

    /**
     * Words opening a phrase or a clause that a comma sets off.
     */
    static final Set<String> SETTING_OFF = Set.of(
        "above", "below", "after", "before", "although", "though", "if", "when", "while", "because", "since",
        "unless", "until", "with", "without", "from", "to", "for", "by", "on", "in", "at", "into", "of", "which",
        "that", "who", "whom", "whose", "where", "not", "is", "are", "was", "were", "as", "like", "so", "once", "till",
        "upon", "during", "despite", "given", "provided", "providing", "assuming", "whether", "whenever",
        "wherever", "whereas", "regardless", "except", "besides", "unlike", "under", "over", "through", "throughout",
        "between", "among", "within", "across", "against", "per", "via", "beyond", "whatever"
    );

    /**
     * Adverbs and the like that open an aside between two commas.
     */
    static final Set<String> INSERTING = Set.of(
        "it's", "also", "still", "even", "only", "then", "just", "however", "therefore", "thus", "often", "usually"
    );

    /**
     * Prepositions that can open a sentence whose main clause follows without a comma.
     */
    static final Set<String> PREPOSITIONS = Set.of(
        "with", "without", "from", "for", "by", "on", "in", "at", "into", "during", "under", "over", "through",
        "within"
    );

    /**
     * Adverbs and other words that open a sentence on their own.
     */
    static final Set<String> CONNECTIVES = Set.of(
        "first", "second", "third", "next", "last", "then", "finally", "lastly", "here", "there", "yes", "no",
        "instead", "otherwise", "meanwhile", "afterwards", "afterward", "alternatively", "additionally", "please",
        "also", "still", "however", "therefore", "thus", "often", "usually"
    );

    /**
     * Words closing an expression of time, such as "last night" or "two hours later".
     */
    static final Set<String> TIMES = Set.of(
        "second", "seconds", "minute", "minutes", "hour", "hours", "day", "days", "night", "nights", "morning",
        "mornings", "afternoon", "afternoons", "evening", "evenings", "week", "weeks", "weekend", "weekends", "month",
        "months", "quarter", "quarters", "year", "years", "decade", "decades", "century", "time", "times", "moment",
        "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday", "january", "february", "march",
        "april", "may", "june", "july", "august", "september", "october", "november", "december", "spring", "summer",
        "autumn", "winter", "later", "earlier", "ago", "today", "yesterday", "tomorrow", "tonight", "now"
    );

    /**
     * Words counting two things, which a comma then tells apart.
     */
    static final Set<String> PAIRS = Set.of("two", "both", "pair", "couple");

    /**
     * Articles and possessives, each of which opens an item of its own.
     */
    static final Set<String> DETERMINERS = Set.of(
        "a", "an", "the", "my", "your", "his", "her", "its", "our", "their", "another"
    );
}
