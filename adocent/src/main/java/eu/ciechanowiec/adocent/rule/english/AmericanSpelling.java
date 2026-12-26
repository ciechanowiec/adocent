package eu.ciechanowiec.adocent.rule.english;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import eu.ciechanowiec.adocent.rule.wording.WordingCase;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;

/**
 * Objects to a word spelled the British way, naming the American spelling that replaces it.
 *
 * <p>The corpus is matched however the word is cased, because a spelling is the same spelling
 * wherever a sentence puts it. Its first entry is an inflection rather than a word, which is what
 * lets four entries cover every verb the two spellings divide on.
 *
 * <p>A word standing inside an exact name the vocabulary declares is passed over, because the owner
 * of a name settles how it is spelled and a document naming it has no other spelling available. The
 * same word written outside that name is read as the document's own choice and matched as such.
 *
 * @param vocabulary the vocabulary the document declares its own names in
 */
record AmericanSpelling(Vocabulary vocabulary) implements BuiltInCheck {

    private static final String MESSAGE = "'%s' is British spelling; American English writes '%s'";

    private static final BannedWording SWEEP = BannedWording.of(
        "english/american-spelling",
        WordingCase.ANY
    );

    @Override
    public RuleId id() {
        return EnglishChecks.rule("AmericanSpelling");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed, this.vocabulary(), MESSAGE, british -> new AmericanForm(british).american());
    }
}
