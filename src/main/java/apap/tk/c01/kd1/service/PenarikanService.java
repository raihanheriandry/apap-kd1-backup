package apap.tk.c01.kd1.service;

import apap.tk.c01.kd1.dto.request.BatalDebitRequest;
import apap.tk.c01.kd1.dto.request.CreatePenarikanRequest;
import apap.tk.c01.kd1.dto.request.DebitSukarelaRequest;
import apap.tk.c01.kd1.dto.response.DebitSukarelaResponse;
import apap.tk.c01.kd1.dto.response.PenarikanResponse;
import apap.tk.c01.kd1.dto.response.SaldoSukarelaResponse;

import java.time.LocalDate;
import java.util.List;

public interface PenarikanService {

    SaldoSukarelaResponse getSaldoSukarela(String anggotaId);

    List<PenarikanResponse> getAllPenarikan(
            String sumber,
            String status,
            LocalDate tanggalMulai,
            LocalDate tanggalSelesai,
            String search,
            String anggotaIdFilter
    );

    PenarikanResponse createPenarikanManual(CreatePenarikanRequest request);

    DebitSukarelaResponse debitSukarelaInternal(String anggotaId, DebitSukarelaRequest request);

    PenarikanResponse batalDebitInternal(String penarikanId, BatalDebitRequest request);
}
