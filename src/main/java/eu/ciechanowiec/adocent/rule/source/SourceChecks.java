package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * The checks of the source group, handed out together.
 *
 * <p>Every rule of the group reads the project as well as the document, because a source is a file
 * kept beside the document and a claim about that file is a claim about the project. The project is
 * therefore taken once here and given to each check, rather than looked for again by each of them,
 * and so is the evidence the archived sources give, which several checks read and one reading
 * suffices for.
 *
 * <p>The checks are listed in three readings of a citation - the record of the source, the file the
 * record points at, and the quote taken out of that file - and are then handed out under the name of
 * the rule each reports. Naming the order rather than resting on the order the lists happen to be
 * written in is what keeps the findings of one document reported the same way however they are
 * grouped here.
 *
 * <p>The checks about a quote are handed out apart from the rest as well, because searching for a
 * quote means recognizing the pictures it was taken from, which is the slowest thing a run does. A
 * run that asks for them last, and asks for the evidence ahead, has the pictures recognized while
 * every other rule reads the document.
 *
 * @param repository the project the documents being checked belong to
 * @param evidence   what the archived sources of a document give the checks, gathered once each
 */
public record SourceChecks(ProjectRepository repository, ProjectEvidence evidence) {

    private static final Comparator<BuiltInCheck> BY_NAME = Comparator.comparing(check -> check.id().name());

    /**
     * Prepares the checks of one project, with evidence of their own.
     *
     * @param repository the project the documents being checked belong to
     */
    public SourceChecks(ProjectRepository repository) {
        this(repository, new ProjectEvidence(repository));
    }

    /**
     * Gives every check of the group.
     *
     * @return the checks, in the order of the rules they report
     */
    public List<BuiltInCheck> all() {
        return Stream.of(this.described(), this.reached(), this.quoted())
            .flatMap(List::stream)
            .sorted(BY_NAME)
            .toList();
    }

    /**
     * Gives the checks that read the record of a source and the file it points at.
     *
     * @return those checks, in the order of the rules they report
     */
    public List<BuiltInCheck> ahead() {
        return Stream.of(this.described(), this.reached())
            .flatMap(List::stream)
            .sorted(BY_NAME)
            .toList();
    }

    /**
     * Gives the checks that read a quote out of the file it was taken from.
     *
     * @return those checks, in the order of the rules they report
     */
    public List<BuiltInCheck> deferred() {
        return this.quoted().stream().sorted(BY_NAME).toList();
    }

    /**
     * Starts gathering, ahead of the checks, the evidence the checks that run will read.
     *
     * <p>Only what a check that runs would read is gathered, so a project that has turned the rules
     * about quotes off has no picture recognized on their account.
     *
     * @param parsed the document the checks are about to read, with its native facts
     * @param runs   which checks the run lets through
     */
    public void gathered(ParsedDocument parsed, Predicate<? super BuiltInCheck> runs) {
        if (this.quoted().stream().anyMatch(runs)) {
            this.evidence().quotesAhead(parsed);
        }
        if (this.pinned().stream().anyMatch(runs)) {
            this.evidence().pinningAhead(parsed);
        }
        if (runs.test(new DigestMatches(this.evidence()))) {
            this.evidence().digestsAhead(parsed);
        }
    }

    /*
     * The rules that read the bibliography entry as a record: which class it states, which fields
     * its type has, and whether an unsettled source says what is left to do about it.
     */
    private List<BuiltInCheck> described() {
        return List.of(
            new ClassSchema(this.repository()),
            new FieldSchema(this.repository()),
            new StatusRequired(this.repository()),
            new TypeSchema(this.repository())
        );
    }

    /*
     * The rules that read the file the entry points at: whether it is there at all, whether an email
     * entry records the sender and sending time of the message it holds, and whether the bytes the
     * citation rests on are pinned by the repository that keeps it.
     */
    private List<BuiltInCheck> reached() {
        return Stream.concat(
            new ArchiveChecks(this.repository(), this.evidence()).all().stream(), this.pinned().stream()
        ).toList();
    }

    private List<BuiltInCheck> pinned() {
        return List.of(
            new GitPinned(this.evidence()), new GitPinnedDraft(this.evidence()), new LineEndings(this.evidence())
        );
    }

    /*
     * The rules that read the quote out of that file: whether the text carries it, whether it stands
     * on the lines its locator names, whether the file gave up any text at all, and whether the text
     * was recognized rather than written.
     */
    private List<BuiltInCheck> quoted() {
        return List.of(
            new QuoteFound(this.evidence()),
            new QuoteLocated(this.evidence()),
            new QuoteOcr(this.evidence()),
            new QuoteUnverifiable(this.evidence())
        );
    }
}
