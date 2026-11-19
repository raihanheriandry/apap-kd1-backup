package apap.tk.c01.kd1.service;

import apap.tk.c01.kd1.dto.response.Kd2RingkasanAnggotaResponse;
import apap.tk.c01.kd1.dto.response.Kd5RingkasanAnggotaResponse;

public interface ExternalClientService {

    void validateGerai(String geraiId);

    void validateGudang(String gudangId);

    Kd2RingkasanAnggotaResponse getKd2RingkasanAnggota(String anggotaId);

    Kd5RingkasanAnggotaResponse getKd5RingkasanAnggota(String anggotaId);

    void notifyBekukanPlafon(String anggotaId, String alasan);

    void notifyTutupPlafon(String anggotaId);

    java.util.Map<String, Long> getKontribusiTransaksi(int tahun, java.util.List<String> anggotaIds);
}
