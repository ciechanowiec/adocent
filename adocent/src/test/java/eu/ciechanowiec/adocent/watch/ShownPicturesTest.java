package eu.ciechanowiec.adocent.watch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ShownPicturesTest {

    private static final String OBJECT = "0123456789abcdef0123456789abcdef01234567";

    private static final JsonNode PICTURES = JsonMapper.shared().readTree(
        ("[{\"path\":\"images/plan v2.png\",\"was\":\"%s\",\"uses\":[[\"README.adoc\",3]]},"
            + "{\"path\":\"images/new.png\",\"uses\":[[\"part.adoc\",1]]},{\"path\":4}]").formatted(OBJECT)
    );

    private static final JsonNode BLOBS = JsonMapper.shared().readTree("{\"%s\":\"cGxhbg==\"}".formatted(OBJECT));

    @Test
    void writesEachImageWithTheAddressesItIsServedAt() {
        CommittedImages held = CommittedImages.NONE.next(PICTURES, BLOBS);
        JsonNode expected = JsonMapper.shared().readTree(
            ("[{\"path\":\"images/plan v2.png\",\"now\":\"/images/plan%%20v2.png?update=5\",\"added\":false,"
                + "\"was\":\"/_adocent/committed/%s\",\"uses\":[[\"README.adoc\",3]]},"
                + "{\"path\":\"images/new.png\",\"now\":\"/images/new.png?update=5\",\"added\":true,"
                + "\"uses\":[[\"part.adoc\",1]]}]").formatted(OBJECT)
        );
        assertEquals(expected, new ShownPictures(held, 5).of(PICTURES));
    }

    @Test
    void leavesOutTheAddressAsItWasWhileItsBytesArentHeld() {
        JsonNode shown = new ShownPictures(CommittedImages.NONE, 1).of(PICTURES).get(0);
        assertFalse(shown.path("added").asBoolean());
        assertTrue(shown.path("was").isMissingNode());
    }

    @Test
    void readsUsesOfTheWrongShapeAsNone() {
        JsonNode pictures = JsonMapper.shared().readTree("[{\"path\":\"a.png\",\"uses\":\"none\"}]");
        JsonNode shown = new ShownPictures(CommittedImages.NONE, 1).of(pictures).get(0);
        assertEquals(JsonMapper.shared().createArrayNode(), shown.path("uses"));
    }
}
