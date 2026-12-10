package tech.genna.TY3.security;

import java.util.Map;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;

/** Versioned new hashes; existing unprefixed BCrypt hashes remain readable. */
public final class PasswordHashing {
    private PasswordHashing() { }

    public static PasswordEncoder create() {
        var pbkdf2 = new Pbkdf2PasswordEncoder("", 16, 600_000,
                Pbkdf2PasswordEncoder.SecretKeyFactoryAlgorithm.PBKDF2WithHmacSHA256);
        var encoder = new DelegatingPasswordEncoder("pbkdf2-sha256-v1",
                Map.of("pbkdf2-sha256-v1", pbkdf2));
        // Legacy registrations used raw $2a/$2b/$2y hashes without an algorithm id.
        encoder.setDefaultPasswordEncoderForMatches(new BCryptPasswordEncoder());
        return encoder;
    }
}
