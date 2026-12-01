package tech.genna.TY3.service.attempt;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.server.ResponseStatusException;
import tech.genna.TY3.api.model.AttemptPage;
import tech.genna.TY3.repository.*;
import tools.jackson.databind.json.JsonMapper;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AttemptHistoryServiceTest {
    final AttemptRepository repo=mock(AttemptRepository.class);
    final AttemptService service=new AttemptService(repo,mock(QuizRepository.class),
            JsonMapper.builder().findAndAddModules().build(),mock(PlatformTransactionManager.class));
    final UUID owner=UUID.randomUUID();

    @Test void emptyHistoryUsesAuthenticatedOwnerAndDefaultPage() {
        var empty=new AttemptPage().items(List.of()).page(0).size(20).totalElements(0L);
        when(repo.history(owner,0,20)).thenReturn(empty);
        assertSame(empty,service.history(owner,null,null));
        verify(repo).history(owner,0,20);
    }
    @Test void invalidPaginationNeverQueriesStorage() {
        for(var pair:List.of(new int[]{-1,20},new int[]{0,0},new int[]{0,101}))
            assertEquals(400,assertThrows(ResponseStatusException.class,
                    () -> service.history(owner,pair[0],pair[1])).getStatusCode().value());
        verifyNoInteractions(repo);
    }
    @Test void storageFailureHasSafeContractError() {
        when(repo.history(owner,0,20)).thenThrow(new DataAccessResourceFailureException("private storage detail"));
        var error=assertThrows(ResponseStatusException.class,() -> service.history(owner,0,20));
        assertEquals(503,error.getStatusCode().value());
        assertEquals("ATTEMPT_STORAGE_UNAVAILABLE",error.getReason());
        assertNull(error.getCause());
    }
}
