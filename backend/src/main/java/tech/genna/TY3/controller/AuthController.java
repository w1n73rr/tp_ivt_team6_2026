package tech.genna.TY3.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import tech.genna.TY3.api.AuthApi;
import tech.genna.TY3.api.model.AuthResponse;
import tech.genna.TY3.api.model.LoginRequest;
import tech.genna.TY3.api.model.RegisterRequest;
import tech.genna.TY3.service.auth.AuthService;

@RestController
@RequiredArgsConstructor
public class AuthController implements AuthApi {

    private final AuthService authService;
    private final tech.genna.TY3.service.jwt.JwtService jwt;
    private final tech.genna.TY3.security.CurrentUser currentUser;
    private final jakarta.servlet.http.HttpServletRequest request;

    @Override
    public ResponseEntity<AuthResponse> register(RegisterRequest request) {
        return ResponseEntity.ok(authService.register(request));
    }

    @Override
    public ResponseEntity<AuthResponse> login(LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }
    @Override public ResponseEntity<Void> logout() {
        var user=currentUser.get();
        String header=request.getHeader("Authorization");
        if(header==null || !header.startsWith("Bearer ") || header.length()==7)
            throw new org.springframework.security.authentication.AuthenticationCredentialsNotFoundException("Authentication required");
        jwt.revoke(header.substring(7),user);
        return ResponseEntity.noContent().build();
    }
}
