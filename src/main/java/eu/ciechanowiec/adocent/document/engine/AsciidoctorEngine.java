package eu.ciechanowiec.adocent.document.engine;

import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import eu.ciechanowiec.adocent.host.resource.CarriedRubyJars;
import eu.ciechanowiec.airness.Justification;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.BiFunction;
import java.util.function.LongConsumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import org.asciidoctor.Asciidoctor;
import org.asciidoctor.Attributes;
import org.asciidoctor.AttributesBuilder;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.extension.ExtensionGroup;
import org.asciidoctor.extension.Treeprocessor;
import org.asciidoctor.log.LogHandler;
import org.asciidoctor.log.LogRecord;

/**
 * The {@link Asciidoctor} a run reads and renders with.
 *
 * <p>Starting the engine starts a Ruby runtime, which costs far more than any document it then
 * reads. One instance is therefore built once and handed out to everything that needs it, and its
 * logger is silenced there rather than at each place that asks for it, so a complaint reaches the
 * report a run writes instead of the error stream beside it. Asking for the engine costs nothing, so
 * the asking is written as an ordinary value rather than as a reach into a class.
 *
 * <p>A run that loads a Ruby extension asks for an engine of its own instead. An extension registers
 * itself into the Ruby runtime that loaded it rather than into the conversion that wanted it, so an
 * extension loaded into the shared engine would go on shaping every document read after it. Paying
 * for a second runtime is what keeps that extension inside the one conversion that asked for it.
 *
 * <p>A conversion that prepares a document the way an export does registers its preparation into the
 * whole runtime for the length of the conversion, so a parse overlapping it on the same runtime would
 * be prepared as an export too, and the conversion would take the extensions of the parse. Such a
 * conversion therefore runs alone on its runtime, while every other call shares the runtime with the
 * calls beside it, as the parses of one lint run do. A call made from inside another on the same
 * thread, which an extension answering the outer call may make, enters the runtime it already holds.
 *
 * @param engine the runtime this instance reads and renders with
 */
public record AsciidoctorEngine(Asciidoctor engine) {

    /*
     * The logging framework holds its loggers weakly, so a logger nothing else refers to is collected
     * and comes back at its default level. The silenced logger is therefore kept for as long as the
     * engine it belongs to is kept.
     */
    private static final Logger SILENCED = Logger.getLogger("asciidoctor");

    private static final List<String> SCRIPTS = List.of(
        "/embedded/reading/cell-specs.rb", "/embedded/repository-paths.rb"
    );

    private static final Asciidoctor SHARED = started();

    @SuppressWarnings("AirnessStaticStateIsBounded")
    @Justification(
        "Keyed by the shared engine and the engine the PDF styling is loaded into, each started once per process"
    )
    private static final Map<Asciidoctor, ReadWriteLock> CALLS = new ConcurrentHashMap<>();

    /**
     * Asks for the engine every document of a run is read with.
     */
    public AsciidoctorEngine() {
        this(SHARED);
    }

    /**
     * Starts a runtime of its own, for a conversion that loads a Ruby extension into it.
     *
     * @return an engine sharing nothing with the engine documents are read with
     */
    public static AsciidoctorEngine isolated() {
        return new AsciidoctorEngine(started());
    }

    /**
     * Loads a Ruby library into this engine, by the path the library was written out to.
     *
     * @param library the absolute path of the Ruby file to load
     */
    public void requiring(String library) {
        whileHolding(this.calls().writeLock(), () -> this.engine.requireLibrary(library));
    }

    /**
     * Parses sources, collecting whatever the parse complains about along the way.
     *
     * <p>The handler is registered for the length of the parse and taken off again after it, however
     * the parse turns out, because the engine is shared and a complaint belongs to the parse that
     * raised it. A handler left on by a parse that failed would go on collecting the complaints of
     * every later parse into the collection of the one that ended. A parse carrying a request to lex
     * code or to read a theme, as {@link Rouge} hands one over, is answered along the way.
     *
     * @param text    the sources to parse
     * @param options how to parse them
     * @param raised  where the complaints of the parse are collected
     * @return the tree the parse returns
     */
    public StructuralNode loaded(String text, Options options, Collection<LogRecord> raised) {
        return holding(this.calls().readLock(), () -> this.collected(text, options, raised));
    }

