package eu.ciechanowiec.adocent.watch;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.watch.CommittedImages.CommittedImage;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class CommittedImagesTest {

    private static final String SHA1 = "0123456789abcdef0123456789abcdef01234567";

    private static final String SHA256 = "00112233445566778899aabbccddeeff00112233445566778899aabbccddeeff";

    private static final JsonNode NO_BLOBS = JsonMapper.shared().createObjectNode();

    @Test
    void keepsTheCarriedBytesOfEachImageWithTheTypeItsFileIsServedAs() {
        CommittedImages images = CommittedImages.NONE.next(
            pictures(picture("images/plan.png", SHA1), picture("images/flow.svg", SHA256)),
            blobs(SHA1, "plan", SHA256, "flow")
        );
        assertEquals(Set.of(SHA1, SHA256), images.held());
        assertImage(images.at(SHA1), "image/png", "plan");
        assertImage(images.at(SHA256), "image/svg+xml", "flow");
    }

    @Test
    void keepsTheBytesAlreadyHeldWhenTheAnswerCarriesNone() {
        CommittedImages first = CommittedImages.NONE.next(pictures(picture("plan.png", SHA1)), blobs(SHA1, "plan"));
        CommittedImages second = first.next(pictures(picture("plan.png", SHA1)), NO_BLOBS);
        assertImage(second.at(SHA1), "image/png", "plan");
    }

    @Test
    void forgetsTheImagesARenderingNoLongerShows() {
        CommittedImages first = CommittedImages.NONE.next(pictures(picture("plan.png", SHA1)), blobs(SHA1, "plan"));
        CommittedImages second = first.next(JsonMapper.shared().createArrayNode(), NO_BLOBS);
        assertEquals(Set.of(), second.held());
        assertEquals(Optional.empty(), second.at(SHA1));
    }

    @Test
    void holdsNoImageWhoseNameOrBytesAreMalformedOrMissing() {
        JsonNode pictures = JsonMapper.shared().readTree(
            "[{\"path\":\"a.png\",\"was\":\"ABC\"},{\"path\":\"b.png\"},{\"was\":\"%s\"},"
                .formatted(SHA1)
                + "{\"path\":\"c.png\",\"was\":\"%s\"},{\"path\":\"d.png\",\"was\":\"%s\"}]".formatted(SHA256, SHA1)
        );
        JsonNode blobs = JsonMapper.shared().readTree(
            "{\"ABC\":\"YQ==\",\"%s\":\"not base64!\"}".formatted(SHA256)
        );
        assertEquals(Set.of(), CommittedImages.NONE.next(pictures, blobs).held());
        JsonNode numbered = JsonMapper.shared().readTree("{\"%s\":3}".formatted(SHA1));
        assertEquals(Set.of(), CommittedImages.NONE.next(pictures(picture("a.png", SHA1)), numbered).held());
    }

    @Test
    void tellsAWellFormedObjectNameFromAnyOtherField() {
        JsonMapper mapper = JsonMapper.shared();
        assertTrue(CommittedImages.named(mapper.getNodeFactory().stringNode(SHA1)));
        assertTrue(CommittedImages.named(mapper.getNodeFactory().stringNode(SHA256)));
        assertFalse(CommittedImages.named(mapper.getNodeFactory().stringNode(SHA1.substring(2))));
        assertFalse(CommittedImages.named(mapper.getNodeFactory().stringNode(SHA1 + "00")));
        assertFalse(CommittedImages.named(mapper.getNodeFactory().numberNode(1)));
    }

    private static void assertImage(Optional<CommittedImage> held, String type, String text) {
        CommittedImage image = held.orElseThrow();
        assertEquals(type, image.type());
        assertArrayEquals(text.getBytes(StandardCharsets.US_ASCII), image.body());
    }

    private static String picture(String path, String object) {
        return "{\"path\":\"%s\",\"was\":\"%s\",\"uses\":[]}".formatted(path, object);
    }

    private static JsonNode pictures(String... pictures) {
        return JsonMapper.shared().readTree("[" + String.join(",", pictures) + "]");
    }

    private static JsonNode blobs(String... objectsAndTexts) {
        StringBuilder written = new StringBuilder("{");
        for (int index = 0; index < objectsAndTexts.length; index += 2) {
            String bytes = Base64.getEncoder()
                .encodeToString(objectsAndTexts[index + 1].getBytes(StandardCharsets.US_ASCII));
            written.append(index == 0 ? "" : ",").append("\"%s\":\"%s\"".formatted(objectsAndTexts[index], bytes));
        }
        return JsonMapper.shared().readTree(written.append('}').toString());
    }
}
