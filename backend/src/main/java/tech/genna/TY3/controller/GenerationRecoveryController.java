package tech.genna.TY3.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tech.genna.TY3.security.CurrentUser;
import tech.genna.TY3.service.generation.GenerationStore;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class GenerationRecoveryController {
    private final GenerationStore store;
    private final CurrentUser currentUser;
    public record RecoveryList(List<GenerationStore.RecoveryItem> items) {}
    @GetMapping("/api/generation-jobs")
    public ResponseEntity<RecoveryList> recent() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new RecoveryList(store.recent(currentUser.get())));
    }
}
