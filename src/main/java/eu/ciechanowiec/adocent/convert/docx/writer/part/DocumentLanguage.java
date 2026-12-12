package eu.ciechanowiec.adocent.convert.docx.writer.part;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The language a converted document is written in, under its tag, such as en-US.
 *
 * <p>The language decides the word the abstract of a document is titled with, which is known for the
 * languages adocent writes documents in.
 *
 * @param tag the tag of the language
 */
public record DocumentLanguage(String tag) {

    private static final Map<String, String> SUMMARIES = Map.of("en", "Abstract", "pl", "Streszczenie");

    /**
     * Gives the word the abstract of a document is titled with.
     *
     * @return the title of the abstract
     * @throws FailedRunException when the language is not one adocent writes documents in
     */
    public String summary() {
        String language = this.tag().split("-", 2)[0].toLowerCase(Locale.ROOT);
        return Optional.ofNullable(SUMMARIES.get(language)).orElseThrow(
            () -> new FailedRunException(
                "The DOCX writer cannot title an abstract in the language %s".formatted(this.tag())
            )
        );
    }
}
