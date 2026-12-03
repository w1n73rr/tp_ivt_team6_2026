package tech.genna.TY3.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import tech.genna.TY3.api.UsersApi;
import tech.genna.TY3.api.model.ChangePasswordRequest;
import tech.genna.TY3.api.model.UserProfile;
import tech.genna.TY3.api.model.UpdateProfileRequest;
import tech.genna.TY3.service.user.ProfileService;
import tech.genna.TY3.security.CurrentUser;
import tech.genna.TY3.service.user.PasswordService;

@RestController
@RequiredArgsConstructor
public class UserController implements UsersApi {
    private final CurrentUser currentUser;
    private final PasswordService passwords;
    private final ProfileService profiles;

    @Override
    public ResponseEntity<UserProfile> getProfile() {
        var user = currentUser.get();
        return ResponseEntity.ok(new UserProfile().id(user.getId()).username(user.getUsername()).email(user.getEmail()).displayName(user.getDisplayName()));
    }

    @Override
    public ResponseEntity<UserProfile> updateProfile(UpdateProfileRequest request) {
        if (request.getEmail() != null || request.getTrainingLevel() != null ||
            request.getSubjectIds() != null && !request.getSubjectIds().isEmpty()) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST, "UNSUPPORTED_PROFILE_FIELDS");
        }
        var user = profiles.update(currentUser.get(), request.getUsername(), request.getDisplayName());
        return ResponseEntity.ok(new UserProfile().id(user.getId()).username(user.getUsername())
            .email(user.getEmail()).displayName(user.getDisplayName()));
    }

    @Override
    public ResponseEntity<Void> changePassword(ChangePasswordRequest request) {
        passwords.change(currentUser.get(), request.getCurrentPassword(), request.getNewPassword());
        return ResponseEntity.noContent().build();
    }
}
