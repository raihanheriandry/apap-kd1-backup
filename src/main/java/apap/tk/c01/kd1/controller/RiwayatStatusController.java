package apap.tk.c01.kd1.controller;

import apap.tk.c01.kd1.dto.response.BaseResponse;
import apap.tk.c01.kd1.model.RiwayatStatusAnggota;
import apap.tk.c01.kd1.service.RiwayatStatusService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping({"/api/riwayat-status", "/riwayat-status"})
@PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS', 'ANGGOTA')")
public class RiwayatStatusController {

    private final RiwayatStatusService riwayatStatusService;

    public RiwayatStatusController(RiwayatStatusService riwayatStatusService) {
        this.riwayatStatusService = riwayatStatusService;
    }

    @GetMapping
    public ResponseEntity<BaseResponse<List<RiwayatStatusAnggota>>> getAllRiwayat(
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "statusBaru", required = false) String statusBaru,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @AuthenticationPrincipal Jwt jwt
    ) {
        String anggotaIdFilter = null;
        if (jwt != null && "ANGGOTA".equalsIgnoreCase(jwt.getClaimAsString("role"))) {
            anggotaIdFilter = jwt.getClaimAsString("anggotaId");
        }

        List<RiwayatStatusAnggota> list = riwayatStatusService.getAllRiwayat(search, statusBaru, startDate, endDate, anggotaIdFilter);
        return ResponseEntity.ok(BaseResponse.success(list, "Berhasil mengambil riwayat perubahan status"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<BaseResponse<RiwayatStatusAnggota>> getRiwayatById(
            @PathVariable("id") String id,
            @AuthenticationPrincipal Jwt jwt
    ) {
        RiwayatStatusAnggota riwayat = riwayatStatusService.getRiwayatById(id);

        if (jwt != null && "ANGGOTA".equalsIgnoreCase(jwt.getClaimAsString("role"))) {
            String tokenAnggotaId = jwt.getClaimAsString("anggotaId");
            if (riwayat.getAnggota() == null || !riwayat.getAnggota().getId().equals(tokenAnggotaId)) {
                throw new AccessDeniedException("Anda tidak berhak mengakses riwayat status anggota lain");
            }
        }

        return ResponseEntity.ok(BaseResponse.success(riwayat, "Berhasil mengambil detail riwayat status"));
    }
}

