package tech.genna.TY3.service.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import tech.genna.TY3.api.model.LoginRequest;
import tech.genna.TY3.entity.User;
import tech.genna.TY3.repository.UserRepository;
import tech.genna.TY3.service.jwt.JwtService;
import tech.genna.TY3.security.CurrentUser;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private CurrentUser currentUser;
    @Mock
    private HttpServletRequest httpRequest;
    @InjectMocks
    private AuthServiceImpl authService;

    @Test
    void logoutRevokesTokenForCurrentUser() {
        User user = User.builder().username("student").build();
        when(currentUser.get()).thenReturn(user);
        when(httpRequest.getHeader("Authorization")).thenReturn("Bearer current-jwt");

        authService.logout();

        verify(jwtService).revoke("current-jwt", user);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"Bearer ", "Basic credentials", "bearer jwt"})
    void logoutRejectsMissingOrUnsupportedCredentials(String header) {
        when(currentUser.get()).thenReturn(User.builder().username("student").build());
        when(httpRequest.getHeader("Authorization")).thenReturn(header);

        assertThrows(AuthenticationCredentialsNotFoundException.class, authService::logout);
        verifyNoInteractions(jwtService);
    }

    @Test
    void logoutRequiresAuthenticatedUser() {
        when(currentUser.get()).thenThrow(new AuthenticationCredentialsNotFoundException("Authentication required"));

        assertThrows(AuthenticationCredentialsNotFoundException.class, authService::logout);
        verifyNoInteractions(jwtService, httpRequest);
    }

    @Test
    void logoutDoesNotSuppressStorageFailure() {
        User user = User.builder().username("student").build();
        when(currentUser.get()).thenReturn(user);
        when(httpRequest.getHeader("Authorization")).thenReturn("Bearer current-jwt");
        doThrow(new DataAccessResourceFailureException("Storage unavailable"))
                .when(jwtService).revoke("current-jwt", user);

        assertThrows(DataAccessResourceFailureException.class, authService::logout);
    }

    @Test
    void emailLoginAuthenticatesCanonicalUsername() {
        User user = User.builder().username("student").email("student@example.org").build();
        when(userRepository.findByUsername("student@example.org")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("student@example.org")).thenReturn(Optional.of(user));
        when(jwtService.generateToken(user)).thenReturn("jwt");

        var response = authService.login(new LoginRequest("student@example.org", "secret123"));

        var authentication = ArgumentCaptor.forClass(Authentication.class);
        verify(authenticationManager).authenticate(authentication.capture());
        assertEquals("student", authentication.getValue().getName());
        assertEquals("secret123", authentication.getValue().getCredentials());
        assertEquals("jwt", response.getToken());
    }

    @Test
    void unknownUserProducesGenericCredentialFailure() {
        when(userRepository.findByUsername("unknown")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("unknown")).thenReturn(Optional.empty());

        assertThrows(BadCredentialsException.class,
                () -> authService.login(new LoginRequest("unknown", "secret123")));
    }
}
