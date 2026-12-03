package tech.genna.TY3.service.generation;

import org.junit.jupiter.api.Test;
import org.springframework.web.socket.*;
import tech.genna.TY3.entity.User;
import tech.genna.TY3.service.jwt.JwtService;
import tech.genna.TY3.service.user.CustomUserDetailsService;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.util.UUID;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class GenerationWebSocketRevocationTest {
    @Test void existingSocketReloadsUserAndClosesAfterRevocation() throws Exception {
        var users = mock(CustomUserDetailsService.class);
        var jwt = mock(JwtService.class);
        var store = mock(GenerationStore.class);
        var socket = mock(WebSocketSession.class);
        var before = User.builder().username("synthetic-student").build();
        var after = User.builder().username("synthetic-student").sessionVersion(1).build();
        when(socket.getId()).thenReturn("test-socket");
        when(socket.getUri()).thenReturn(URI.create("ws://localhost/api/generation/ws"));
        when(jwt.extractUsername("synthetic-token")).thenReturn(before.getUsername());
        when(users.loadUserByUsername(before.getUsername())).thenReturn(before, after);
        when(jwt.isTokenValid("synthetic-token", before)).thenReturn(true);
        when(jwt.isTokenValid("synthetic-token", after)).thenReturn(false);
        var handler = new GenerationWebSocket(store, jwt, users, JsonMapper.builder().build());
        try {
            handler.afterConnectionEstablished(socket);
            handler.handleTextMessage(socket, new TextMessage("{\"type\":\"SUBSCRIBE\",\"token\":\"synthetic-token\",\"jobId\":\"" + UUID.randomUUID() + "\"}"));
            handler.dispatch();
            verify(socket, timeout(3000)).close(CloseStatus.POLICY_VIOLATION);
            verify(users, times(2)).loadUserByUsername(before.getUsername());
            verify(socket, never()).sendMessage(any());
        } finally { handler.stop(); }
    }
}
