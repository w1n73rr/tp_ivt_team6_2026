package tech.genna.TY3.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tech.genna.TY3.entity.User;
import tech.genna.TY3.security.CurrentUser;
import tech.genna.TY3.service.user.PasswordService;
import java.util.UUID;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class UserControllerTest {
    final CurrentUser current = mock(CurrentUser.class);
    final PasswordService passwords = mock(PasswordService.class);
    final User owner = User.builder().id(UUID.randomUUID()).username("synthetic-student")
            .email("student@example.invalid").password("never-return-this").build();
    MockMvc mvc;
    @BeforeEach void setup() {
        when(current.get()).thenReturn(owner);
        mvc = MockMvcBuilders.standaloneSetup(new UserController(current, passwords, mock(tech.genna.TY3.service.user.ProfileService.class)))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }
    @Test void ownProfileReturnsUsernameAndDoesNotExposeCredentials() throws Exception {
        mvc.perform(get("/api/users/me")).andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(owner.getUsername()))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.sessionVersion").doesNotExist());
    }
    @Test void successHasNoBodyAndPreservesSpaces() throws Exception {
        mvc.perform(put("/api/users/me/password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\" old password \",\"newPassword\":\" new password \"}"))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        verify(passwords).change(owner, " old password ", " new password ");
    }
    @Test void invalidNewPasswordHasPolicyCodeAndNeverCallsService() throws Exception {
        mvc.perform(put("/api/users/me/password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"old password\",\"newPassword\":\"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PASSWORD_POLICY_VIOLATION"));
        verifyNoInteractions(passwords);
    }
}
