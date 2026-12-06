package tech.genna.TY3.security;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tech.genna.TY3.entity.User;
import tech.genna.TY3.service.jwt.JwtServiceImpl;
import static org.junit.jupiter.api.Assertions.*;

class JwtSessionVersionTest {
    @Test void ownerVersionChangeDoesNotInvalidateOtherAccountsToken() {
        var jwt=new JwtServiceImpl(org.mockito.Mockito.mock(tech.genna.TY3.repository.RevokedSessionRepository.class));
        ReflectionTestUtils.setField(jwt,"secretKey",java.util.UUID.randomUUID().toString());
        ReflectionTestUtils.setField(jwt,"jwtExpiration",3600000L);
        var owner=User.builder().id(java.util.UUID.randomUUID()).username("owner").build();
        var other=User.builder().id(java.util.UUID.randomUUID()).username("other").build();
        String old=jwt.generateToken(owner),unrelated=jwt.generateToken(other);
        owner.setSessionVersion(owner.getSessionVersion()+1);
        assertFalse(jwt.isTokenValid(old,owner));assertTrue(jwt.isTokenValid(unrelated,other));
        assertTrue(jwt.isTokenValid(jwt.generateToken(owner),owner));
    }
    @Test void twoDifferentTokensAreRevokedAndNewTokenWorks() {
        var jwt = new JwtServiceImpl(org.mockito.Mockito.mock(tech.genna.TY3.repository.RevokedSessionRepository.class));
        ReflectionTestUtils.setField(jwt, "secretKey", java.util.UUID.randomUUID().toString());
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
    @Test void reusedUsernameDoesNotAcceptPreviousOwnersToken() {
        var jwt = new JwtServiceImpl(org.mockito.Mockito.mock(tech.genna.TY3.repository.RevokedSessionRepository.class));
        ReflectionTestUtils.setField(jwt, "secretKey", java.util.UUID.randomUUID().toString());
        ReflectionTestUtils.setField(jwt, "jwtExpiration", 3600000L);
        var original = User.builder().id(java.util.UUID.randomUUID()).username("reusable").build();
        var replacement = User.builder().id(java.util.UUID.randomUUID()).username("reusable").build();
        String token = jwt.generateToken(original);
        assertTrue(jwt.isTokenValid(token, original));
        assertFalse(jwt.isTokenValid(token, replacement));
    }}
