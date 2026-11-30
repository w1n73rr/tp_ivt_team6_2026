package tech.genna.TY3.security;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tech.genna.TY3.entity.User;
import tech.genna.TY3.service.jwt.JwtServiceImpl;
import static org.junit.jupiter.api.Assertions.*;

class JwtSessionVersionTest {
    @Test void twoDifferentTokensAreRevokedAndNewTokenWorks() {
        var jwt = new JwtServiceImpl();
        ReflectionTestUtils.setField(jwt, "secretKey", "synthetic-test-signing-key-with-32-characters");
        ReflectionTestUtils.setField(jwt, "jwtExpiration", 3600000L);
        var user = User.builder().username("synthetic-student").build();
        String first = jwt.generateToken(user), second = jwt.generateToken(user);
        assertFalse(first.equals(second), "Separate logins must issue distinct tokens");
        assertTrue(jwt.isTokenValid(first, user));
        assertTrue(jwt.isTokenValid(second, user));
        user.setSessionVersion(1);
        assertFalse(jwt.isTokenValid(first, user));
        assertFalse(jwt.isTokenValid(second, user));
        assertTrue(jwt.isTokenValid(jwt.generateToken(user), user));
    }
}
