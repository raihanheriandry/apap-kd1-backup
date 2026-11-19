package apap.tk.c01.kd1.controller;

import apap.tk.c01.kd1.dto.request.CreateAnggotaRequest;
import apap.tk.c01.kd1.dto.request.KeluarAnggotaRequest;
import apap.tk.c01.kd1.dto.request.TolakAnggotaRequest;
import apap.tk.c01.kd1.dto.request.UpdateAnggotaRequest;
import apap.tk.c01.kd1.dto.request.UpdateStatusAnggotaRequest;
import apap.tk.c01.kd1.dto.request.VerifikasiAnggotaRequest;
import apap.tk.c01.kd1.dto.response.BaseResponse;
import apap.tk.c01.kd1.dto.response.DetailAnggotaResponse;
import apap.tk.c01.kd1.dto.response.SaldoSukarelaResponse;
import apap.tk.c01.kd1.model.Anggota;
import apap.tk.c01.kd1.service.AnggotaService;
import apap.tk.c01.kd1.service.PenarikanService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/anggota", "/anggota"})
public class AnggotaController {

    private final AnggotaService anggotaService;
    private final PenarikanService penarikanService;

    public AnggotaController(AnggotaService anggotaService, PenarikanService penarikanService) {
        this.anggotaService = anggotaService;
        this.penarikanService = penarikanService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS')")
    public ResponseEntity<BaseResponse<List<Anggota>>> getAllAnggota(
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "status", required = false) String status
    ) {
        List<Anggota> list = anggotaService.getAllAnggota(search, status);
        return ResponseEntity.ok(BaseResponse.success(list, "Berhasil mengambil data seluruh anggota"));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS') or (hasRole('ANGGOTA') and #jwt.claims['anggotaId'] == #id)")
    public ResponseEntity<BaseResponse<DetailAnggotaResponse>> getAnggotaById(
            @PathVariable("id") String id,
            @AuthenticationPrincipal Jwt jwt
    ) {
        DetailAnggotaResponse detail = anggotaService.getAnggotaById(id);
        return ResponseEntity.ok(BaseResponse.success(detail, "Berhasil mengambil detail anggota"));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS')")
    public ResponseEntity<BaseResponse<Anggota>> createAnggota(@Valid @RequestBody CreateAnggotaRequest request) {
        Anggota created = anggotaService.createAnggota(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(created, "Calon anggota berhasil didaftarkan"));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS')")
    public ResponseEntity<BaseResponse<Anggota>> updateAnggota(
            @PathVariable("id") String id,
            @Valid @RequestBody UpdateAnggotaRequest request
    ) {
        Anggota updated = anggotaService.updateAnggota(id, request);
        return ResponseEntity.ok(BaseResponse.success(updated, "Data anggota berhasil diperbarui"));
    }

    @PostMapping("/{id}/verifikasi")
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS')")
    public ResponseEntity<BaseResponse<Anggota>> verifikasiAnggota(
            @PathVariable("id") String id,
            @RequestBody(required = false) VerifikasiAnggotaRequest request
    ) {
        Anggota updated = anggotaService.verifikasiAnggota(id, request);
        return ResponseEntity.ok(BaseResponse.success(updated, "Anggota berhasil diverifikasi"));
    }

    @PostMapping("/{id}/tolak")
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS')")
    public ResponseEntity<BaseResponse<Anggota>> tolakAnggota(
            @PathVariable("id") String id,
            @Valid @RequestBody TolakAnggotaRequest request
    ) {
        Anggota updated = anggotaService.tolakAnggota(id, request);
        return ResponseEntity.ok(BaseResponse.success(updated, "Pendaftaran anggota berhasil ditolak"));
    }

    @DeleteMapping("/{id}/keluar")
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS')")
    public ResponseEntity<BaseResponse<Anggota>> keluarAnggota(
            @PathVariable("id") String id,
            @Valid @RequestBody KeluarAnggotaRequest request
    ) {
        Anggota updated = anggotaService.keluarAnggota(id, request);
        return ResponseEntity.ok(BaseResponse.success(updated, "Anggota berhasil dikeluarkan"));
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS')")
    public ResponseEntity<BaseResponse<Anggota>> updateStatusKeanggotaan(
            @PathVariable("id") String id,
            @Valid @RequestBody UpdateStatusAnggotaRequest request
    ) {
        Anggota updated = anggotaService.updateStatusKeanggotaan(id, request);
        String actionMsg = "DIBEKUKAN".equalsIgnoreCase(request.getStatus())
                ? "Status anggota berhasil dibekukan"
                : "Anggota berhasil diaktifkan kembali";
        return ResponseEntity.ok(BaseResponse.success(updated, actionMsg));
    }

    @GetMapping("/{id}/saldo-sukarela")
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS') or (hasRole('ANGGOTA') and #jwt.claims['anggotaId'] == #id)")
    public ResponseEntity<BaseResponse<SaldoSukarelaResponse>> getSaldoSukarela(
            @PathVariable("id") String id,
            @AuthenticationPrincipal Jwt jwt
    ) {
        SaldoSukarelaResponse response = penarikanService.getSaldoSukarela(id);
        return ResponseEntity.ok(BaseResponse.success(response, "Berhasil mengambil saldo simpanan sukarela"));
    }
}

