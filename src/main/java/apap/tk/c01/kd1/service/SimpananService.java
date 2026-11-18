package apap.tk.c01.kd1.service;

import apap.tk.c01.kd1.dto.request.BatalSimpananRequest;
import apap.tk.c01.kd1.dto.request.CreateSimpananPokokRequest;
import apap.tk.c01.kd1.dto.request.CreateSimpananRequest;
import apap.tk.c01.kd1.dto.request.UpdateSimpananRequest;
import apap.tk.c01.kd1.model.Simpanan;

import java.util.List;

public interface SimpananService {

    List<Simpanan> getAllSimpanan(String search, String jenis, String periode, Long nominalMin, Long nominalMax);

    List<Simpanan> getAllSimpanan(String search, String jenis, String periode, String status, Long nominalMin, Long nominalMax, String anggotaIdFilter);

    Simpanan getSimpananById(String id);

    Simpanan createSimpananPokok(CreateSimpananPokokRequest request);

    Simpanan createSimpanan(CreateSimpananRequest request);

    Simpanan updateSimpanan(String id, UpdateSimpananRequest request);

    Simpanan batalSimpanan(String id, BatalSimpananRequest request, String username);

    long getSaldoSukarela(String anggotaId);

    apap.tk.c01.kd1.dto.response.RingkasanSimpananResponse getRingkasanSimpananByAnggotaId(String anggotaId);
}

