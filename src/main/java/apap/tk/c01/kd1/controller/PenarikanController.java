package apap.tk.c01.kd1.controller;

import apap.tk.c01.kd1.dto.request.CreatePenarikanRequest;
import apap.tk.c01.kd1.dto.response.BaseResponse;
import apap.tk.c01.kd1.dto.response.PenarikanResponse;
import apap.tk.c01.kd1.service.PenarikanService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping({"/api/penarikan", "/penarikan"})
public class PenarikanController {

    private final PenarikanService penarikanService;

    public PenarikanController(PenarikanService penarikanService) {
        this.penarikanService = penarikanService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS', 'ANGGOTA')")
    public ResponseEntity<BaseResponse<List<PenarikanResponse>>> getAllPenarikan(
            @RequestParam(value = "sumber", required = false) String sumber,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "tanggalMulai", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggalMulai,
            @RequestParam(value = "tanggalSelesai", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tanggalSelesai,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "anggotaId", required = false) String anggotaId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        String anggotaIdFilter = anggotaId;
        if (jwt != null && "ANGGOTA".equalsIgnoreCase(jwt.getClaimAsString("role"))) {
            String tokenAnggotaId = jwt.getClaimAsString("anggotaId");
            if (anggotaId != null && !anggotaId.isBlank() && !anggotaId.equals(tokenAnggotaId)) {
                throw new AccessDeniedException("Anda tidak berhak mengakses data penarikan anggota lain");
            }
            anggotaIdFilter = tokenAnggotaId;
        }

        List<PenarikanResponse> list = penarikanService.getAllPenarikan(
                sumber, status, tanggalMulai, tanggalSelesai, search, anggotaIdFilter
        );
        return ResponseEntity.ok(BaseResponse.success(list, "Berhasil mengambil riwayat penarikan simpanan"));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS')")
    public ResponseEntity<BaseResponse<PenarikanResponse>> createPenarikan(
            @Valid @RequestBody CreatePenarikanRequest request
    ) {
        PenarikanResponse response = penarikanService.createPenarikanManual(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(response, "Penarikan simpanan berhasil dicatat"));
    }
}
