package eu.ciechanowiec.adocent.convert.docx.writer.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import org.junit.jupiter.api.Test;

/**
 * A bookmark is named by its identifier where a word processor accepts it, and by a digest otherwise.
 */
class BookmarkNameTest {

    private static final String FORTY = "a".repeat(40);

    @Test
    void namesABookmarkByAnIdentifierOpeningWithALetter() {
        assertEquals("alpha", BookmarkName.of("alpha"));
        assertEquals("żółw", BookmarkName.of("żółw"));
    }

    @Test
    void namesABookmarkByAnIdentifierOfFortyCharacters() {
        assertEquals(FORTY, BookmarkName.of(FORTY));
    }

    @Test
    void namesABookmarkByTheDigestOfAnIdentifierOpeningWithAnUnderscore() {
        assertEquals("Xba8af6b854c2c9740036cad347f063b96c197ee", BookmarkName.of("_alpha"));
    }

    @Test
    void namesABookmarkByTheDigestOfAnIdentifierLongerThanForty() {
        assertEquals("X2cedd6b110e4330b5186478736afa5203c4f9ea", BookmarkName.of(FORTY + "a"));
    }

    @Test
    void namesABookmarkByTheDigestOfAnIdentifierOpeningWithADigit() {
        assertEquals("X1ad43d75ba33f5f8a8956ad2118d0b62f840fa2", BookmarkName.of("1abc"));
    }

    @Test
    void namesABookmarkByTheDigestOfTheEncodedCharactersOfAnIdentifier() {
        assertEquals("X2b53f69c06b387c254df8afea8705d1bcb056c8", BookmarkName.of("_zażółć"));
    }

    @Test
    void refusesToNameABookmarkByADigestTheRuntimeLacks() {
        FailedRunException refusal = assertThrows(FailedRunException.class, () -> BookmarkName.digest("a", "NONE-1"));
        assertEquals("Naming a DOCX bookmark needs NONE-1", refusal.getMessage());
    }

    @Test
    void namesABookmarkOfAnEmptyIdentifierByItsDigest() {
        assertEquals("Xa39a3ee5e6b4b0d3255bfef95601890afd80709", BookmarkName.of(""));
    }
}
