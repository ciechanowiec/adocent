package eu.ciechanowiec.adocent.facts;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Optional;

/**
 * One rule's complaint about one place in the AsciiDoc sources.
 *
 * <p>A finding names where and what, and never which rule: adocent fills the rule ID in from the
 * descriptor of the rule that was running, so a rule cannot raise a finding in another rule's name.
 * The replacement text is what the wording should have been, for the rules that can say so.
 *
 * @param span        the place in the sources the finding is about
 * @param message     what the rule objects to, which is never blank
 * @param replacement the wording that would satisfy the rule, when the rule can name one
 */
public record Finding(SourceSpan span, String message, Optional<String> replacement) {

    /**
     * Refuses a finding that says nothing.
     *
     * @throws FailedRunException when the message is blank
     */
    public Finding {
        if (message.isBlank()) {
            throw new FailedRunException(
                "A finding at %s carries a blank message".formatted(span.path())
            );
        }
    }

    /**
     * Raises a finding against one element of the document.
     *
     * <p>Any element of the document is accepted, from the whole document down to one sentence, because
     * each of them carries its span. A finding about a stretch no element covers is built with the
     * canonical constructor and a span from {@link DocumentSource#spanIn(int, int, int)}.
     *
     * @param element the element the rule objects to
     * @param message what the rule objects to, which must not be blank
     * @return the finding, placed where the element was written
     * @throws FailedRunException when the message is blank
     */
    public static Finding at(DocumentElement element, String message) {
        return new Finding(element.span(), message, Optional.empty());
    }

    /**
     * Raises a finding against one element of the document, naming the wording that would satisfy it.
     *
     * @param element     the element the rule objects to
     * @param message     what the rule objects to, which must not be blank
     * @param replacement the wording that would satisfy the rule
     * @return the finding, placed where the element was written
     * @throws FailedRunException when the message is blank
     */
    public static Finding at(DocumentElement element, String message, String replacement) {
        return new Finding(element.span(), message, Optional.of(replacement));
    }
}