    private StructuralNode collected(String text, Options options, Collection<LogRecord> raised) {
        ExtensionGroup reading = this.reading();
        LogHandler collector = raised::add;
        this.engine.registerLogHandler(collector);
        try {
            return this.engine.load(text, options);
        } finally {
            this.engine.unregisterLogHandler(collector);
            reading.unregister();
        }
    }

    /**
     * Parses sources with every include directive the parse reaches answered by one function.
     *
     * <p>The function is asked with the name of the lines the directive stands in, empty for the
     * sources themselves, and with the one-based position of the directive in them, written in decimal
     * digits because a number handed across from Ruby arrives as a long. It answers with the name and
     * the text of the lines to include, or with nothing when the directive includes nothing. The
     * processor asking it is registered for the length of the parse and taken off again after it,
     * however the parse turns out, for the same reason the complaint handler of a parse is. The engine
     * is shared, so the processor answers only a parse carrying the function, on the thread running
     * it, and any other parse meanwhile keeps the ordinary include processing. What the
     * parse complains about is not collected, since the parse is read only for which directives it
     * reached.
     *
     * @param text   the sources to parse
     * @param answer what the lines each reached directive includes are
     */
    public void preprocessed(String text, BiFunction<String, String, List<String>> answer) {
        whileHolding(this.calls().readLock(), () -> this.confirmed(text, answer));
    }

    private void confirmed(String text, BiFunction<String, String, List<String>> answer) {
        ExtensionGroup group = this.confirming();
        try {
            this.engine.load(
                text,
                Options.builder().sourcemap(true).safe(SafeMode.SAFE)
                    .attributes(Attributes.builder().attribute("adocent-include-answer", answer).build()).build()
            );
        } finally {
            group.unregister();
        }
    }

    /**
     * Parses sources with attributes set ahead of them, telling which of their lines the parse keeps.
     *
     * <p>A line is kept when the conditionals around it hold, decided the way the parse decides them:
     * against the attributes handed over here, which the sources cannot set again, and against those
     * the sources set before the conditional. The preprocessor recording the lines is registered for
     * the length of the parse and taken off again after it, however the parse turns out, and it
     * records only for a parse carrying somewhere to record to, so any other parse meanwhile is read
     * as it always is. What the parse complains about is not collected, since the parse is read only
     * for which lines it kept.
     *
     * @param text       the sources to parse
     * @param attributes the attributes set ahead of the sources
     * @param reached    what is told the one-based number of every line the parse keeps, possibly
     *                   more than once for the same line
     */
    public void reached(String text, Map<String, String> attributes, LongConsumer reached) {
        AttributesBuilder set = Attributes.builder();
        attributes.forEach(set::attribute);
        Options options = Options.builder().sourcemap(true).safe(SafeMode.SAFE)
            .attributes(set.attribute("adocent-line-reach", reached).build()).build();
        whileHolding(this.calls().readLock(), () -> this.traced(text, options));
    }

    @SneakyThrows
    private void traced(String text, Options options) {
        ExtensionGroup group = this.engine.createGroup()
            .loadRubyClass(new ByteArrayInputStream(new CarriedResource("/embedded/reading/line-reach.rb").bytes()))
            .rubyPreprocessor("AdocentLineReach");
        group.register();
        try {
            this.engine.load(text, options);
        } finally {
            group.unregister();
        }
    }

    /**
     * Renders sources to the page a reader reads.
     *
     * @param text    the sources to render
     * @param options how to render them
     * @return the rendered page
     */
    public String converted(String text, Options options) {
        return holding(this.calls().readLock(), () -> this.engine.convert(text, options));
    }

    /**
     * Converts an original file with a tree transformation scoped to this call.
     *
     * @param document  the original document file
     * @param options   its native conversion options
     * @param processor the conversion-local tree transformation
     * @return the converted document when the options request in-memory output
     */
    public String converted(File document, Options options, Treeprocessor processor) {
        return holding(this.calls().writeLock(), () -> this.prepared(document, options, processor));
    }

    private String prepared(File document, Options options, Treeprocessor processor) {
        ExtensionGroup group = this.preparing(processor);
        group.register();
        try {
            return this.engine.convertFile(document, options);
        } finally {
            group.unregister();
        }
    }

