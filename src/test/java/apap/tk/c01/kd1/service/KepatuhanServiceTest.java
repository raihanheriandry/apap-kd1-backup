package apap.tk.c01.kd1.service;

import apap.tk.c01.kd1.dto.response.KepatuhanResponse;
import apap.tk.c01.kd1.exception.BadRequestException;
import apap.tk.c01.kd1.model.Anggota;
import apap.tk.c01.kd1.model.PemeriksaanKepatuhan;
import apap.tk.c01.kd1.model.RiwayatStatusAnggota;
import apap.tk.c01.kd1.repository.AnggotaRepository;
import apap.tk.c01.kd1.repository.PemeriksaanKepatuhanRepository;
import apap.tk.c01.kd1.repository.RiwayatStatusAnggotaRepository;
import apap.tk.c01.kd1.repository.SimpananRepository;
import apap.tk.c01.kd1.service.impl.KepatuhanServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class KepatuhanServiceTest {

    @Mock
    private AnggotaRepository anggotaRepository;

    @Mock
    private SimpananRepository simpananRepository;

    @Mock
    private PemeriksaanKepatuhanRepository pemeriksaanKepatuhanRepository;

    @Mock
    private RiwayatStatusAnggotaRepository riwayatStatusAnggotaRepository;

    @Mock
    private ExternalClientService externalClientService;

    @InjectMocks
    private KepatuhanServiceImpl kepatuhanService;

    private Anggota anggota1;
    private Anggota anggota2;

    @BeforeEach
    void setUp() {
        anggota1 = Anggota.builder()
                .id("ANG0001")
                .nomorAnggota("AGT001")
                .nama("Budi Santoso")
                .statusKeanggotaan("AKTIF")
                .tanggalAktivasi(LocalDateTime.now().minusMonths(6))
                .build();

        anggota2 = Anggota.builder()
                .id("ANG0002")
                .nomorAnggota("AGT002")
                .nama("Siti Rahma")
                .statusKeanggotaan("AKTIF")
                .tanggalAktivasi(LocalDateTime.now().minusMonths(1))
                .build();
    }

    @Test
    @DisplayName("getKepatuhanData: Format bulan acuan tidak valid melempar BadRequestException")
    void testGetKepatuhanData_InvalidFormat() {
        assertThrows(BadRequestException.class, () -> kepatuhanService.getKepatuhanData("2026-13-99"));
    }

    @Test
    @DisplayName("getKepatuhanData: Berhasil mengambil data kepatuhan dengan bulan acuan spesifik")
    void testGetKepatuhanData_Success() {
        when(anggotaRepository.findByStatusKeanggotaan(eq("AKTIF"), any(Sort.class)))
                .thenReturn(List.of(anggota1, anggota2));
        when(anggotaRepository.findByStatusKeanggotaan(eq("NONAKTIF"), any(Sort.class)))
                .thenReturn(Collections.emptyList());
        PemeriksaanKepatuhan lastRun = PemeriksaanKepatuhan.builder()
                .id("PKP0001")
                .waktuEksekusi(LocalDateTime.now().minusDays(1))
                .periodeAwal("2026-07")
                .periodeAkhir("2026-09")
                .jumlahDiperiksa(10)
                .jumlahDinonaktifkan(1)
                .build();
        when(pemeriksaanKepatuhanRepository.findTop5ByOrderByWaktuEksekusiDesc())
                .thenReturn(List.of(lastRun));

        // Anggota1 bayar semua periode
        when(simpananRepository.existsByAnggota_IdAndJenisSimpananAndPeriodeAndStatus(
                eq("ANG0001"), eq("WAJIB"), anyString(), eq("AKTIF")
        )).thenReturn(true);

        // Anggota2 tanggal aktivasi baru -> BELUM_DIEVALUASI
        KepatuhanResponse response = kepatuhanService.getKepatuhanData("2026-10");

        assertNotNull(response);
        assertEquals("2026-10", response.getBulanAcuan());
        assertEquals(1, response.getRingkasanEksekusi().size());
        assertEquals("PKP0001", response.getRingkasanEksekusi().get(0).getId());
        assertEquals(2, response.getDaftarAnggota().size());
        assertEquals("PATUH", response.getDaftarAnggota().get(0).getHasilKepatuhan());
        assertEquals("BELUM_DIEVALUASI", response.getDaftarAnggota().get(1).getHasilKepatuhan());
    }

    @Test
    @DisplayName("getKepatuhanData: Evaluasi status MENUNGGAK jika ada periode belum bayar")
    void testGetKepatuhanData_Menunggak() {
        when(anggotaRepository.findByStatusKeanggotaan(eq("AKTIF"), any(Sort.class)))
                .thenReturn(List.of(anggota1));
        when(anggotaRepository.findByStatusKeanggotaan(eq("NONAKTIF"), any(Sort.class)))
                .thenReturn(Collections.emptyList());
        when(pemeriksaanKepatuhanRepository.findTop5ByOrderByWaktuEksekusiDesc())
                .thenReturn(Collections.emptyList());

        // Simulasi tidak bayar
        when(simpananRepository.existsByAnggota_IdAndJenisSimpananAndPeriodeAndStatus(
                eq("ANG0001"), eq("WAJIB"), anyString(), eq("AKTIF")
        )).thenReturn(false);

        KepatuhanResponse response = kepatuhanService.getKepatuhanData(null);

        assertNotNull(response);
        assertEquals("MENUNGGAK", response.getDaftarAnggota().get(0).getHasilKepatuhan());
    }

    @Test
    @DisplayName("executeComplianceJob: Berhasil mengeksekusi job kepatuhan, menonaktifkan penunggak, dan panggil notifikasi")
    void testExecuteComplianceJob_Success() {
        when(anggotaRepository.findByStatusKeanggotaan(eq("AKTIF"), any(Sort.class)))
                .thenReturn(List.of(anggota1));
        when(pemeriksaanKepatuhanRepository.findLatestPemeriksaanIds())
                .thenReturn(List.of("PKP0001"));
        when(riwayatStatusAnggotaRepository.findLatestRiwayatIds())
                .thenReturn(List.of("RST0005"));

        when(pemeriksaanKepatuhanRepository.save(any(PemeriksaanKepatuhan.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Anggota1 menunggak
        when(simpananRepository.existsByAnggota_IdAndJenisSimpananAndPeriodeAndStatus(
                eq("ANG0001"), eq("WAJIB"), anyString(), eq("AKTIF")
        )).thenReturn(false);

        PemeriksaanKepatuhan result = kepatuhanService.executeComplianceJob();

        assertNotNull(result);
        assertEquals("PKP0002", result.getId());
        assertEquals(1, result.getJumlahDiperiksa());
        assertEquals(1, result.getJumlahDinonaktifkan());
        assertEquals("NONAKTIF", anggota1.getStatusKeanggotaan());

        ArgumentCaptor<RiwayatStatusAnggota> riwayatCaptor = ArgumentCaptor.forClass(RiwayatStatusAnggota.class);
        verify(riwayatStatusAnggotaRepository, times(1)).save(riwayatCaptor.capture());
        RiwayatStatusAnggota savedRiwayat = riwayatCaptor.getValue();
        assertEquals("SISTEM", savedRiwayat.getDiubahOleh());
        assertEquals("NONAKTIF", savedRiwayat.getStatusBaru());
        assertNotNull(savedRiwayat.getPemeriksaan());
        assertEquals("PKP0002", savedRiwayat.getPemeriksaan().getId());
        verify(externalClientService, times(1)).notifyBekukanPlafon(eq("ANG0001"), anyString());
    }

    @Test
    @DisplayName("getKepatuhanData & executeComplianceJob: Remaining branch coverage")
    void testKepatuhanRemainingBranches() {
        Anggota aNullAktivasi = Anggota.builder().id("ANG0003").nama("Null Akt").statusKeanggotaan("AKTIF").tanggalAktivasi(null).build();
        Anggota aPatuh = Anggota.builder().id("ANG0004").nama("Patuh").statusKeanggotaan("AKTIF").tanggalAktivasi(LocalDateTime.now().minusMonths(6)).build();

        // Blank bulanAcuanStr + null tanggalAktivasi
        when(anggotaRepository.findByStatusKeanggotaan(eq("AKTIF"), any(Sort.class)))
                .thenReturn(List.of(aNullAktivasi));
        when(anggotaRepository.findByStatusKeanggotaan(eq("NONAKTIF"), any(Sort.class)))
                .thenReturn(Collections.emptyList());
        when(pemeriksaanKepatuhanRepository.findTop5ByOrderByWaktuEksekusiDesc())
                .thenReturn(Collections.emptyList());
        when(simpananRepository.existsByAnggota_IdAndJenisSimpananAndPeriodeAndStatus(anyString(), eq("WAJIB"), anyString(), eq("AKTIF")))
                .thenReturn(true);

        KepatuhanResponse blankRes = kepatuhanService.getKepatuhanData("   ");
        assertEquals("BELUM_DIEVALUASI", blankRes.getDaftarAnggota().get(0).getHasilKepatuhan());

        // executeComplianceJob: null aktivasi, after startOfP1 (anggota2), patuh (all paid), menunggak (anggota1), plus ID gen edge cases
        when(anggotaRepository.findByStatusKeanggotaan(eq("AKTIF"), any(Sort.class)))
                .thenReturn(List.of(aNullAktivasi, anggota2, aPatuh, anggota1));
        when(pemeriksaanKepatuhanRepository.findLatestPemeriksaanIds())
                .thenReturn(java.util.Arrays.asList(null, "XXX", "PKPbad", "PKP0005", "PKP0002"));
        when(riwayatStatusAnggotaRepository.findLatestRiwayatIds())
                .thenReturn(java.util.Arrays.asList(null, "XXX", "RSTbad", "RST0005", "RST0002"));
        when(pemeriksaanKepatuhanRepository.save(any(PemeriksaanKepatuhan.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(simpananRepository.existsByAnggota_IdAndJenisSimpananAndPeriodeAndStatus(eq("ANG0004"), eq("WAJIB"), anyString(), eq("AKTIF")))
                .thenReturn(true);
        when(simpananRepository.existsByAnggota_IdAndJenisSimpananAndPeriodeAndStatus(eq("ANG0001"), eq("WAJIB"), anyString(), eq("AKTIF")))
                .thenReturn(false);

        PemeriksaanKepatuhan res = kepatuhanService.executeComplianceJob();
        assertEquals("PKP0006", res.getId());
        assertEquals(2, res.getJumlahDiperiksa());
        assertEquals(1, res.getJumlahDinonaktifkan());
    }
}
