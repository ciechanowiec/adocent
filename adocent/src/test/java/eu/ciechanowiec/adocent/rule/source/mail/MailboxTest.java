package eu.ciechanowiec.adocent.rule.source.mail;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A {@code From} header names one sender with an optional display name, a locator writes one the same
 * two ways, and two addresses are the same when their domains agree in any case and the parts before
 * the at sign agree exactly.
 */
class MailboxTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Anna Nowak <anna.nowak@example.com>|Anna Nowak|anna.nowak@example.com",
            "anna.nowak@example.com|''|anna.nowak@example.com",
            "<anna.nowak@example.com>|''|anna.nowak@example.com",
            "\"Nowak, Anna\" <anna.nowak@example.com>|Nowak, Anna|anna.nowak@example.com",
            "\"Anna \\\"Ann\\\" Nowak\" <anna.nowak@example.com>|Anna \"Ann\" Nowak|anna.nowak@example.com",
            "Anna (the planner) Nowak <anna.nowak@example.com> (office)|Anna Nowak|anna.nowak@example.com",
            "=?utf-8?q?Pawe=C5=82_W=C3=B3jcik?= <pawel.wojcik@example.pl>|Paweł Wójcik|pawel.wojcik@example.pl",
            "  Anna   Nowak\t<anna.nowak@example.com>  |Anna Nowak|anna.nowak@example.com"
        }
    )
    void readsTheOneSenderAHeaderNames(String header, String name, String address) {
        assertEquals(Optional.of(new Mailbox(name, address)), Mailbox.header(header));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "anna.nowak@example.com, piotr@example.com", "Team: anna.nowak@example.com;", "Anna Nowak",
            "Anna (nested (comment)) <anna.nowak@example.com>", "\"Unclosed <anna.nowak@example.com>",
            "Anna <anna.nowak@example.com", "", "Anna ( <anna.nowak@example.com>", "a@b@c.example"
        }
    )
    void readsNoSenderFromAHeaderNamingNoOneSender(String header) {
        assertEquals(Optional.empty(), Mailbox.header(header));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "anna.nowak@example.com|''|anna.nowak@example.com",
            "Anna Nowak <anna.nowak@example.com>|Anna Nowak|anna.nowak@example.com",
            "\"Nowak, Anna\" <anna.nowak@example.com>|Nowak, Anna|anna.nowak@example.com",
            "Paweł  Wójcik <pawel.wojcik@example.pl>|Paweł Wójcik|pawel.wojcik@example.pl"
        }
    )
    void readsTheSenderALocatorWrites(String written, String name, String address) {
        assertEquals(Optional.of(new Mailbox(name, address)), Mailbox.written(written));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Anna Nowak", "<anna.nowak@example.com>", "Anna Nowak<anna.nowak@example.com>", "anna"})
    void readsNoSenderFromALocatorWrittenOtherwise(String written) {
        assertEquals(Optional.empty(), Mailbox.written(written));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "anna.nowak@example.com|true", "anna.nowak@EXAMPLE.COM|true", "Anna Nowak <anna.nowak@example.com>|true",
            "Anna.Nowak@example.com|false", "Anne Novak <anna.nowak@example.com>|false",
            "anna.nowak@example.org|false", "\"Anna Nowak\" <anna.nowak@Example.com>|true"
        }
    )
    void coversTheSenderOfAMessageOnlyByTheSameAddressAndDisplayName(String written, boolean covered) {
        assertEquals(
            covered, Mailbox.written(written).orElseThrow().covers(new Mailbox("Anna Nowak", "anna.nowak@example.com"))
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Anna wrote from anna.nowak@EXAMPLE.com today.|''|true", "Anna.Nowak@Example.COM|''|true",
            "anna.nowak@|''|false", "xanna.nowak@example.community|''|true", "''|''|false",
            "From: Anna Nowak Sent: Tuesday|Anna Nowak|true", "From: Anna Novak Sent: Tuesday|Anna Nowak|false",
            "From: anna nowak Sent: Tuesday|Anna Nowak|false", "Anna Nowak|''|false"
        }
    )
    void findsTheSenderAnywhereInATextByAddressInAnyCaseOrByDisplayName(String text, String name, boolean mentioned) {
        assertEquals(
            mentioned, new Mailbox(name, "anna.nowak@example.com").mentioned(text)
        );
    }
}
