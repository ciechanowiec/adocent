package eu.ciechanowiec.adocent.document;

import java.util.Collection;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.asciidoctor.Asciidoctor;
import org.asciidoctor.Options;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.log.LogHandler;
import org.asciidoctor.log.LogRecord;

/**
 * The one {@link Asciidoctor} the whole run reads and renders with.
 *
 * <p>Starting the engine starts a Ruby runtime, which costs far more than any document it then
 * reads. One instance is therefore built once and handed out to everything that needs it, and its
 * logger is silenced there rather than at each place that asks for it, so a complaint reaches the
 * report a run writes instead of the error stream beside it. Asking for the engine costs nothing, so
 * the asking is written as an ordinary value rather than as a reach into a class.
 */
record AsciidoctorEngine() {

    /*
     * The logging framework holds its loggers weakly, so a logger nothing else refers to is collected
     * and comes back at its default level. The silenced logger is therefore kept for as long as the
     * engine it belongs to is kept.
     */
    private static final Logger SILENCED = Logger.getLogger("asciidoctor");

    private static final Asciidoctor ENGINE = started();

    /**
     * Parses sources, collecting whatever the parse complains about along the way.
     *
     * <p>The handler is registered for the length of the parse and taken off again after it, because
     * the engine is shared and a complaint belongs to the parse that raised it.
     *
     * @param text    the sources to parse
     * @param options how to parse them
     * @param raised  where the complaints of the parse are collected
     * @return the tree the parse returns
     */
    StructuralNode loaded(String text, Options options, Collection<LogRecord> raised) {
        LogHandler collector = raised::add;
        ENGINE.registerLogHandler(collector);
        StructuralNode root = ENGINE.load(text, options);
        ENGINE.unregisterLogHandler(collector);
        return root;
    }

    /**
     * Renders sources to the page a reader reads.
     *
     * @param text    the sources to render
     * @param options how to render them
     * @return the rendered page
     */
    String converted(String text, Options options) {
        return ENGINE.convert(text, options);
    }

    private static Asciidoctor started() {
        SILENCED.setLevel(Level.OFF);
        return Asciidoctor.Factory.create();
    }
}
