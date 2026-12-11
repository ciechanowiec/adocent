package eu.ciechanowiec.adocent.rule.source.mail;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * A header value is shown the way a mail client shows it: its encoded words decoded, the whitespace
 * between two of them dropped, and a word that cannot be decoded shown as written.
 */
class EncodedWordsTest {

    private static final int REPLACEMENT = 0xFFFD;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "=?utf-8?q?Pawe=C5=82_W=C3=B3jcik?= <pawel.wojcik@example.pl>|Paweł Wójcik <pawel.wojcik@example.pl>",
            "=?UTF-8?B?UGF3ZcWCIFfDs2pjaWs=?=|Paweł Wójcik",
            "=?utf-8?b?UGF3ZcWCIFfDs2pjaWs?=|Paweł Wójcik",
            "=?iso-8859-2?Q?Zaba=BF?=|Zabaż",
            "=?utf-8*pl?q?wrzesie=C5=84?=|wrzesień",
            "Harmonogram dostaw na =?utf-8?q?wrzesie=C5=84?=|Harmonogram dostaw na wrzesień",
            "=?utf-8?q?Pawe=C5=82?= =?utf-8?q?_W=C3=B3jcik?=|Paweł Wójcik",
            "=?utf-8?q?Pawe=C5=82?= and =?utf-8?q?W=C3=B3jcik?=|Paweł and Wójcik",
            "=?no-such-set?q?Pawe=C5=82?= =?utf-8?q?W=C3=B3jcik?=|=?no-such-set?q?Pawe=C5=82?= Wójcik",
            "=?x!!?q?Pawe=C5=82?=|=?x!!?q?Pawe=C5=82?=",
            "=?utf-8?q?Pawe=C5=8?=|=?utf-8?q?Pawe=C5=8?=",
            "=?utf-8?b?UGF3Z@@@?=|=?utf-8?b?UGF3Z@@@?=",
            "Plain words only|Plain words only"
        }
    )
    void showsEncodedWordsDecodedAndBrokenOnesAsWritten(String written, String shown) {
        assertEquals(shown, new EncodedWords(written).decoded());
    }

    @Test
    void dropsTheFoldBetweenTwoEncodedWords() {
        assertEquals("Paweł Wójcik", new EncodedWords("=?utf-8?q?Pawe=C5=82?=\r\n =?utf-8?q?_W=C3=B3jcik?=").decoded());
    }

    /*
     * A client may split one character across two words, which the standard forbids and readers
     * tolerate: words of one character set and encoding are decoded as one sequence of bytes, while
     * words of another encoding are not joined.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "=?utf-8?B?xQ==?= =?utf-8?B?gg==?=|ł", "=?utf-8?q?Pawe=C5?= =?UTF-8?q?=82_W=C3=B3jcik?=|Paweł Wójcik",
            "=?utf-8?q?Pawe=C5?==?utf-8?q?=82?=|Paweł", "=?utf-8?b?UGF3ZcWCIFfDs2pjaWs=?= wrote|Paweł Wójcik wrote"
        }
    )
    void decodesAdjacentWordsOfOneKindAsOneSequenceOfBytes(String written, String shown) {
        assertEquals(shown, new EncodedWords(written).decoded());
    }

    @Test
    void joinsNoWordsOfAnotherEncodingOrCharacterSet() {
        String replaced = Character.toString(REPLACEMENT);
        assertEquals(replaced + replaced, new EncodedWords("=?utf-8?B?xQ==?= =?utf-8?q?=82?=").decoded());
        assertEquals(replaced + "ł", new EncodedWords("=?utf-8?q?=C5?= =?iso-8859-2?q?=B3?=").decoded());
    }

    @Test
    void readsARawEightBitHeaderAsUtf8() {
        String raw = new String("Paweł Wójcik".getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1);
        assertEquals("Paweł Wójcik", new EncodedWords(raw).decoded());
    }
}
