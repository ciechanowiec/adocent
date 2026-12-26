package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.Gathered;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.git.GitAnswer;
import eu.ciechanowiec.adocent.rule.source.quote.QuoteCheck;
import eu.ciechanowiec.adocent.rule.source.quote.QuoteEvidence;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Function;

/**
 * What the archived sources of a document give the rules that read them, gathered once per document.
 *
 * <p>The rules about quotes read the outcome of one search for the quotes, and the rules about
 * pinning read one answer from version control, so each is gathered once and kept for every rule
 * that asks. Both can be gathered ahead of the rules, on the common pool, so that the pictures are
 * being recognized and version control is being asked while the rules about the document's wording
 * read it on the thread of the run, and a rule waits only when it asks what came out. The digests of
 * the archived files are gathered ahead the same way, because an archive can run to hundreds of
 * megabytes and hashing it last would leave the run waiting on it alone. A rule that asks first
 * gathers what it asks for, so a rule run on its own reads what it always read.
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

    private final ConcurrentMap<Path, Gathered<List<Finding>>> digests;

    /**
     * Prepares to gather the evidence of the documents of one project.
     *
     * @param repository the project the archived sources are kept in
     */
    public ProjectEvidence(ProjectRepository repository) {
        this.repository = repository;
        this.quotes = new ConcurrentHashMap<>();
        this.pinnings = new ConcurrentHashMap<>();
        this.digests = new ConcurrentHashMap<>();
    }

    /**
     * Starts searching the quotes of a document in their sources, unless the search is under way.
     *
     * @param parsed the document whose quotes are searched for
     */
    public void quotesAhead(ParsedDocument parsed) {
        this.searched(parsed);
    }

    /**
     * Starts asking version control about a document and its sources, unless it is being asked.
     *
     * @param parsed the document whose sources are asked about
     */
    public void pinningAhead(ParsedDocument parsed) {
        this.asked(parsed);
    }

    /**
     * Starts hashing the archived files of a document, unless the hashing is under way.
     *
     * @param parsed the document whose archived files are hashed
     */
    public void digestsAhead(ParsedDocument parsed) {
        this.hashed(parsed);
    }

    /**
     * Gives every checkable quote of a document, searched for in the source it was taken from.
     *
     * @param parsed the document whose quotes are searched for
     * @return one check per checkable quote, in the order the quotes are written
     * @throws FailedRunException when the search stops the run
     */
    List<QuoteCheck> quotes(ParsedDocument parsed) {
        return this.searched(parsed).joined();
    }

    /**
     * Gives what version control says about a document and its archived sources.
     *
     * @param parsed the document whose sources are asked about
     * @return the state of the document and the sources left unpinned
     * @throws FailedRunException when asking stops the run
     */
    GitAnswer pinning(ParsedDocument parsed) {
        return this.asked(parsed).joined();
    }

    /**
     * Gives the entries of a document whose archived bytes differ from the digest they record.
     *
     * @param parsed the document whose archived files are hashed
     * @return the mismatches, in entry order
     * @throws FailedRunException when hashing stops the run
     */
    List<Finding> digests(ParsedDocument parsed) {
        return this.hashed(parsed).joined();
    }

    private Gathered<List<Finding>> hashed(ParsedDocument parsed) {
        return gathered(this.digests, parsed, () -> DigestMatches.mismatches(this.reading(parsed)));
    }

    private Gathered<List<QuoteCheck>> searched(ParsedDocument parsed) {
        return gathered(this.quotes, parsed, () -> new QuoteEvidence(this.reading(parsed)).checks());
    }

    private Gathered<GitAnswer> asked(ParsedDocument parsed) {
        return gathered(this.pinnings, parsed, () -> GitAnswer.of(this.reading(parsed)));
    }

    private SourceReading reading(ParsedDocument parsed) {
        return new SourceReading(parsed, this.repository);
    }

    private static <T> Gathered<T> gathered(
        ConcurrentMap<Path, Gathered<T>> kept, ParsedDocument parsed, Gathering<T> gathering
    ) {
        Function<Path, Gathered<T>> started = _ -> Gathered.started(gathering::gathered, UNREAD);
        return kept.computeIfAbsent(parsed.document().input(), started);
    }

    /*
     * One reading of the sources, made on the pool.
     */
    @FunctionalInterface
    private interface Gathering<T> {

        T gathered();
    }
}
