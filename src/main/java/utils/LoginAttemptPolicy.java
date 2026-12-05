package utils;

import java.time.LocalDateTime;

public final class LoginAttemptPolicy {
    public static final int MAX_FAILED_ATTEMPTS = 5;
    public static final int LOCK_MINUTES = 15;

    public record State(int failedAttempts, LocalDateTime lockedUntil) {}

    private LoginAttemptPolicy() {}

    public static boolean isLocked(State state, LocalDateTime now) {
        return state.lockedUntil() != null && now.isBefore(state.lockedUntil());
    }

    public static State recordFailure(State state, LocalDateTime now) {
        int attempts = state.failedAttempts();
        if (state.lockedUntil() != null && !now.isBefore(state.lockedUntil())) {
            attempts = 0;
        }
        attempts++;
        if (attempts >= MAX_FAILED_ATTEMPTS) {
            return new State(MAX_FAILED_ATTEMPTS, now.plusMinutes(LOCK_MINUTES));
        }
        return new State(attempts, null);
    }
}
