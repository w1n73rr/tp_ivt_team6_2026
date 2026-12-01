package tech.genna.TY3.service.user;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tech.genna.TY3.entity.User;
import tech.genna.TY3.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class PasswordService {
    private final UserRepository users;
    private final PasswordEncoder encoder;

    @Transactional
    public void change(User principal, String currentPassword, String newPassword) {
        User user = users.findForPasswordChange(principal.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "AUTHENTICATION_REQUIRED"));
        if (user.getSessionVersion() != principal.getSessionVersion()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "AUTHENTICATION_REQUIRED");
        }
        if (currentPassword == null || !encoder.matches(currentPassword, user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CURRENT_PASSWORD_INVALID");
        }
        if (newPassword == null || newPassword.length() < 6 || newPassword.length() > 100
                || !newPassword.matches("[\\s\\S]*\\S[\\s\\S]*")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "PASSWORD_POLICY_VIOLATION");
        }
        if (encoder.matches(newPassword, user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "PASSWORD_UNCHANGED");
        }
        user.setPassword(encoder.encode(newPassword));
        user.setSessionVersion(user.getSessionVersion() + 1);
        users.save(user);
    }
}
