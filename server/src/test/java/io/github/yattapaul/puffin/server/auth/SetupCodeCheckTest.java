package io.github.yattapaul.puffin.server.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Leaves out the case of a missing code on purpose, see SetupCodeCheck. */
class SetupCodeCheckTest {

    private final SetupCodeCheck check = new SetupCodeCheck();

    @Test
    void acceptsTheRightCode() {
        assertThat(check.accepts("123456", "123456", 0)).isTrue();
    }

    @Test
    void rejectsAnyCodeAfterTooManyFailedAttempts() {
        assertThat(check.accepts("123456", "123456", SetupCodeCheck.MAX_FAILED_ATTEMPTS)).isFalse();
    }
}
