package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.SourceLocatorMessage;
import eu.ciechanowiec.adocent.facts.message.SourceMailMessage;
import eu.ciechanowiec.adocent.facts.term.DocumentTerm;
import eu.ciechanowiec.adocent.facts.term.LocatorWord;
import eu.ciechanowiec.adocent.rule.source.locator.LocatorPlace;
import eu.ciechanowiec.adocent.rule.source.locator.Worded;
import eu.ciechanowiec.adocent.rule.source.mail.SentMoment;
import java.util.List;
import java.util.Optional;
import lombok.experimental.UtilityClass;

/**
 * The wording a test expects of a finding about a source, in the language of the checked text.
 *
 * <p>The tests of the group run their scenarios in both languages, and the places a finding names are
 * written the way a locator of that language writes them, so the expectation is worded through the
 * same catalog as the finding rather than spelled out twice.
 */
@UtilityClass
final class SourceSaid {

    private static final String RANGE = "-";

    /**
     * Words a catalogued message in one language.
     *
     * @param language  the language of the checked text
     * @param message   the identity of the message
     * @param arguments the values the message names, places among them
     * @return the message
     */
    static String said(Language language, DocumentTerm message, Object... arguments) {
        return Worded.of(message, arguments).in(language);
    }

    /**
     * Names lines of a file.
     *
     * @param at a line number or a range of them
     * @return the place
     */
    static Worded lines(String at) {
        return LocatorPlace.of(at.contains(RANGE) ? LocatorWord.LINES : LocatorWord.LINE, at);
    }

    /**
     * Names pages of a file.
     *
     * @param at a page number or a range of them
     * @return the place
     */
    static Worded pages(String at) {
        return LocatorPlace.of(at.contains(RANGE) ? LocatorWord.PAGES : LocatorWord.PAGE, at);
    }

    /**
     * Names a cell of a worksheet.
     *
     * @param sheet the worksheet
     * @param at    the cell
     * @return the place
     */
    static Worded cell(String sheet, String at) {
        return new LocatorPlace(Optional.of(sheet), LocatorWord.CELL, at);
    }

    /**
     * Names rows of a worksheet.
     *
     * @param sheet the worksheet
     * @param at    a row number or a range of them
     * @return the place
     */
    static Worded rows(String sheet, String at) {
        return new LocatorPlace(Optional.of(sheet), at.contains(RANGE) ? LocatorWord.ROWS : LocatorWord.ROW, at);
    }

    /**
     * Names a section of a document by its heading.
     *
     * @param name the heading
     * @return the place
     */
    static Worded section(String name) {
        return LocatorPlace.of(LocatorWord.SECTION, "\"%s\"".formatted(name));
    }

    /**
     * Names places one after another.
     *
     * @param places the places
     * @return the list
     */
    static Worded listed(Worded... places) {
        return Worded.listed(List.of(places));
    }

    /**
     * Words a quote standing on other pages than the locator names.
     *
     * @param language the language of the checked text
     * @param locator  the locator as written
     * @param path     the archive path
     * @param places   the pages the quote stands on
     * @return the message
     */
    static String pagesElsewhere(Language language, String locator, String path, Worded places) {
        return said(language, SourceLocatorMessage.PAGES_ELSEWHERE, locator, path, places);
    }

    /**
     * Words a page locator past the end of the file.
     *
     * @param language the language of the checked text
     * @param locator  the locator as written
     * @param path     the archive path
     * @param count    the pages the file has
     * @return the message
     */
    static String noPages(Language language, String locator, String path, int count) {
        SourceLocatorMessage beyond = count == 1 ? SourceLocatorMessage.PAGES_BEYOND_ONE
            : SourceLocatorMessage.PAGES_BEYOND;
        return said(language, beyond, locator, path, count);
    }

    /**
     * Words the addition that the pages of the quote print no number the locator names.
     *
     * @param language the language of the checked text
     * @return the addition
     */
    static String unprinted(Language language) {
        return said(language, SourceLocatorMessage.PAGES_UNPRINTED);
    }

    /**
     * Names a message of a mail file by its sender and the time it was sent.
     *
     * @param sender the sender, as the file writes it
     * @param sent   the time, as a mail header writes it
     * @return the message
     */
    static Worded message(String sender, String sent) {
        SentMoment moment = SentMoment.header(sent).orElseThrow();
        return Worded.of(SourceMailMessage.DESCRIBED, sender, (Worded) moment::described);
    }
}
