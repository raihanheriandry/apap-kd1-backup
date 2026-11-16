package apap.tk.c01.kd1.service.impl;

import apap.tk.c01.kd1.dto.response.DashboardStatsResponse;
import apap.tk.c01.kd1.repository.AnggotaRepository;
import apap.tk.c01.kd1.repository.SimpananRepository;
import apap.tk.c01.kd1.service.DashboardService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;

@Service
public class DashboardServiceImpl implements DashboardService {

    private final AnggotaRepository anggotaRepository;
    private final SimpananRepository simpananRepository;

    public DashboardServiceImpl(AnggotaRepository anggotaRepository, SimpananRepository simpananRepository) {
        this.anggotaRepository = anggotaRepository;
        this.simpananRepository = simpananRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardStatsResponse getDashboardStats() {
        long waitingVerification = anggotaRepository.countByStatusKeanggotaan("MENUNGGU_VERIFIKASI");
        long waitingPokok = anggotaRepository.countByStatusKeanggotaan("MENUNGGU_SETORAN_POKOK");
        long active = anggotaRepository.countByStatusKeanggotaan("AKTIF");
        long frozen = anggotaRepository.countByStatusKeanggotaan("DIBEKUKAN");
        long inactive = anggotaRepository.countByStatusKeanggotaan("NONAKTIF");

        YearMonth currentYm = YearMonth.now();
        LocalDate startDate = currentYm.atDay(1);
        LocalDate endDate = currentYm.atEndOfMonth();

        Long currentMonthSimpanan = simpananRepository.sumNominalByTanggalSetorBetween(startDate, endDate);

        return DashboardStatsResponse.builder()
                .waitingVerificationCount(waitingVerification)
                .waitingPokokCount(waitingPokok)
                .activeCount(active)
                .frozenCount(frozen)
                .inactiveCount(inactive)
                .totalCurrentMonthSimpanan(currentMonthSimpanan != null ? currentMonthSimpanan : 0L)
                .build();
    }
}

