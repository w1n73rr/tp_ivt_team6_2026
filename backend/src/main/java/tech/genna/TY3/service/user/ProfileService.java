package tech.genna.TY3.service.user;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tech.genna.TY3.entity.User;
import tech.genna.TY3.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class ProfileService {
    private final UserRepository users;

    @Transactional
    public User update(User principal, String username, String displayName) {
        if (username == null && displayName == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "PROFILE_FIELDS_REQUIRED");
        }
        if (username != null && (username.length() < 3 || username.length() > 50 || username.isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "USERNAME_INVALID");
        }
        if (displayName != null && (displayName.isBlank() || displayName.length() > 100)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "DISPLAY_NAME_INVALID");
        }
        User user = users.findForPasswordChange(principal.getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "AUTHENTICATION_REQUIRED"));
        if (user.getSessionVersion() != principal.getSessionVersion()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "AUTHENTICATION_REQUIRED");
        }
        if (username != null && !username.equals(user.getUsername())) {
            if (users.existsByUsername(username)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "USERNAME_TAKEN");
            }
            user.setUsername(username);
            user.setSessionVersion(user.getSessionVersion() + 1);
        }
        if (displayName != null) user.setDisplayName(displayName);
        return users.saveAndFlush(user);
    }
}
