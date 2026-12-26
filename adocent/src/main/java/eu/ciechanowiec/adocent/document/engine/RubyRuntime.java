package eu.ciechanowiec.adocent.document.engine;

import eu.ciechanowiec.adocent.host.Gathered;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import eu.ciechanowiec.adocent.host.resource.CarriedRubyJars;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;
import org.asciidoctor.jruby.AsciidoctorJRuby;

/**
 * The start of the Ruby runtimes {@link AsciidoctorJRuby} runs in.
 *
 * <p>The runtime every document is read with starts on a thread of its own from the moment this class
 * is loaded, and whoever asks for it waits for that start. Starting it takes most of a second on one
 * thread, so a command that is about to read a document has it start first and spends that time on
 * the project the document belongs to.
 */
@UtilityClass
public final class RubyRuntime {

    /*
     * The logging framework holds its loggers weakly, so a logger nothing else refers to is collected
     * and comes back at its default level. The silenced logger is therefore kept for as long as the
     * runtimes it belongs to are kept.
     */
    private static final Logger SILENCED = Logger.getLogger("asciidoctor");

    private static final List<String> SCRIPTS = List.of(
        "/embedded/reading/cell-specs.rb", "/embedded/repository-paths.rb", "/embedded/bare-addresses.rb"
    );

    private static final Gathered<AsciidoctorJRuby> SHARED = Gathered.started(
        RubyRuntime::started, "The AsciiDoc engine could not be started"
    );

    /**
     * Has the runtime every document is read with start, and returns without waiting for it.
     */
    public static void startingAhead() {
        Objects.requireNonNull(SHARED);
    }

    /**
     * Waits for the runtime every document is read with.
     *
     * @return the started runtime
     */
    static AsciidoctorJRuby shared() {
        return SHARED.joined();
    }

    /**
     * Starts one more runtime.
     *
     * <p>Every runtime reads cell specifications with the pattern the carried script puts in place of
     * the one Asciidoctor defines, which finds the same matches without the quadratic search, and
     * finds the end of a bare address the way the script beside it repairs. Every runtime also loads
     * the check that holds each path a conversion resolves to the project repository, which does
     * nothing for a document that is not handed the repository, as no document a run only reads is.
     *
     * @return the started runtime
     */
    @SneakyThrows
    static AsciidoctorJRuby started() {
        SILENCED.setLevel(Level.OFF);
        CarriedRubyJars.confined();
        AsciidoctorJRuby engine = AsciidoctorJRuby.Factory.create();
        String scripts = SCRIPTS.stream()
            .map(script -> new CarriedResource(script).text())
            .collect(Collectors.joining(System.lineSeparator()));
        try (ByteArrayInputStream source = new ByteArrayInputStream(scripts.getBytes(StandardCharsets.UTF_8))) {
            engine.rubyExtensionRegistry().loadClass(source);
        }
        return engine;
    }
}
