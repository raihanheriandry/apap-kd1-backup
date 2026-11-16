package apap.tk.c01.kd1.controller;

import apap.tk.c01.kd1.dto.response.BaseResponse;
import apap.tk.c01.kd1.dto.response.KepatuhanResponse;
import apap.tk.c01.kd1.model.PemeriksaanKepatuhan;
import apap.tk.c01.kd1.service.KepatuhanService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/simpanan/kepatuhan", "/simpanan/kepatuhan"})
@PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS')")
public class KepatuhanController {

    private final KepatuhanService kepatuhanService;

    public KepatuhanController(KepatuhanService kepatuhanService) {
        this.kepatuhanService = kepatuhanService;
    }

    @GetMapping
    public ResponseEntity<BaseResponse<KepatuhanResponse>> getKepatuhanData(
            @RequestParam(value = "bulanAcuan", required = false) String bulanAcuan
    ) {
        KepatuhanResponse response = kepatuhanService.getKepatuhanData(bulanAcuan);
        return ResponseEntity.ok(BaseResponse.success(response, "Berhasil mengambil data kepatuhan simpanan wajib"));
    }

    @PostMapping("/trigger")
    public ResponseEntity<BaseResponse<PemeriksaanKepatuhan>> triggerJobManual() {
        PemeriksaanKepatuhan pkp = kepatuhanService.executeComplianceJob();
        return ResponseEntity.ok(BaseResponse.success(pkp, "Job pemeriksaan kepatuhan berhasil dijalankan secara manual"));
    }
}

