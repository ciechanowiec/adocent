package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class GitReplyTest {

    private static final int FATAL = 128;

    @Test
    void namesARefusalByTheLastLineGitWrote() {
        assertEquals(
            "fatal: no email was given and auto-detection is disabled",
            new GitReply(
                FATAL, "",
                "Author identity unknown\n\n  hint\nfatal: no email was given and auto-detection is disabled\n\n"
            )
                .reason()
        );
    }

    @Test
    void namesARefusalByItsExitCodeWhenGitWroteNothing() {
        assertEquals("Git returned 1", new GitReply(1, "", "").reason());
    }
}
