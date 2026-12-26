package eu.ciechanowiec.adocent.watch;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CommittedAddressTest {

    private static final String SHA1 = "0123456789abcdef0123456789abcdef01234567";

    private static final String SHA256 = "00112233445566778899aabbccddeeff00112233445566778899aabbccddeeff";

    @Test
    void readsTheObjectAnAddressNamesAndWritesTheAddressBack() {
        assertEquals(Optional.of(new CommittedAddress(SHA1)), CommittedAddress.at("/_adocent/committed/" + SHA1));
        assertEquals(Optional.of(new CommittedAddress(SHA256)), CommittedAddress.at("/_adocent/committed/" + SHA256));
        assertEquals("/_adocent/committed/" + SHA1, new CommittedAddress(SHA1).path());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "/_adocent/committed/", "/_adocent/committed/0123",
            "/_adocent/committed/0123456789ABCDEF0123456789ABCDEF01234567",
            "/_adocent/committed/0123456789abcdef0123456789abcdef01234567/", "/_adocent/committed/../README.adoc",
            "/0123456789abcdef0123456789abcdef01234567",
            "/_adocent/committed/0123456789abcdef0123456789abcdef0123456789"
        }
    )
    void readsNoObjectFromAnyOtherPath(String path) {
        assertEquals(Optional.empty(), CommittedAddress.at(path));
    }
}
