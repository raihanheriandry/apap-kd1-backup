package apap.tk.c01.kd1.controller;

import apap.tk.c01.kd1.dto.response.BaseResponse;
import apap.tk.c01.kd1.dto.response.DashboardStatsResponse;
import apap.tk.c01.kd1.service.DashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/dashboard", "/dashboard", "/api/beranda", "/beranda"})
@PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS')")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping
    public ResponseEntity<BaseResponse<DashboardStatsResponse>> getDashboardStats() {
        DashboardStatsResponse stats = dashboardService.getDashboardStats();
        return ResponseEntity.ok(BaseResponse.success(stats, "Berhasil mengambil ringkasan dashboard"));
    }
}

