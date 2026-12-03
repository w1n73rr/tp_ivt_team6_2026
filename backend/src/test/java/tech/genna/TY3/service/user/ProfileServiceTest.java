package tech.genna.TY3.service.user;

import org.junit.jupiter.api.Test;
import tech.genna.TY3.entity.User;
import tech.genna.TY3.repository.UserRepository;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProfileServiceTest {
    @Test void renamePreservesIdentityAndRevokesSessions() {
        var users = mock(UserRepository.class);
        var user = User.builder().id(UUID.randomUUID()).username("before").sessionVersion(3).build();
        var id = user.getId();
        when(users.findForPasswordChange(id)).thenReturn(Optional.of(user));
        when(users.saveAndFlush(user)).thenReturn(user);
        var result = new ProfileService(users).update(user, "after", "Student");
        assertEquals(id, result.getId());
        assertEquals("after", result.getUsername());
        assertEquals("Student", result.getDisplayName());
        assertEquals(4, result.getSessionVersion());
    }
    @Test void occupiedUsernameLeavesProfileUnchanged() {
        var users = mock(UserRepository.class);
        var user = User.builder().id(UUID.randomUUID()).username("before").sessionVersion(3).build();
        when(users.findForPasswordChange(user.getId())).thenReturn(Optional.of(user));
        when(users.existsByUsername("occupied")).thenReturn(true);
        assertThrows(org.springframework.web.server.ResponseStatusException.class,
            () -> new ProfileService(users).update(user, "occupied", "New name"));
        assertEquals("before", user.getUsername());
        assertNull(user.getDisplayName());
        verify(users, never()).saveAndFlush(any());
    }
}
