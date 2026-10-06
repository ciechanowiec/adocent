package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.document.AnchorIdentifier;
import eu.ciechanowiec.adocent.document.AuthorWording;
import eu.ciechanowiec.adocent.document.CrossReferences;
import eu.ciechanowiec.adocent.document.SourceFragment;
import eu.ciechanowiec.adocent.facts.BodyParagraph;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Explicit definition introductions and native paragraph scopes from the existing document model.
 *
 * @param document   the already parsed input
 * @param passages   independent native prose owners
 * @param vocabulary the effective document vocabulary
 */
record DefinitionInventory(Document document, List<DefinitionPassage> passages, Vocabulary vocabulary) {

    private static final Pattern DECLARATION = Pattern.compile(
        "(?<!\\\\)\\[\\[(" + AnchorIdentifier.TOKEN + ")]]_"
            + "([\\p{L}\\p{M}](?:[\\p{L}\\p{M}\\p{N}'\\s-]*[\\p{L}\\p{M}\\p{N}])?)_(?![\\p{L}\\p{M}\\p{N}_])"
    );

    DefinitionInventory {
        passages = List.copyOf(passages);
    }

    DefinitionInventory(ParsedDocument parsed, Vocabulary vocabulary) {
        this(parsed.document(), passages(parsed), vocabulary);
    }

    private static List<DefinitionPassage> passages(ParsedDocument parsed) {
        Document document = parsed.document();
        AuthorWording wording = new AuthorWording(parsed);
        DocumentSource masked = wording.masked();
        return parsed.facts().structure().references().paragraphs().stream().map(
            body -> {
                SourceFragment fragment = fragment(document.source(), body);
                return new DefinitionPassage(
                    new ReferenceParagraph(fragment, new CrossReferences(fragment.raw()).all()),
                    fragment(masked, body).raw(), wording.inline(fragment.raw()), body.paragraph().sentences()
                );
            }
        ).distinct().toList();
    }

    private static SourceFragment fragment(DocumentSource source, BodyParagraph body) {
        return new SourceFragment(
            source, body.position(), body.paragraph().span().startColumn(), body.lineCount(), body.lastColumn()
        );
    }

    List<DefinitionTerm> terms() {
        DefinitionClause clause = new DefinitionClause(this.document().language());
        DefinedName names = new DefinedName(this.document().language(), this.vocabulary());
        return this.passages().stream().flatMap(
            passage -> DECLARATION.matcher(passage.raw()).results()
                .filter(match -> passage.live(match.start(2), match.end(2)))
                .filter(match -> clause.nominal(passage.raw().substring(match.end())))
                .filter(match -> this.unique(match.group(1)))
                .map(match -> term(match, passage, names))
        ).toList();
    }

    private static DefinitionTerm term(MatchResult match, DefinitionPassage passage, DefinedName names) {
        String written = ReferenceWords.plain(match.group(2));
        boolean opening = passage.initial(match.start());
        return new DefinitionTerm(
            match.group(1), names.established(written, opening), passage, names.ambiguousInitial(written, opening)
        );
    }

    private boolean unique(String identifier) {
        return this.document().markup().anchors().stream().filter(anchor -> anchor.id().equals(identifier)).count()
            == 1;
    }
}
