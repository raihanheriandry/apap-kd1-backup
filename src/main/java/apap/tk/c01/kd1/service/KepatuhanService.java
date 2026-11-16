package apap.tk.c01.kd1.service;

import apap.tk.c01.kd1.dto.response.KepatuhanResponse;
import apap.tk.c01.kd1.model.PemeriksaanKepatuhan;

public interface KepatuhanService {

    KepatuhanResponse getKepatuhanData(String bulanAcuan);

    PemeriksaanKepatuhan executeComplianceJob();
}

