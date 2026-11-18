package apap.tk.c01.kd1.service;

import apap.tk.c01.kd1.dto.request.BatchAnggotaRequest;
import apap.tk.c01.kd1.dto.request.BekukanAnggotaInternalRequest;
import apap.tk.c01.kd1.dto.request.CreateAnggotaRequest;
import apap.tk.c01.kd1.dto.request.KeluarAnggotaRequest;
import apap.tk.c01.kd1.dto.request.TolakAnggotaRequest;
import apap.tk.c01.kd1.dto.request.UpdateAnggotaRequest;
import apap.tk.c01.kd1.dto.request.UpdateStatusAnggotaRequest;
import apap.tk.c01.kd1.dto.request.VerifikasiAnggotaRequest;
import apap.tk.c01.kd1.dto.response.DetailAnggotaResponse;
import apap.tk.c01.kd1.dto.response.InternalAnggotaResponse;
import apap.tk.c01.kd1.model.Anggota;

import java.util.List;

public interface AnggotaService {

    List<Anggota> getAllAnggota(String search, String status);

    DetailAnggotaResponse getAnggotaById(String id);

    Anggota getAnggotaEntityById(String id);

    Anggota createAnggota(CreateAnggotaRequest request);

    Anggota updateAnggota(String id, UpdateAnggotaRequest request);

    Anggota verifikasiAnggota(String id, VerifikasiAnggotaRequest request);

    Anggota tolakAnggota(String id, TolakAnggotaRequest request);

    Anggota keluarAnggota(String id, KeluarAnggotaRequest request);

    Anggota updateStatusKeanggotaan(String id, UpdateStatusAnggotaRequest request);

    List<InternalAnggotaResponse> getInternalAnggota(Boolean aktif, String search);

    InternalAnggotaResponse getInternalAnggotaById(String id);

    List<InternalAnggotaResponse> getInternalAnggotaBatch(BatchAnggotaRequest request);

    Anggota bekukanAnggotaInternal(String id, BekukanAnggotaInternalRequest request);
}

