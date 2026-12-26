package eu.ciechanowiec.adocent.document.engine;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import org.asciidoctor.Attributes;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.asciidoctor.log.LogRecord;
import org.asciidoctor.log.Severity;

/**
 * The highlighter of an engine, which lexes code and reads themes the way a rendered page highlighting
 * its code with the same highlighter does.
 *
 * <p>A request travels as a document attribute of a parse of nothing, which names this highlighter as
 * the highlighter of the page so that the adapter a page highlights with answers it. The parse is an
 * ordinary parse of the engine, so it takes its turn on the runtime as every parse does, and the
 * processor answering the request answers only the parse carrying it.
 *
 * <p>Every request is answered, so a request left unanswered is no answer that the code is plain or the
 * theme empty but a highlighter that never ran, and stops the run together with whatever the parse
 * carrying it warned about along the way. A highlighter that fails stops the run with its own error.
 *
 * @param engine the engine whose highlighter answers
 */
public record Rouge(AsciidoctorEngine engine) {

    /**
     * Lexes code.
     *
     * @param lexing the code to lex, with what is told its tokens or that it is plain text
     * @throws FailedRunException when the highlighter tells nothing of the code
     */
    public void lexed(CodeLexing lexing) {
        AtomicBoolean answered = new AtomicBoolean();
        CodeLexing answering = new CodeLexing(
            lexing.language(), lexing.code(), lexing.tokens().andThen((_, _) -> answered.set(true)),
            () -> told(answered, lexing.plain())
        );
        Collection<LogRecord> raised = this.asked("adocent-code-lexing", answering);
        required(answered.get(), "Rouge told nothing of the code in %s".formatted(lexing.language()), raised);
    }

    /**
     * Reads the styles one theme gives tokens of code.
     *
     * @param reading the theme and the token types to read, with what is told their styles
     * @throws FailedRunException when the highlighter tells nothing of a theme asked for tokens
     */
    public void themed(ThemeReading reading) {
        AtomicBoolean answered = new AtomicBoolean(reading.tokens().isEmpty());
        ThemeReading answering = new ThemeReading(
            reading.theme(), reading.tokens(), reading.rules().andThen((_, _) -> answered.set(true))
        );
        Collection<LogRecord> raised = this.asked("adocent-theme-reading", answering);
        required(answered.get(), "Rouge told nothing of the theme %s".formatted(reading.theme()), raised);
    }

    /**
     * Stops the run when a request was left unanswered.
     *
     * @param answered whether the request was answered
     * @param failure  what the failure says
     * @param raised   what the parse carrying the request complained about
     * @throws FailedRunException when the request was left unanswered
     */
    static void required(boolean answered, String failure, Collection<LogRecord> raised) {
        if (!answered) {
            throw new FailedRunException(failure + warned(raised));
        }
    }

    /**
     * Tells the warnings and errors a parse raised, as the end of a sentence reporting a failure.
     *
     * @param raised what the parse complained about
     * @return the complaints of the level of a warning or above, or nothing when there are none
     */
    static String warned(Collection<LogRecord> raised) {
        List<String> warnings = raised.stream()
            .filter(raise -> raise.getSeverity().compareTo(Severity.WARN) >= 0)
            .map(raise -> raise.getSeverity() + " " + raise.getMessage()).toList();
        return warnings.isEmpty() ? "" : warnings.stream().collect(Collectors.joining("; ", ", warned: ", ""));
    }

    private static void told(AtomicBoolean answered, Runnable plain) {
        answered.set(true);
        plain.run();
    }

    private Collection<LogRecord> asked(String attribute, Object request) {
        Attributes attributes = Attributes.builder().attribute("source-highlighter", "rouge")
            .attribute(attribute, request).build();
        Collection<LogRecord> raised = new ArrayList<>();
        this.engine().loaded("", Options.builder().safe(SafeMode.SAFE).attributes(attributes).build(), raised);
        return raised;
    }
}
