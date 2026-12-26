package eu.ciechanowiec.adocent.fixture;

import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * The wording every generated archived source carries.
 *
 * <p>One wording is written into every container the fixtures generate, so that a quote of any of
 * them is the same quote and the fixtures differ in the suffix they exercise rather than in what
 * they say. The wording is three lines, because that is what lets one fixture quote inside a line,
 * one quote across a line break, and one quote the same words in another case.
 *
 * <p>A picture carries the first line alone. Recognizing text is lossy, and a single short line
 * rendered large is what recognition reads back reliably enough for a fixture to rest on.
 *
 * <p>The wording a container carries somewhere other than in its body - a footnote, a presenter
 * note, a cell written inline - is written where that container is written, because it exists to
 * prove that one part of one format is read at all.
 */
@UtilityClass
final class ArchivedText {

    /**
     * The line a quote is taken from whole.
     */
    static final String OPENING = "The retention period is 90 calendar days.";

    /**
     * The wording of every generated container, one line at a time.
     */
    static final List<String> LINES = List.of(
        OPENING,
        "Records are retained for 90 calendar days and then",
        "destroyed under the storage policy of the platform."
    );
}
