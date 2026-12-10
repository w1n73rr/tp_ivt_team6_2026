package tech.genna.TY3.service.user;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.crypto.password.PasswordEncoder;
import tech.genna.TY3.security.PasswordHashing;
import org.springframework.web.server.ResponseStatusException;
import tech.genna.TY3.entity.User;
import tech.genna.TY3.repository.UserRepository;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PasswordServiceTest {
    final UserRepository users = mock(UserRepository.class);
    final PasswordEncoder encoder = PasswordHashing.create();
    final PasswordService service = new PasswordService(users, encoder);
    User user;
    String hash;

    @BeforeEach void setup() {
        hash = encoder.encode(" old password ");
        user = User.builder().id(UUID.randomUUID()).password(hash).sessionVersion(7).build();
        when(users.findForPasswordChange(user.getId())).thenReturn(Optional.of(user));
    }

    void rejected(String current, String next, String code) {
        var error = assertThrows(ResponseStatusException.class, () -> service.change(user, current, next));
        assertEquals(400, error.getStatusCode().value());
        assertEquals(code, error.getReason());
        assertEquals(hash, user.getPassword());
        assertEquals(7, user.getSessionVersion());
        verify(users, never()).save(any());
    }

    @Test void incorrectCurrentPasswordDoesNotMutateAnything() {
        rejected("old password", "new password", "CURRENT_PASSWORD_INVALID");
    }
    @ParameterizedTest @NullAndEmptySource @ValueSource(strings = {"short", "      "})
    void policyRefusalDoesNotMutateAnything(String next) {
        rejected(" old password ", next, "PASSWORD_POLICY_VIOLATION");
    }
    @Test void tooLongPasswordIsRejected() {
        rejected(" old password ", "x".repeat(101), "PASSWORD_POLICY_VIOLATION");
    }
    @Test void unchangedPasswordDoesNotMutateAnything() {
        rejected(" old password ", " old password ", "PASSWORD_UNCHANGED");
    }
    @Test void successPreservesSpacesAndIncrementsVersion() {
        service.change(user, " old password ", " new password ");
        assertTrue(encoder.matches(" new password ", user.getPassword()));
        assertFalse(encoder.matches("new password", user.getPassword()));
        assertEquals(8, user.getSessionVersion());
        verify(users).save(user);
    }
    @Test void maximumLengthPasswordIsAcceptedWithoutTruncation() {
        String next = " " + "x".repeat(98) + " ";
        service.change(user, " old password ", next);
        assertTrue(encoder.matches(next, user.getPassword()));
        assertFalse(encoder.matches(next.substring(0, 72), user.getPassword()));
        assertEquals(8, user.getSessionVersion());
    }
    @Test void minimumLengthPasswordIsAccepted() {
        service.change(user, " old password ", "new123");
        assertTrue(encoder.matches("new123", user.getPassword()));
        assertEquals(8, user.getSessionVersion());
    }
    @Test void unicodeMaximumLengthIsNotLimitedByUtf8Bytes() {
        String next = " " + "я".repeat(98) + " ";
        service.change(user, " old password ", next);
        assertTrue(encoder.matches(next, user.getPassword()));
        assertFalse(encoder.matches(next.trim(), user.getPassword()));
    }
    @Test void stalePrincipalCannotChangePasswordAgain() {
        var principal = User.builder().id(user.getId()).sessionVersion(6).build();
        var error = assertThrows(ResponseStatusException.class,
                () -> service.change(principal, " old password ", "new password"));
        assertEquals(401, error.getStatusCode().value());
        assertEquals(hash, user.getPassword());
        verify(users, never()).save(any());
    }
}
