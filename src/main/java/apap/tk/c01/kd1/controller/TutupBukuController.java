package apap.tk.c01.kd1.controller;

import apap.tk.c01.kd1.dto.request.CreatePeriodeTutupBukuRequest;
import apap.tk.c01.kd1.dto.response.BaseResponse;
import apap.tk.c01.kd1.dto.response.DetailPeriodeResponse;
import apap.tk.c01.kd1.dto.response.PeriodeTutupBukuResponse;
import apap.tk.c01.kd1.dto.response.RiwayatSHUAnggotaResponse;
import apap.tk.c01.kd1.service.TutupBukuService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/tutup-buku", "/tutup-buku"})
public class TutupBukuController {

    private final TutupBukuService tutupBukuService;

    public TutupBukuController(TutupBukuService tutupBukuService) {
        this.tutupBukuService = tutupBukuService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS')")
    public ResponseEntity<BaseResponse<List<PeriodeTutupBukuResponse>>> getAllPeriode() {
        List<PeriodeTutupBukuResponse> list = tutupBukuService.getAllPeriode();
        return ResponseEntity.ok(BaseResponse.success(list, "Berhasil mengambil daftar periode tutup buku"));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS')")
    public ResponseEntity<BaseResponse<PeriodeTutupBukuResponse>> createPeriode(
            @Valid @RequestBody CreatePeriodeTutupBukuRequest request
    ) {
        PeriodeTutupBukuResponse response = tutupBukuService.createPeriode(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(response, "Periode tutup buku berhasil dibuka"));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS')")
    public ResponseEntity<BaseResponse<Void>> deletePeriode(@PathVariable("id") String id) {
        tutupBukuService.deletePeriode(id);
        return ResponseEntity.ok(BaseResponse.success(null, "Periode tutup buku berhasil dihapus"));
    }

    @PostMapping("/{id}/hitung")
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS')")
    public ResponseEntity<BaseResponse<DetailPeriodeResponse>> hitungSHU(@PathVariable("id") String id) {
        DetailPeriodeResponse response = tutupBukuService.hitungSHU(id);
        return ResponseEntity.ok(BaseResponse.success(response, "SHU anggota berhasil dihitung"));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS')")
    public ResponseEntity<BaseResponse<DetailPeriodeResponse>> getDetailPeriode(
            @PathVariable("id") String id,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "sortBy", required = false, defaultValue = "totalSHU") String sortBy,
            @RequestParam(value = "sortDir", required = false, defaultValue = "desc") String sortDir
    ) {
        DetailPeriodeResponse response = tutupBukuService.getDetailPeriode(id, search, sortBy, sortDir);
        return ResponseEntity.ok(BaseResponse.success(response, "Berhasil mengambil detail periode tutup buku"));
    }

    @PutMapping("/{id}/tetapkan")
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS')")
    public ResponseEntity<BaseResponse<PeriodeTutupBukuResponse>> tetapkanSHU(@PathVariable("id") String id) {
        PeriodeTutupBukuResponse response = tutupBukuService.tetapkanSHU(id);
        return ResponseEntity.ok(BaseResponse.success(response, "Hasil perhitungan SHU berhasil ditetapkan"));
    }

    @PostMapping("/{id}/bagikan")
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS')")
    public ResponseEntity<BaseResponse<PeriodeTutupBukuResponse>> bagikanSHU(@PathVariable("id") String id) {
        PeriodeTutupBukuResponse response = tutupBukuService.bagikanSHU(id);
        return ResponseEntity.ok(BaseResponse.success(response, "SHU berhasil dibagikan ke simpanan sukarela"));
    }

    @GetMapping("/anggota/{anggotaId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS') or (hasRole('ANGGOTA') and #jwt.claims['anggotaId'] == #anggotaId)")
    public ResponseEntity<BaseResponse<List<RiwayatSHUAnggotaResponse>>> getRiwayatSHUAnggota(
            @PathVariable("anggotaId") String anggotaId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        List<RiwayatSHUAnggotaResponse> response = tutupBukuService.getRiwayatSHUAnggota(anggotaId);
        return ResponseEntity.ok(BaseResponse.success(response, "Berhasil mengambil riwayat SHU anggota"));
    }
}
