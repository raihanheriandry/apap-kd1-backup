package apap.tk.c01.kd1.controller;

import apap.tk.c01.kd1.dto.response.BaseResponse;
import apap.tk.c01.kd1.model.RiwayatStatusAnggota;
import apap.tk.c01.kd1.service.RiwayatStatusService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping({"/api/riwayat-status", "/riwayat-status"})
@PreAuthorize("hasAnyRole('ADMIN', 'PENGURUS')")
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
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate
    ) {
        List<RiwayatStatusAnggota> list = riwayatStatusService.getAllRiwayat(search, statusBaru, startDate, endDate);
        return ResponseEntity.ok(BaseResponse.success(list, "Berhasil mengambil riwayat perubahan status"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<BaseResponse<RiwayatStatusAnggota>> getRiwayatById(@PathVariable("id") String id) {
        RiwayatStatusAnggota riwayat = riwayatStatusService.getRiwayatById(id);
        return ResponseEntity.ok(BaseResponse.success(riwayat, "Berhasil mengambil detail riwayat status"));
    }
}

