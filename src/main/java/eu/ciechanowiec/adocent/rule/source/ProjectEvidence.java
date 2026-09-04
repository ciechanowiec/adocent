package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Function;

/**
 * What the archived sources of a document give the rules that read them, gathered once per document.
 *
 * <p>Three rules read the outcome of one search for the quotes, and two rules read one answer from
 * version control, so each is gathered once and kept for every rule that asks. Both can be gathered
 * ahead of the rules, on the common pool, so that the pictures are being recognized and version
 * control is being asked while the rules about the document's wording read it on the thread of the
 * run, and a rule waits only when it asks what came out. A rule that asks first gathers what it asks
 * for, so a rule run on its own reads what it always read.
 *
 * <p>A failure adocent states about itself inside the gathering reaches the rule that asks as the
 * failure it was, so that a run stops the way it would have stopped had the rule done the reading
 * itself.
 */
public final class ProjectEvidence {

    private static final String UNREAD = "The archived sources could not be read";

    private final ProjectRepository repository;

    private final ConcurrentMap<Path, Gathered<List<QuoteCheck>>> quotes;

    private final ConcurrentMap<Path, Gathered<GitAnswer>> pinnings;

    /**
     * Prepares to gather the evidence of the documents of one project.
     *
     * @param repository the project the archived sources are kept in
     */
    public ProjectEvidence(ProjectRepository repository) {
        this.repository = repository;
        this.quotes = new ConcurrentHashMap<>();
        this.pinnings = new ConcurrentHashMap<>();
    }

    /**
     * Starts searching the quotes of a document in their sources, unless the search is under way.
     *
     * @param document the document whose quotes are searched for
     */
    public void quotesAhead(Document document) {
        this.searched(document);
    }

    /**
     * Starts asking version control about a document and its sources, unless it is being asked.
     *
     * @param document the document whose sources are asked about
     */
    public void pinningAhead(Document document) {
        this.asked(document);
    }

    /**
     * Gives every checkable quote of a document, searched for in the source it was taken from.
     *
     * @param document the document whose quotes are searched for
     * @return one check per checkable quote, in the order the quotes are written
     * @throws FailedRunException when the search stops the run
     */
    List<QuoteCheck> quotes(Document document) {
        return this.searched(document).joined();
    }

    /**
     * Gives what version control says about a document and its archived sources.
     *
     * @param document the document whose sources are asked about
     * @return the state of the document and the sources left unpinned
     * @throws FailedRunException when asking stops the run
     */
    GitAnswer pinning(Document document) {
        return this.asked(document).joined();
    }

    private Gathered<List<QuoteCheck>> searched(Document document) {
        return gathered(this.quotes, document, () -> new QuoteEvidence(this.reading(document)).checks());
    }

    private Gathered<GitAnswer> asked(Document document) {
        return gathered(this.pinnings, document, () -> GitAnswer.of(this.reading(document)));
    }

    private SourceReading reading(Document document) {
        return new SourceReading(document, this.repository);
    }

    private static <T> Gathered<T> gathered(
        ConcurrentMap<Path, Gathered<T>> kept, Document document, Gathering<T> gathering
    ) {
        Function<Path, Gathered<T>> started = _ -> Gathered.started(gathering::gathered, UNREAD);
        return kept.computeIfAbsent(document.input(), started);
    }

    /*
     * One reading of the sources, made on the pool.
     */
    @FunctionalInterface
    private interface Gathering<T> {

        T gathered();
    }
}
