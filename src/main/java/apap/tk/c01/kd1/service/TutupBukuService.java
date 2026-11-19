package apap.tk.c01.kd1.service;

import apap.tk.c01.kd1.dto.request.CreatePeriodeTutupBukuRequest;
import apap.tk.c01.kd1.dto.response.DetailPeriodeResponse;
import apap.tk.c01.kd1.dto.response.PeriodeTutupBukuResponse;
import apap.tk.c01.kd1.dto.response.RiwayatSHUAnggotaResponse;

import java.util.List;

public interface TutupBukuService {

    List<PeriodeTutupBukuResponse> getAllPeriode();

    PeriodeTutupBukuResponse createPeriode(CreatePeriodeTutupBukuRequest request);

    void deletePeriode(String id);

    DetailPeriodeResponse hitungSHU(String id);

    DetailPeriodeResponse getDetailPeriode(String id, String search, String sortBy, String sortDir);

    PeriodeTutupBukuResponse tetapkanSHU(String id);

    PeriodeTutupBukuResponse bagikanSHU(String id);

    List<RiwayatSHUAnggotaResponse> getRiwayatSHUAnggota(String anggotaId);
}
