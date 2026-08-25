package eu.ciechanowiec.adocent.api;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/*
 * What a custom rule has to declare about itself. Every declaration is required, because a rule that
 * left one out would be listed beside the built-in rules with a gap where they carry prose.
 */
class RuleDescriptorTest {

    private static final RuleId ID = RuleId.of("Project", "PartyNaming");

    private static final Set<Language> ENGLISH = Set.of(Language.ENGLISH);

    private static final String PROSE = "It says something.";

    @Test
    void appliesOnlyToTheLanguagesItDeclares() {
        RuleDescriptor declared = described(ENGLISH, PROSE, PROSE, PROSE);
        assertTrue(declared.appliesTo(Language.ENGLISH));
        assertFalse(declared.appliesTo(Language.POLISH));
    }

    @Test
    void refusesADescriptorDeclaringNoLanguage() {
        assertRefused("declares no language", () -> described(Set.of(), PROSE, PROSE, PROSE));
    }

    @Test
    void refusesADescriptorLeavingTheSummaryBlank() {
        assertRefused("blank", () -> described(ENGLISH, " ", PROSE, PROSE));
    }

    @Test
    void refusesADescriptorLeavingTheRationaleBlank() {
        assertRefused("blank", () -> described(ENGLISH, PROSE, "", PROSE));
    }

    @Test
    void refusesADescriptorLeavingTheFailingExampleBlank() {
        assertRefused("blank", () -> described(ENGLISH, PROSE, PROSE, "\t"));
    }

    private static void assertRefused(CharSequence stated, Executable described) {
        FailedRunException refused = assertThrows(FailedRunException.class, described);
        String diagnostic = String.valueOf(refused.getMessage());
        assertTrue(diagnostic.contains(stated), diagnostic);
        assertTrue(diagnostic.contains(ID.toString()), diagnostic);
    }

    private static RuleDescriptor described(
        Set<Language> languages, String summary, String rationale, String example
    ) {
        return new RuleDescriptor(ID, languages, summary, rationale, example);
    }
}
