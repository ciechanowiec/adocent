package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Locale;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * The words of one heading that establish which case the heading is written in.
 *
 * <p>Both languages hold a heading to a case, and both have to decide the same question first: which
 * of the words a heading is written from say anything about its case. An acronym, an identifier and
 * a word with a capital inside it are capitalized whatever case the heading is written in, and so is
 * a word a style names as an exception, so none of them establishes anything. What is left are the
 * ordinary words, and a rule about the case of a heading reads those alone.
 *
 * <p>A name whose case is fixed and written wholly in lower case looks like an ordinary word that
 * lost its capital, so the shape of it settles nothing and the document is asked instead. A word the
 * vocabulary of the document fixes the case of is a word the project stated the spelling of, and a
 * heading writing that spelling writes the name rather than a word to be judged.
 *
 * @param wording    the heading content as a reader reads it
 * @param excepted   the words a style accepts however they are cased
 * @param vocabulary the vocabulary the document declares its own terms in
 */
public record HeadingCase(String wording, List<String> excepted, Vocabulary vocabulary) {

    private static final Pattern WORD = Pattern.compile("\\p{L}[\\p{L}'-]*");

    /**
     * Copies the exceptions so that the reading stays the reading the rule declared.
     */
    public HeadingCase {
        excepted = List.copyOf(excepted);
    }

    @Override
    public List<String> excepted() {
        return List.copyOf(this.excepted);
    }

    /**
     * Gives the words of the heading that establish which case it is written in.
     *
     * @return those words, in the order the heading writes them
     */
    public List<String> ordinary() {
        return WORD.matcher(this.wording())
            .results()
            .map(MatchResult::group)
            .filter(word -> !this.excepted().contains(word))
            .filter(word -> !this.vocabulary().fixes(word))
            .filter(HeadingCase::plain)
            .toList();
    }

    /**
     * Says whether a word of a heading opens with a capital letter.
     *
     * @param word the word to read
     * @return whether the first letter of it is a capital
     */
    public static boolean capitalized(String word) {
        return Character.isUpperCase(word.charAt(0));
    }

    /*
     * A word written wholly in capitals is an acronym, and a word carrying a capital after its first
     * letter is an identifier or a product name. Either one is written the way it is written whatever
     * case the heading around it takes.
     */
    private static boolean plain(String word) {
        return !word.equals(word.toUpperCase(Locale.ROOT))
            && word.chars().skip(1).noneMatch(Character::isUpperCase);
    }
}
