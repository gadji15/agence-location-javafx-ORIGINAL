package utils;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class LoginAttemptPolicyTest {
    @Test
    void locksOnFifthFailureAndUnlocksAtFifteenMinutes() {
        LocalDateTime start = LocalDateTime.of(2026, 12, 4, 10, 0);
        LoginAttemptPolicy.State state = new LoginAttemptPolicy.State(0, null);
        for (int attempt = 0; attempt < 4; attempt++) {
            state = LoginAttemptPolicy.recordFailure(state, start);
            assertFalse(LoginAttemptPolicy.isLocked(state, start));
        }

        state = LoginAttemptPolicy.recordFailure(state, start);
        assertEquals(5, state.failedAttempts());
        assertTrue(LoginAttemptPolicy.isLocked(state, start.plusMinutes(14)));
        assertFalse(LoginAttemptPolicy.isLocked(state, start.plusMinutes(15)));
    }

    @Test
    void startsANewFailureSequenceAfterTheLockExpires() {
        LocalDateTime start = LocalDateTime.of(2026, 12, 4, 10, 0);
        LoginAttemptPolicy.State locked = new LoginAttemptPolicy.State(5, start.plusMinutes(15));

        LoginAttemptPolicy.State next = LoginAttemptPolicy.recordFailure(locked, start.plusMinutes(15));

        assertEquals(1, next.failedAttempts());
        assertNull(next.lockedUntil());
    }
}
