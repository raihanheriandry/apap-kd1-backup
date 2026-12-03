package apap.tk.c01.kd1.service;

import apap.tk.c01.kd1.exception.ResourceNotFoundException;
import apap.tk.c01.kd1.model.Anggota;
import apap.tk.c01.kd1.model.PemeriksaanKepatuhan;
import apap.tk.c01.kd1.model.RiwayatStatusAnggota;
import apap.tk.c01.kd1.repository.RiwayatStatusAnggotaRepository;
import apap.tk.c01.kd1.service.impl.RiwayatStatusServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class RiwayatStatusServiceTest {

    @Mock
    private RiwayatStatusAnggotaRepository riwayatStatusAnggotaRepository;

    @InjectMocks
    private RiwayatStatusServiceImpl riwayatStatusService;

    private RiwayatStatusAnggota riwayat;

    @BeforeEach
    void setUp() {
        Anggota anggota = Anggota.builder()
                .id("ANG0001")
                .nomorAnggota("AGT001")
                .nama("Budi Santoso")
                .build();

        riwayat = RiwayatStatusAnggota.builder()
                .id("RST0001")
                .anggota(anggota)
                .statusSebelumnya("MENUNGGU_VERIFIKASI")
                .statusBaru("MENUNGGU_SETORAN_POKOK")
                .tanggalPerubahan(LocalDateTime.now())
                .diubahOleh("PENGURUS")
                .alasan("Data diverifikasi")
                .build();
    }

    @Test
    @DisplayName("getAllRiwayat: Berhasil mengambil daftar riwayat dengan berbagai filter")
    void testGetAllRiwayat_WithFilters() {
        when(riwayatStatusAnggotaRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(riwayat));

        List<RiwayatStatusAnggota> result = riwayatStatusService.getAllRiwayat(
                "budi", "MENUNGGU_SETORAN_POKOK", LocalDate.now().minusDays(7), LocalDate.now(), "ANG0001"
        );
        assertEquals(1, result.size());

        List<RiwayatStatusAnggota> resultNoFilter = riwayatStatusService.getAllRiwayat(
                null, "ALL", null, null, null
        );
        assertEquals(1, resultNoFilter.size());

        List<RiwayatStatusAnggota> resultOldSignature = riwayatStatusService.getAllRiwayat(
                "budi", "MENUNGGU_SETORAN_POKOK", LocalDate.now().minusDays(7), LocalDate.now()
        );
        assertEquals(1, resultOldSignature.size());
    }

    @Test
    @DisplayName("getRiwayatById: Berhasil mengambil detail riwayat jika ditemukan")
    void testGetRiwayatById_Found() {
        when(riwayatStatusAnggotaRepository.findById("RST0001")).thenReturn(Optional.of(riwayat));

        RiwayatStatusAnggota result = riwayatStatusService.getRiwayatById("RST0001");
        assertNotNull(result);
        assertEquals("RST0001", result.getId());
    }

    @Test
    @DisplayName("getRiwayatById: Menyertakan relasi PemeriksaanKepatuhan jika diubahOleh = SISTEM")
    void testGetRiwayatById_SistemWithPemeriksaan() {
        PemeriksaanKepatuhan pemeriksaan = PemeriksaanKepatuhan.builder()
                .id("PKP0001")
                .waktuEksekusi(LocalDateTime.of(2026, 11, 1, 0, 5))
                .periodeAwal("2026-08")
                .periodeAkhir("2026-10")
                .jumlahDiperiksa(15)
                .jumlahDinonaktifkan(2)
                .build();

        RiwayatStatusAnggota riwayatSistem = RiwayatStatusAnggota.builder()
                .id("RST0010")
                .anggota(riwayat.getAnggota())
                .pemeriksaan(pemeriksaan)
                .statusSebelumnya("AKTIF")
                .statusBaru("NONAKTIF")
                .tanggalPerubahan(LocalDateTime.of(2026, 11, 1, 0, 5))
                .diubahOleh("SISTEM")
                .alasan("Menunggak simpanan wajib 3 periode")
                .build();

        when(riwayatStatusAnggotaRepository.findById("RST0010")).thenReturn(Optional.of(riwayatSistem));

        RiwayatStatusAnggota result = riwayatStatusService.getRiwayatById("RST0010");
        assertNotNull(result);
        assertEquals("SISTEM", result.getDiubahOleh());
        assertNotNull(result.getPemeriksaan());
        assertEquals("PKP0001", result.getPemeriksaan().getId());
        assertEquals("2026-08", result.getPemeriksaan().getPeriodeAwal());
        assertEquals("2026-10", result.getPemeriksaan().getPeriodeAkhir());
        assertNotNull(result.getPemeriksaan().getWaktuEksekusi());
    }

    @Test
    @DisplayName("getRiwayatById: Melempar ResourceNotFoundException jika ID tidak ditemukan")
    void testGetRiwayatById_NotFound() {
        when(riwayatStatusAnggotaRepository.findById("RST9999")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> riwayatStatusService.getRiwayatById("RST9999"));
    }

    @Test
    @DisplayName("getAllRiwayat: Execute Specification lambda for all filter combinations")
    @SuppressWarnings({"unchecked", "rawtypes"})
    void testGetAllRiwayat_SpecificationPredicates() {
        Root<RiwayatStatusAnggota> root = mock(Root.class);
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        Path path = mock(Path.class);
        Join join = mock(Join.class);
        Predicate pred = mock(Predicate.class);

        when(root.get(anyString())).thenReturn(path);
        when(path.get(anyString())).thenReturn(path);
        when(root.join(anyString(), any(JoinType.class))).thenReturn(join);
        when(join.get(anyString())).thenReturn(path);
        when(cb.lower(any())).thenReturn(path);
        when(cb.equal(any(), any())).thenReturn(pred);
        when(cb.greaterThanOrEqualTo(any(), any(Comparable.class))).thenReturn(pred);
        when(cb.lessThanOrEqualTo(any(), any(Comparable.class))).thenReturn(pred);
        when(cb.like(any(), anyString())).thenReturn(pred);
        when(cb.or(any(Predicate[].class))).thenReturn(pred);
        when(cb.and(any(Predicate[].class))).thenReturn(pred);

        when(riwayatStatusAnggotaRepository.findAll(any(Specification.class), any(Sort.class))).thenAnswer(inv -> {
            Specification<RiwayatStatusAnggota> spec = inv.getArgument(0);
            spec.toPredicate(root, query, cb);
            return List.of(riwayat);
        });

        riwayatStatusService.getAllRiwayat("budi", "AKTIF", LocalDate.now().minusDays(2), LocalDate.now(), "ANG0001");
        riwayatStatusService.getAllRiwayat("   ", "   ", null, null, "   ");
        riwayatStatusService.getAllRiwayat(null, "ALL", null, null, null);
        riwayatStatusService.getAllRiwayat(null, null, null, null, null);

        verify(cb, atLeastOnce()).like(any(), anyString());
    }
}
