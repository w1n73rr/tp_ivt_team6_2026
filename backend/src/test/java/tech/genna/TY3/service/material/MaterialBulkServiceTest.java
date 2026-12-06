package tech.genna.TY3.service.material;

import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.*;
import org.springframework.web.server.ResponseStatusException;
import tech.genna.TY3.entity.*;
import tech.genna.TY3.repository.*;
import tech.genna.TY3.service.file.FileStorageService;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class MaterialBulkServiceTest {
    final MaterialRepository materials=mock(MaterialRepository.class);
    final MaterialFileCleanup cleanup=mock(MaterialFileCleanup.class);
    final JdbcTemplate jdbc=mock(JdbcTemplate.class);
    final User owner=User.builder().id(UUID.randomUUID()).build();
    MaterialService service;
    @BeforeEach void setup() {
        var manager=mock(PlatformTransactionManager.class);
        when(manager.getTransaction(any())).thenAnswer(c->new SimpleTransactionStatus());
        service=new MaterialService(materials,mock(SubjectRepository.class),mock(TagRepository.class),jdbc,
                new TransactionTemplate(manager),mock(MaterialFileValidator.class),mock(FileStorageService.class),cleanup);
    }
    @Test void invalidSetDoesNotReachStorage() {
        for(Set<UUID> ids:Arrays.asList(null,Set.<UUID>of()))
            assertEquals(400,assertThrows(ResponseStatusException.class,()->service.bulkDelete(ids,owner)).getStatusCode().value());
        verifyNoInteractions(materials,cleanup,jdbc);
    }
    @Test void invalidMemberPreventsAllWrites() {
        UUID first=new UUID(0,1),second=new UUID(0,2);var material=new Material();
        material.setId(first);material.setFileId(UUID.randomUUID());
        when(materials.findOwnedForUpdate(first,owner.getId())).thenReturn(Optional.of(material));
        when(materials.findOwnedForUpdate(second,owner.getId())).thenReturn(Optional.empty());
        assertEquals(404,assertThrows(ResponseStatusException.class,()->service.bulkDelete(Set.of(first,second),owner)).getStatusCode().value());
        verifyNoInteractions(cleanup);verify(materials,never()).deleteAll(any());
    }
    @Test void successEnqueuesWholeBatchAndDeletesItTogether() {
        var a=new Material();a.setId(UUID.randomUUID());a.setFileId(UUID.randomUUID());
        var b=new Material();b.setId(UUID.randomUUID());b.setFileId(UUID.randomUUID());
        for(var m:List.of(a,b)) when(materials.findOwnedForUpdate(m.getId(),owner.getId())).thenReturn(Optional.of(m));
        assertEquals(Set.of(a.getId(),b.getId()),service.bulkDelete(Set.of(a.getId(),b.getId()),owner));
        verify(materials).deleteAll(argThat(values->((Collection<?>)values).size()==2));
        for(var m:List.of(a,b)) {verify(cleanup).enqueue(m.getFileId(),owner.getId());verify(cleanup).cleanFile(m.getFileId());}
    }
}
