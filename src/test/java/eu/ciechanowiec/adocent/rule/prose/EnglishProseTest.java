package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.LanguageText;
import eu.ciechanowiec.adocent.rule.prose.fluff.Patronizing;
import eu.ciechanowiec.adocent.rule.prose.fluff.TooWordy;
import eu.ciechanowiec.adocent.rule.prose.grammar.BuriedVerb;
import eu.ciechanowiec.adocent.rule.prose.mechanics.Repetition;
import eu.ciechanowiec.adocent.rule.prose.precision.Needless;
import eu.ciechanowiec.adocent.rule.prose.precision.Uncomparables;
import eu.ciechanowiec.adocent.rule.prose.voice.Apologizing;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * How the wordiness, needless-variant, absolute-adjective, apology, repetition, buried-verb and
 * task-label rules read ordinary English that shares words with the wording they object to.
 *
 * <p>The accepted sentences are the English counterparts of the Polish sentences that share a stem
 * or a word with an entry: a notice period without "of time", a count after "at least", a need
 * stated without an apology, a verb after a noun of the same stem, and a light verb or a task named
 * without the construction the rule reads.
 */
class EnglishProseTest {

    @TempDir
    private Path root;

    static Stream<Arguments> rejected() {
        return Stream.of(
            Arguments.of(new TooWordy(), "The lease ends after a period of time."),
            Arguments.of(new TooWordy(), "The readings were compared in the month of July."),
            Arguments.of(new TooWordy(), "The form is ready at this point in time."),
            Arguments.of(new TooWordy(), "Assistance with the fees is available."),
            Arguments.of(new TooWordy(), "Ask the Tuition office for assistance."),
            Arguments.of(new TooWordy(), "The form goes to the Registry. Assistance Desk staff reply within a day."),
            Arguments.of(new TooWordy(), "Utilize Docker for the builds."),
            Arguments.of(new Needless(), "The decision is revokable."),
            Arguments.of(new Needless(), "Benefits such as for example a pension count as income."),
            Arguments.of(new TooWordy(), "The method has been widely utilized in coral farms."),
            Arguments.of(new TooWordy(), "The farm utilizes fragments of adult colonies."),
            Arguments.of(new TooWordy(), "Utilizing fragments speeds up the growth."),
            Arguments.of(new TooWordy(), "As a result of the outage, the queue grew."),
            Arguments.of(new TooWordy(), "The cause is unknown as yet."),
            Arguments.of(new TooWordy(), "As of now, the form is closed."),
            Arguments.of(new Uncomparables(), "This copy is the least complete."),
            Arguments.of(new Uncomparables(), "The new setting is very unique."),
            Arguments.of(new Apologizing(), "More research is needed."),
            Arguments.of(new Repetition(), "The culvert culvert carried the flow."),
            Arguments.of(new BuriedVerb(), "The analyst performs an analysis of the data."),
            Arguments.of(new Patronizing(), "Replacing the bulbs is easy - follow the steps.")
        );
    }

    static Stream<Arguments> accepted() {
        return Stream.of(
            Arguments.of(new TooWordy(), "The notice period is three months."),
            Arguments.of(new TooWordy(), "The technician compares the readings twice a month."),
            Arguments.of(new TooWordy(), "In some cases, the patients feel worse after the first dose."),
            Arguments.of(new TooWordy(), "In most cases, the patch applies cleanly."),
            Arguments.of(new TooWordy(), "You may lose some or all of the money you invest."),
            Arguments.of(new TooWordy(), "The tenant keeps a residence in the city."),
            Arguments.of(new TooWordy(), "The Tuition Assistance Top-Up covers the rest of the fee."),
            Arguments.of(new TooWordy(), "Apply through the Victim Assistance Program."),
            Arguments.of(new TooWordy(), "Staff at the Assistance Center answer calls."),
            Arguments.of(new Needless(), "Alerts arrive as cell phone text messages."),
            Arguments.of(new Needless(), "Keep the cell-phone charger in the bag."),
            Arguments.of(new Needless(), "Benefits such as a pension count as income."),
            Arguments.of(new Needless(), "Benefits, for example a pension, count as income."),
            Arguments.of(new TooWordy(), "The farm uses fragments of adult colonies."),
            Arguments.of(new TooWordy(), "The utility company reads the meter."),
            Arguments.of(new TooWordy(), "It is as easy to cancel as to subscribe."),
            Arguments.of(new TooWordy(), "The header lets the server set cookies as well as to read them."),
            Arguments.of(new TooWordy(), "The form is short so as to fit on one page."),
            Arguments.of(new TooWordy(), "The notice informs users as to the cause."),
            Arguments.of(new Uncomparables(), "The new culvert needs a cross-section at least one third larger."),
            Arguments.of(new Uncomparables(), "The most intense rainfall fell on a single day."),
            Arguments.of(new Uncomparables(), "The full backup covers the whole disk."),
            Arguments.of(new Apologizing(), "The server needs 8 GB of memory."),
            Arguments.of(new Apologizing(), "More disk space is needed for the backup."),
            Arguments.of(new Apologizing(), "The measurements should be repeated next year."),
            Arguments.of(new Repetition(), "Every test tests one path."),
            Arguments.of(new BuriedVerb(), "The tenant performs minor repairs."),
            Arguments.of(new BuriedVerb(), "The analysis took two days."),
            Arguments.of(new Patronizing(), "The tenant performs minor repairs, such as replacing bulbs.")
        );
    }

    static Stream<String> repeatingInEveryForm() {
        return Stream.of(
            "They raised up the banner.",
            "Raise up the lid before you plug in the cable.",
            "The crane raises up the beam.",
            "Raising up the lid exposes the port.",
            "The crowd rose up from the seats.",
            "The crowd ROSE UP from the seats."
        );
    }

    static Stream<String> sharingAWordWithARepetition() {
        return Stream.of(
            "They raised the banner.",
            "The limit can be raised up to 64 GB.",
            "Prices rose up to 5 percent.",
            "The rose upholstery fades in the sun.",
            "Raise the lid and look up.",
            "Raise the crate to the upper shelf."
        );
    }

    @ParameterizedTest
    @MethodSource("repeatingInEveryForm")
    void objectsToAPhraseThatSaysOneThingTwiceInEveryFormOfItsVerb(String text) {
        assertEquals(1, new LanguageText(this.root, Language.ENGLISH).checked(new Needless(), text).size(), text);
    }

    @ParameterizedTest
    @MethodSource("sharingAWordWithARepetition")
    void leavesAloneTheVerbWithoutTheWordThatRepeatsIt(String text) {
        assertEquals(List.of(), new LanguageText(this.root, Language.ENGLISH).checked(new Needless(), text), text);
    }

    @ParameterizedTest
    @MethodSource("rejected")
    void objectsToTheWordingTheRuleReads(BuiltInCheck check, String text) {
        List<Finding> found = new LanguageText(this.root, Language.ENGLISH).checked(check, text);
        assertEquals(1, found.size(), text);
    }

    @ParameterizedTest
    @MethodSource("accepted")
    void leavesOrdinaryEnglishAlone(BuiltInCheck check, String text) {
        assertEquals(List.of(), new LanguageText(this.root, Language.ENGLISH).checked(check, text), text);
    }
}
