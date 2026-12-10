package tech.genna.TY3.security;

import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;
import tech.genna.TY3.repository.RevokedSessionRepository;
import tech.genna.TY3.service.jwt.JwtServiceImpl;
import tech.genna.TY3.entity.User;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LogoutTokenTest {
    @Test void revokesOnlyCurrentTokenAndStoresOnlyItsHash() {
        var repository=mock(RevokedSessionRepository.class);
        var jwt=new JwtServiceImpl(repository);
        ReflectionTestUtils.setField(jwt,"secretKey",UUID.randomUUID().toString());
        ReflectionTestUtils.setField(jwt,"jwtExpiration",3600000L);
        var revoked=new HashSet<String>();
        when(repository.contains(any())).thenAnswer(c->revoked.contains(c.getArgument(0)));
        doAnswer(c->{String hash=c.getArgument(0);assertTrue(hash.matches("[a-f0-9]{64}"));revoked.add(hash);return null;})
                .when(repository).add(any(),any());
        var owner=User.builder().id(UUID.randomUUID()).username("owner").build();
        var other=User.builder().id(UUID.randomUUID()).username("other").build();
        String first=jwt.generateToken(owner),second=jwt.generateToken(owner),unrelated=jwt.generateToken(other);
        jwt.revoke(first,owner);
        assertFalse(jwt.isTokenValid(first,owner));assertTrue(jwt.isTokenValid(second,owner));
        assertTrue(jwt.isTokenValid(unrelated,other));assertFalse(revoked.contains(first));
        assertThrows(org.springframework.security.authentication.BadCredentialsException.class,()->jwt.revoke(first,owner));
        verify(repository,times(1)).add(any(),any());
    }
}
