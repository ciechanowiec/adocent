package eu.ciechanowiec.adocent.watch;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ServedAddressTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "images/plan.png|/images/plan.png",
            "docs/images/plan (v2).png|/docs/images/plan%20%28v2%29.png",
            "obrazy/schemat zażółć.png|/obrazy/schemat%20za%C5%BC%C3%B3%C5%82%C4%87.png",
            "a+b/c#d?.svg|/a%2Bb/c%23d%3F.svg"
        }
    )
    void encodesEachSegmentOfThePathAndKeepsTheSlashes(String path, String address) {
        assertEquals(address, new ServedAddress(path).value());
    }
}
