package apap.tk.c01.kd1.service;

import apap.tk.c01.kd1.model.RiwayatStatusAnggota;

import java.time.LocalDate;
import java.util.List;

public interface RiwayatStatusService {

    List<RiwayatStatusAnggota> getAllRiwayat(String search, String statusBaru, LocalDate startDate, LocalDate endDate);

    List<RiwayatStatusAnggota> getAllRiwayat(String search, String statusBaru, LocalDate startDate, LocalDate endDate, String anggotaIdFilter);

    RiwayatStatusAnggota getRiwayatById(String id);
}

