package eu.ciechanowiec.adocent.document.drawing;

import eu.ciechanowiec.adocent.facts.term.MarkerWording;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import eu.ciechanowiec.adocent.wording.WrittenTerm;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * An explicit diagram title whose prefix can establish drawing intent.
 *
 * @param written the native title
 */
public record DrawingTitle(String written) {

    private static final String WORD = "[A-Za-ząćęłńóśźżĄĆĘŁŃÓŚŹŻ]+";

    private static final Pattern SUBJECT = Pattern.compile(" " + WORD + "(?: " + WORD + ")*");

    /**
     * Recognizes either language before the wording rule checks acceptance.
     *
     * @return the recognized prefix
     */
    public Optional<WrittenTerm> prefix() {
        return WordingCatalog.carried().prefix(MarkerWording.DIAGRAM, this.written())
            .filter(prefix -> SUBJECT.matcher(this.written().substring(prefix.length())).matches())
            .map(prefix -> new WrittenTerm(MarkerWording.DIAGRAM, prefix));
    }
}
