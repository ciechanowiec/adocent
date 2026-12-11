package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.TerminologyMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.Bilingual;
import eu.ciechanowiec.adocent.rule.wording.NamedWording;
import eu.ciechanowiec.adocent.rule.wording.SwappedWording;
import eu.ciechanowiec.adocent.rule.wording.WordingCase;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;

/**
 * Objects to a term written in a spelling other than the one the word list fixes.
 *
 * <p>The corpus is matched case for case, because several of its entries are about case alone: a
 * product name written in the wrong case is a different word from the product. Complete names
 * declared in the project vocabulary retain their exact spelling. An entry offering several words
 * names each of them, so the writer chooses one rather than copying the whole list.
 *
 * @param vocabulary the project's exact declared names
 */
record WordList(Vocabulary vocabulary) implements BuiltInCheck {

    private static final Bilingual<SwappedWording> SWEEP = Bilingual.of(
        language -> SwappedWording.of(
            "terminology/word-list-%s".formatted(language.label()),
            WordingCase.EXACT
        )
    );

    @Override
    public RuleId id() {
        return TerminologyChecks.rule("WordList");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        NamedWording names = new NamedWording(document, this.vocabulary());
        WordingCatalog wording = WordingCatalog.carried();
        return SWEEP.in(parsed).found(
            parsed, wording.text(TerminologyMessage.WORD_LIST_SPELLING, document.language()),
            wording.text(TerminologyMessage.WORD_LIST_CHOICES, document.language())
        ).stream().filter(finding -> names.outside(finding.span())).toList();
    }
}
