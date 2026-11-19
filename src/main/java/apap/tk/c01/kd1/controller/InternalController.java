package apap.tk.c01.kd1.controller;

import apap.tk.c01.kd1.dto.request.BatchAnggotaRequest;
import apap.tk.c01.kd1.dto.request.BatalDebitRequest;
import apap.tk.c01.kd1.dto.request.BekukanAnggotaInternalRequest;
import apap.tk.c01.kd1.dto.request.DebitSukarelaRequest;
import apap.tk.c01.kd1.dto.response.BaseResponse;
import apap.tk.c01.kd1.dto.response.DebitSukarelaResponse;
import apap.tk.c01.kd1.dto.response.InternalAnggotaResponse;
import apap.tk.c01.kd1.dto.response.PenarikanResponse;
import apap.tk.c01.kd1.dto.response.RingkasanSimpananResponse;
import apap.tk.c01.kd1.dto.response.SaldoSukarelaResponse;
import apap.tk.c01.kd1.model.Anggota;
import apap.tk.c01.kd1.service.AnggotaService;
import apap.tk.c01.kd1.service.PenarikanService;
import apap.tk.c01.kd1.service.SimpananService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/internal")
public class InternalController {

    private final AnggotaService anggotaService;
    private final SimpananService simpananService;
    private final PenarikanService penarikanService;

    public InternalController(
            AnggotaService anggotaService,
            SimpananService simpananService,
            PenarikanService penarikanService
    ) {
        this.anggotaService = anggotaService;
        this.simpananService = simpananService;
        this.penarikanService = penarikanService;
    }

    @GetMapping("/anggota")
    public ResponseEntity<BaseResponse<List<InternalAnggotaResponse>>> getInternalAnggota(
            @RequestParam(value = "aktif", required = false) Boolean aktif,
            @RequestParam(value = "search", required = false) String search
    ) {
        List<InternalAnggotaResponse> list = anggotaService.getInternalAnggota(aktif, search);
        return ResponseEntity.ok(BaseResponse.success(list, "Berhasil mengambil daftar anggota"));
    }

    @GetMapping("/anggota/{id}")
    public ResponseEntity<BaseResponse<InternalAnggotaResponse>> getInternalAnggotaById(
            @PathVariable("id") String id
    ) {
        InternalAnggotaResponse detail = anggotaService.getInternalAnggotaById(id);
        return ResponseEntity.ok(BaseResponse.success(detail, "Berhasil mengambil detail anggota"));
    }

    @PostMapping("/anggota/batch")
    public ResponseEntity<BaseResponse<List<InternalAnggotaResponse>>> getInternalAnggotaBatch(
            @RequestBody BatchAnggotaRequest request
    ) {
        List<InternalAnggotaResponse> list = anggotaService.getInternalAnggotaBatch(request);
        return ResponseEntity.ok(BaseResponse.success(list, "Berhasil mengambil data batch anggota"));
    }

    @GetMapping("/anggota/{id}/ringkasan-simpanan")
    public ResponseEntity<BaseResponse<RingkasanSimpananResponse>> getRingkasanSimpanan(
            @PathVariable("id") String id
    ) {
        RingkasanSimpananResponse response = simpananService.getRingkasanSimpananByAnggotaId(id);
        return ResponseEntity.ok(BaseResponse.success(response, "Berhasil mengambil ringkasan simpanan anggota"));
    }

    @PostMapping("/anggota/{id}/bekukan")
    public ResponseEntity<BaseResponse<Anggota>> bekukanAnggotaInternal(
            @PathVariable("id") String id,
            @RequestBody(required = false) BekukanAnggotaInternalRequest request
    ) {
        Anggota anggota = anggotaService.bekukanAnggotaInternal(id, request);
        return ResponseEntity.ok(BaseResponse.success(anggota, "Status anggota berhasil diproses"));
    }

    @GetMapping("/anggota/{id}/saldo-sukarela")
    public ResponseEntity<BaseResponse<SaldoSukarelaResponse>> getInternalSaldoSukarela(
            @PathVariable("id") String id
    ) {
        SaldoSukarelaResponse response = penarikanService.getSaldoSukarela(id);
        return ResponseEntity.ok(BaseResponse.success(response, "Berhasil mengambil saldo sukarela anggota"));
    }

    @PostMapping("/anggota/{id}/debit-sukarela")
    public ResponseEntity<BaseResponse<DebitSukarelaResponse>> debitSukarelaInternal(
            @PathVariable("id") String id,
            @Valid @RequestBody DebitSukarelaRequest request
    ) {
        DebitSukarelaResponse response = penarikanService.debitSukarelaInternal(id, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(response, "Debit simpanan sukarela berhasil"));
    }

    @PostMapping("/penarikan/{id}/batal")
    public ResponseEntity<BaseResponse<PenarikanResponse>> batalDebitInternal(
            @PathVariable("id") String id,
            @RequestBody(required = false) BatalDebitRequest request
    ) {
        PenarikanResponse response = penarikanService.batalDebitInternal(id, request);
        return ResponseEntity.ok(BaseResponse.success(response, "Pembatalan debit simpanan berhasil"));
    }
}
