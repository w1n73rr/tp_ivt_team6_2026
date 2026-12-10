package tech.genna.TY3.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;

class PasswordHashingTest {
    final PasswordEncoder encoder = PasswordHashing.create();

    @Test void newHashesAreSaltedVersionedAndUseTheEntirePassword() {
        String password = " " + "x".repeat(98) + " ";
        String hash = encoder.encode(password);
        assertTrue(hash.startsWith("{pbkdf2-sha256-v1}"));
        assertTrue(hash.length() < 255, "Hash fits the existing users.password column");
        assertNotEquals(hash, encoder.encode(password));
        assertTrue(encoder.matches(password, hash));
        assertFalse(encoder.matches(password.substring(0, 72), hash));
        assertFalse(encoder.matches(password.substring(0, 99) + "y", hash));
        assertFalse(encoder.matches(password.trim(), hash));
    }

    @Test void existingBcryptPasswordsKeepWorkingUntilPasswordChange() {
        var legacy = new BCryptPasswordEncoder(4);
        String hash = legacy.encode(" old password ");
        assertTrue(encoder.matches(" old password ", hash));
        assertFalse(encoder.matches("old password", hash));
        assertTrue(encoder.upgradeEncoding(hash));
    }

    @Test void legacyLongInputKeepsTheSameVerificationAsTheExistingEncoder() {
        var legacy = new BCryptPasswordEncoder(4);
        String prefix = "x".repeat(72);
        String hash = legacy.encode(prefix);
        String historicInput = prefix + "tail";
        assertEquals(legacy.matches(historicInput, hash), encoder.matches(historicInput, hash));
    }

    @Test void oldEncoderReproducesTheContractFailure() {
        var failure = assertThrows(IllegalArgumentException.class,
                () -> new BCryptPasswordEncoder(4).encode("x".repeat(100)));
        assertEquals("password cannot be more than 72 bytes", failure.getMessage());
    }
}