    /**
     * Renders one document file, to wherever the options say the rendering goes.
     *
     * @param document the file to render
     * @param options  how to render it, naming what it is rendered to
     */
    public void rendered(File document, Options options) {
        whileHolding(this.calls().readLock(), () -> this.engine.convertFile(document, options));
    }

    /**
     * Renders an original file with a processor registered only for this conversion.
     *
     * @param document  the original document file
     * @param options   its native conversion options
     * @param processor the conversion-local tree transformation
     */
    public void rendered(File document, Options options, Treeprocessor processor) {
        this.converted(document, options, processor);
    }

    @SneakyThrows
    private ExtensionGroup preparing(Treeprocessor processor) {
        byte[] script = new CarriedResource("/embedded/conversion/section-indexes.rb").bytes();
        try (ByteArrayInputStream source = new ByteArrayInputStream(script)) {
            return this.engine.createGroup().loadRubyClass(source)
                .treeprocessor(processor).rubyTreeprocessor("AdocentSectionIndexes");
        }
    }

    @SneakyThrows
    private ExtensionGroup confirming() {
        byte[] script = new CarriedResource("/embedded/reading/include-confirmation.rb").bytes();
        try (ByteArrayInputStream source = new ByteArrayInputStream(script)) {
            ExtensionGroup group = this.engine.createGroup().loadRubyClass(source)
                .rubyPreprocessor("AdocentIncludeScope")
                .rubyTreeprocessor("AdocentIncludeScopeEnd")
                .rubyIncludeProcessor("AdocentIncludeConfirmation");
            group.register();
            return group;
        }
    }

    @SneakyThrows
    private ExtensionGroup reading() {
        byte[] languages = new CarriedResource("/embedded/reading/code-languages.rb").bytes();
        byte[] titles = new CarriedResource("/embedded/reading/block-titles.rb").bytes();
        byte[] errors = new CarriedResource("/embedded/reading/highlight-errors.rb").bytes();
        byte[] lexing = new CarriedResource("/embedded/reading/rouge-lexing.rb").bytes();
        try (
            ByteArrayInputStream languageSource = new ByteArrayInputStream(languages);
            ByteArrayInputStream titleSource = new ByteArrayInputStream(titles);
            ByteArrayInputStream errorSource = new ByteArrayInputStream(errors);
            ByteArrayInputStream lexingSource = new ByteArrayInputStream(lexing)
        ) {
            ExtensionGroup group = this.engine.createGroup().loadRubyClass(languageSource).loadRubyClass(titleSource)
                .loadRubyClass(errorSource).loadRubyClass(lexingSource).rubyTreeprocessor("AdocentCodeLanguages")
                .rubyTreeprocessor("AdocentBlockTitles").rubyTreeprocessor("AdocentHighlightErrors")
                .rubyTreeprocessor("AdocentRougeLexing");
            group.register();
            return group;
        }
    }

    private ReadWriteLock calls() {
        return CALLS.computeIfAbsent(this.engine, _ -> new ReentrantReadWriteLock());
    }

    private static <T> T holding(Lock lock, Supplier<T> call) {
        lock.lock();
        try {
            return call.get();
        } finally {
            lock.unlock();
        }
    }

    private static void whileHolding(Lock lock, Runnable call) {
        lock.lock();
        try {
            call.run();
        } finally {
            lock.unlock();
        }
    }

    /*
     * Every runtime reads cell specifications with the pattern the carried script puts in place of
     * the one Asciidoctor defines, which finds the same matches without the quadratic search. Every
     * runtime also loads the check that holds each path a conversion resolves to the project
     * repository, which does nothing for a document that is not handed the repository, as no document
     * a run only reads is.
     */
    @SneakyThrows
    private static Asciidoctor started() {
        SILENCED.setLevel(Level.OFF);
        CarriedRubyJars.confined();
        Asciidoctor engine = Asciidoctor.Factory.create();
        String scripts = SCRIPTS.stream()
            .map(script -> new CarriedResource(script).text())
            .collect(Collectors.joining(System.lineSeparator()));
        try (ByteArrayInputStream source = new ByteArrayInputStream(scripts.getBytes(StandardCharsets.UTF_8))) {
            engine.rubyExtensionRegistry().loadClass(source);
        }
        return engine;
    }
}
