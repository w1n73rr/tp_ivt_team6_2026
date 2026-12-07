package tech.genna.TY3.controller;

import org.junit.jupiter.api.Test;
import tech.genna.TY3.security.CurrentUser;
import tech.genna.TY3.entity.User;
import tech.genna.TY3.service.generation.GenerationStore;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.List;

class GenerationRecoveryControllerTest {
    @Test void ownerIsTakenFromSessionAndResponseIsNotCached() {
        var store = mock(GenerationStore.class);
        var current = mock(CurrentUser.class);
        var owner = new User();
        when(current.get()).thenReturn(owner);
        when(store.recent(owner)).thenReturn(List.of());
        var result = new GenerationRecoveryController(store, current).recent();
        assertEquals(200, result.getStatusCode().value());
        assertEquals("no-store", result.getHeaders().getCacheControl());
        assertTrue(result.getBody().items().isEmpty());
        verify(store).recent(owner);
    }
}
