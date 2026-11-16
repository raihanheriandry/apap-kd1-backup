package apap.tk.c01.kd1.controller;

import apap.tk.c01.kd1.dto.request.CreateAkunRequest;
import apap.tk.c01.kd1.dto.request.UpdateAkunRequest;
import apap.tk.c01.kd1.dto.response.AkunResponse;
import apap.tk.c01.kd1.dto.response.BaseResponse;
import apap.tk.c01.kd1.model.Role;
import apap.tk.c01.kd1.service.AkunService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/akun")
@PreAuthorize("hasRole('ADMIN')")
public class AkunController {

    private final AkunService akunService;

    public AkunController(AkunService akunService) {
        this.akunService = akunService;
    }

    @GetMapping
    public ResponseEntity<BaseResponse<List<AkunResponse>>> getAllAkun(
            @RequestParam(value = "role", required = false) Role role,
            @RequestParam(value = "isAktif", required = false) Boolean isAktif
    ) {
        List<AkunResponse> list = akunService.getAllAkun(role, isAktif);
        return ResponseEntity.ok(BaseResponse.success(list, "Berhasil mengambil daftar akun"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<BaseResponse<AkunResponse>> getAkunById(@PathVariable("id") String id) {
        AkunResponse akun = akunService.getAkunById(id);
        return ResponseEntity.ok(BaseResponse.success(akun, "Berhasil mengambil detail akun"));
    }

    @PostMapping
    public ResponseEntity<BaseResponse<AkunResponse>> createAkun(@Valid @RequestBody CreateAkunRequest request) {
        AkunResponse created = akunService.createAkun(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(created, "Akun berhasil dibuat"));
    }

    @PutMapping("/{id}")
    public ResponseEntity<BaseResponse<AkunResponse>> updateAkun(
            @PathVariable("id") String id,
            @RequestBody UpdateAkunRequest request
    ) {
        AkunResponse updated = akunService.updateAkun(id, request);
        return ResponseEntity.ok(BaseResponse.success(updated, "Akun berhasil diperbarui"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<BaseResponse<Object>> deleteAkun(@PathVariable("id") String id) {
        akunService.deleteAkun(id);
        return ResponseEntity.ok(BaseResponse.success(null, "Akun berhasil dinonaktifkan"));
    }
}
