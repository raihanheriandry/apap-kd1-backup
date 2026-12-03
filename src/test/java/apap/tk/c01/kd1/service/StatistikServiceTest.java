package apap.tk.c01.kd1.service;

import apap.tk.c01.kd1.dto.response.StatistikResponse;
import apap.tk.c01.kd1.model.Anggota;
import apap.tk.c01.kd1.model.Simpanan;
import apap.tk.c01.kd1.repository.AnggotaRepository;
import apap.tk.c01.kd1.repository.SimpananRepository;
import apap.tk.c01.kd1.service.impl.StatistikServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class StatistikServiceTest {

    @Mock
    private AnggotaRepository anggotaRepository;

    @Mock
    private SimpananRepository simpananRepository;

    @InjectMocks
    private StatistikServiceImpl statistikService;

    private Anggota anggota1;
    private Simpanan simpananPokok;
    private Simpanan simpananWajib;

    @BeforeEach
    void setUp() {
        anggota1 = Anggota.builder()
                .id("ANG0001")
                .nama("Budi")
                .statusKeanggotaan("AKTIF")
                .tanggalDaftar(LocalDateTime.of(2026, 5, 10, 10, 0))
                .build();

        simpananPokok = Simpanan.builder()
                .id("SMP0001")
                .anggota(anggota1)
                .jenisSimpanan("POKOK")
                .nominal(100000L)
                .tanggalSetor(LocalDate.of(2026, 5, 12))
                .status("AKTIF")
                .build();

        simpananWajib = Simpanan.builder()
                .id("SMP0002")
                .anggota(anggota1)
                .jenisSimpanan("WAJIB")
                .nominal(50000L)
                .periode("2026-05")
                .tanggalSetor(LocalDate.of(2026, 5, 20))
                .status("AKTIF")
                .build();
    }

    @Test
    @DisplayName("getStatistik: Berhasil mengambil statistik tahunan secara default")
    void testGetStatistik_DefaultAnnual() {
        when(anggotaRepository.findAll()).thenReturn(List.of(anggota1));
        when(simpananRepository.findAll()).thenReturn(List.of(simpananPokok, simpananWajib));
        when(simpananRepository.sumNominalByTanggalSetorBetween(any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(150000L);

        StatistikResponse response = statistikService.getStatistik(2026, "ALL", "ALL");

        assertNotNull(response);
        assertEquals(2026, response.getTahun());
        assertEquals(1, response.getAnggotaBaruCount());
        assertEquals(100000L, response.getTotalSimpananByJenis().get("POKOK"));
        assertEquals(50000L, response.getTotalSimpananByJenis().get("WAJIB"));
        assertFalse(response.getTrenSimpanan().isEmpty());
    }

    @Test
    @DisplayName("getStatistik: Berhasil memfilter berdasarkan periode BULANAN")
    void testGetStatistik_Bulanan() {
        when(anggotaRepository.findAll()).thenReturn(List.of(anggota1));
        when(simpananRepository.findAll()).thenReturn(List.of(simpananPokok));

        StatistikResponse response = statistikService.getStatistik(2026, "BULANAN", "5");

        assertNotNull(response);
        assertEquals("BULANAN", response.getPeriodeType());
        assertEquals("5", response.getFilterValue());
        assertEquals(1, response.getAnggotaBaruCount());
    }

    @Test
    @DisplayName("getStatistik: Berhasil memfilter berdasarkan periode KUARTALAN")
    void testGetStatistik_Kuartalan() {
        when(anggotaRepository.findAll()).thenReturn(List.of(anggota1));
        when(simpananRepository.findAll()).thenReturn(List.of(simpananPokok, simpananWajib));

        for (String q : List.of("Q1", "Q2", "Q3", "Q4", "INVALID")) {
            StatistikResponse response = statistikService.getStatistik(2026, "KUARTALAN", q);
            assertNotNull(response);
            assertEquals("KUARTALAN", response.getPeriodeType());
        }
    }

    @Test
    @DisplayName("getStatistik: Remaining filter, null, catch, and jenis/status branches")
    void testGetStatistik_AllRemainingBranches() {
        Anggota aNullDaftar = Anggota.builder().id("ANG0002").tanggalDaftar(null).statusKeanggotaan("AKTIF").build();
        Anggota aBefore = Anggota.builder().id("ANG0003").tanggalDaftar(LocalDateTime.of(2025, 1, 1, 0, 0)).statusKeanggotaan("AKTIF").build();
        Anggota aAfter = Anggota.builder().id("ANG0004").tanggalDaftar(LocalDateTime.of(2027, 1, 1, 0, 0)).statusKeanggotaan("AKTIF").build();

        Simpanan sSukarela = Simpanan.builder().id("SMP0003").jenisSimpanan("SUKARELA").nominal(75000L)
                .tanggalSetor(LocalDate.of(2026, 5, 15)).status("AKTIF").build();
        Simpanan sOtherJenis = Simpanan.builder().id("SMP0004").jenisSimpanan("LAIN").nominal(10000L)
                .tanggalSetor(LocalDate.of(2026, 5, 15)).status("AKTIF").build();
        Simpanan sBatal = Simpanan.builder().id("SMP0005").jenisSimpanan("SUKARELA").nominal(50000L)
                .tanggalSetor(LocalDate.of(2026, 5, 15)).status("DIBATALKAN").build();
        Simpanan sNullDate = Simpanan.builder().id("SMP0006").jenisSimpanan("WAJIB").nominal(50000L)
                .tanggalSetor(null).status("AKTIF").build();
        Simpanan sBefore = Simpanan.builder().id("SMP0007").jenisSimpanan("POKOK").nominal(50000L)
                .tanggalSetor(LocalDate.of(2025, 1, 1)).status("AKTIF").build();
        Simpanan sAfter = Simpanan.builder().id("SMP0008").jenisSimpanan("POKOK").nominal(50000L)
                .tanggalSetor(LocalDate.of(2027, 1, 1)).status("AKTIF").build();

        when(anggotaRepository.findAll()).thenReturn(List.of(anggota1, aNullDaftar, aBefore, aAfter));
        when(simpananRepository.findAll()).thenReturn(List.of(simpananPokok, simpananWajib, sSukarela, sOtherJenis, sBatal, sNullDate, sBefore, sAfter));

        // Null & blank inputs
        StatistikResponse rNull = statistikService.getStatistik(null, null, null);
        assertEquals(LocalDate.now().getYear(), rNull.getTahun());
        StatistikResponse rBlank = statistikService.getStatistik(2026, "   ", "   ");
        assertEquals("ALL", rBlank.getPeriodeType());

        // MONTHLY valid + BULANAN invalid month (catch) + BULANAN ALL
        StatistikResponse rMonthly = statistikService.getStatistik(2026, "MONTHLY", "5");
        assertEquals(75000L, rMonthly.getTotalSimpananByJenis().get("SUKARELA"));
        assertNotNull(statistikService.getStatistik(2026, "BULANAN", "invalid"));
        assertNotNull(statistikService.getStatistik(2026, "BULANAN", "ALL"));

        // QUARTERLY valid + KUARTALAN ALL
        assertNotNull(statistikService.getStatistik(2026, "QUARTERLY", "Q2"));
        assertNotNull(statistikService.getStatistik(2026, "KUARTALAN", "ALL"));
    }
}
