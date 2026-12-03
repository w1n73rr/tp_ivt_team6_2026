package tech.genna.TY3.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import tech.genna.TY3.api.AnalyticsApi;
import tech.genna.TY3.api.TrainingApi;
import tech.genna.TY3.api.model.DashboardResponse;
import tech.genna.TY3.security.CurrentUser;
import tech.genna.TY3.service.dashboard.DashboardService;

@RestController
@RequiredArgsConstructor
public class MvpController implements TrainingApi, AnalyticsApi {
    @Override public java.util.Optional<org.springframework.web.context.request.NativeWebRequest> getRequest() {
        return java.util.Optional.empty();
    }
    private final CurrentUser user;
    private final DashboardService dashboard;
    @Override public ResponseEntity<DashboardResponse> getDashboard(String timezone) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(dashboard.summary(user.get().getId(), timezone));
    }
}
