package apap.tk.c01.kd1.controller;

import apap.tk.c01.kd1.dto.request.BatalSimpananRequest;
import apap.tk.c01.kd1.dto.request.CreateSimpananPokokRequest;
import apap.tk.c01.kd1.dto.request.CreateSimpananRequest;
import apap.tk.c01.kd1.dto.request.UpdateSimpananRequest;
import apap.tk.c01.kd1.dto.response.BaseResponse;
import apap.tk.c01.kd1.model.Simpanan;
import apap.tk.c01.kd1.service.SimpananService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/simpanan", "/simpanan"})
public class SimpananController {

    private final SimpananService simpananService;

    public SimpananController(SimpananService simpananService) {
        this.simpananService = simpananService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS', 'ANGGOTA')")
    public ResponseEntity<BaseResponse<List<Simpanan>>> getAllSimpanan(
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "jenis", required = false) String jenis,
            @RequestParam(value = "periode", required = false) String periode,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "nominalMin", required = false) Long nominalMin,
            @RequestParam(value = "nominalMax", required = false) Long nominalMax,
            @AuthenticationPrincipal Jwt jwt
    ) {
        String anggotaIdFilter = null;
        if (jwt != null && "ANGGOTA".equalsIgnoreCase(jwt.getClaimAsString("role"))) {
            anggotaIdFilter = jwt.getClaimAsString("anggotaId");
        }

        List<Simpanan> list = simpananService.getAllSimpanan(search, jenis, periode, status, nominalMin, nominalMax, anggotaIdFilter);
        return ResponseEntity.ok(BaseResponse.success(list, "Berhasil mengambil seluruh transaksi simpanan"));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS', 'ANGGOTA')")
    public ResponseEntity<BaseResponse<Simpanan>> getSimpananById(
            @PathVariable("id") String id,
            @AuthenticationPrincipal Jwt jwt
    ) {
        Simpanan simpanan = simpananService.getSimpananById(id);

        if (jwt != null && "ANGGOTA".equalsIgnoreCase(jwt.getClaimAsString("role"))) {
            String anggotaId = jwt.getClaimAsString("anggotaId");
            if (simpanan.getAnggota() == null || !simpanan.getAnggota().getId().equals(anggotaId)) {
                throw new AccessDeniedException("Anda tidak memiliki akses ke data simpanan ini");
            }
        }

        return ResponseEntity.ok(BaseResponse.success(simpanan, "Berhasil mengambil detail transaksi simpanan"));
    }

    @PostMapping("/pokok")
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS')")
    public ResponseEntity<BaseResponse<Simpanan>> createSimpananPokok(@Valid @RequestBody CreateSimpananPokokRequest request) {
        Simpanan created = simpananService.createSimpananPokok(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(created, "Simpanan pokok berhasil dicatat dan status anggota telah aktif"));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS')")
    public ResponseEntity<BaseResponse<Simpanan>> createSimpanan(@Valid @RequestBody CreateSimpananRequest request) {
        Simpanan created = simpananService.createSimpanan(request);
        String jenis = request.getJenisSimpanan() != null ? request.getJenisSimpanan().toUpperCase() : "";
        String msg = "Simpanan " + jenis.toLowerCase() + " berhasil dicatat";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(created, msg));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS')")
    public ResponseEntity<BaseResponse<Simpanan>> updateSimpanan(
            @PathVariable("id") String id,
            @Valid @RequestBody UpdateSimpananRequest request
    ) {
        Simpanan updated = simpananService.updateSimpanan(id, request);
        return ResponseEntity.ok(BaseResponse.success(updated, "Simpanan berhasil dikoreksi"));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS')")
    public ResponseEntity<BaseResponse<Simpanan>> batalSimpanan(
            @PathVariable("id") String id,
            @RequestBody(required = false) BatalSimpananRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        String username = (jwt != null && jwt.getClaimAsString("username") != null)
                ? jwt.getClaimAsString("username")
                : (jwt != null ? jwt.getSubject() : "PENGURUS");
        Simpanan canceled = simpananService.batalSimpanan(id, request, username);
        return ResponseEntity.ok(BaseResponse.success(canceled, "Simpanan berhasil dibatalkan"));
    }
}

