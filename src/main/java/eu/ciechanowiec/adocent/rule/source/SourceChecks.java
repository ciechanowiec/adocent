package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * The checks of the source group, handed out together.
 *
 * <p>Every rule of the group reads the project as well as the document, because a source is a file
 * kept beside the document and a claim about that file is a claim about the project. The project is
 * therefore taken once here and given to each check, rather than looked for again by each of them.
 *
 * <p>The checks are listed in three readings of a citation - the record of the source, the file the
 * record points at, and the quote taken out of that file - and are then handed out under the name of
 * the rule each reports. Naming the order rather than resting on the order the lists happen to be
 * written in is what keeps the findings of one document reported the same way however they are
 * grouped here.
 *
 * @param repository the project the documents being checked belong to
 */
public record SourceChecks(ProjectRepository repository) {

    /**
     * Gives every check of the group.
     *
     * @return the checks, in the order of the rules they report
     */
    public List<BuiltInCheck> all() {
        return Stream.of(this.described(), this.reached(), this.quoted())
            .flatMap(List::stream)
            .sorted(Comparator.comparing(check -> check.id().name()))
            .toList();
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
     * The rules that read the file the entry points at: whether it is there at all, and whether the
     * bytes the citation rests on are pinned by the repository that keeps it.
     */
    private List<BuiltInCheck> reached() {
        return List.of(
            new DraftPinned(this.repository()),
            new FileExists(this.repository()),
            new GitPinned(this.repository()),
            new GitPinnedDraft(this.repository())
        );
    }

    /*
     * The rules that read the quote out of that file: whether the text carries it, whether the file
     * gave up any text at all, and whether the text was recognized rather than written.
     */
    private List<BuiltInCheck> quoted() {
        return List.of(
            new QuoteFound(this.repository()),
            new QuoteOcr(this.repository()),
            new QuoteUnverifiable(this.repository())
        );
    }
}
