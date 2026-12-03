package apap.tk.c01.kd1.service;

import apap.tk.c01.kd1.dto.request.BatalSimpananRequest;
import apap.tk.c01.kd1.dto.request.CreateSimpananPokokRequest;
import apap.tk.c01.kd1.dto.request.CreateSimpananRequest;
import apap.tk.c01.kd1.dto.request.UpdateSimpananRequest;
import apap.tk.c01.kd1.dto.response.RingkasanSimpananResponse;
import apap.tk.c01.kd1.exception.BadRequestException;
import apap.tk.c01.kd1.exception.ConflictException;
import apap.tk.c01.kd1.exception.ResourceNotFoundException;
import apap.tk.c01.kd1.model.Anggota;
import apap.tk.c01.kd1.model.Simpanan;
import apap.tk.c01.kd1.repository.AnggotaRepository;
import apap.tk.c01.kd1.repository.PenarikanSimpananRepository;
import apap.tk.c01.kd1.repository.RiwayatStatusAnggotaRepository;
import apap.tk.c01.kd1.repository.SimpananRepository;
import apap.tk.c01.kd1.service.impl.SimpananServiceImpl;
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
import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class SimpananServiceTest {

    @Mock
    private SimpananRepository simpananRepository;

    @Mock
    private AnggotaRepository anggotaRepository;

    @Mock
    private RiwayatStatusAnggotaRepository riwayatStatusAnggotaRepository;

    @Mock
    private PenarikanSimpananRepository penarikanSimpananRepository;

    @InjectMocks
    private SimpananServiceImpl simpananService;

    private Anggota anggotaAktif;
    private Anggota anggotaMenungguPokok;
    private Simpanan simpananPokok;
    private Simpanan simpananWajib;
    private Simpanan simpananSukarela;

    @BeforeEach
    void setUp() {
        anggotaAktif = Anggota.builder()
                .id("ANG0001")
                .nomorAnggota("AGT001")
                .nama("Budi Santoso")
                .statusKeanggotaan("AKTIF")
                .tanggalAktivasi(LocalDateTime.of(2026, 1, 15, 10, 0))
                .build();

        anggotaMenungguPokok = Anggota.builder()
                .id("ANG0002")
                .nomorAnggota("AGT002")
                .nama("Siti Rahma")
                .statusKeanggotaan("MENUNGGU_SETORAN_POKOK")
                .build();

        simpananPokok = Simpanan.builder()
                .id("SMP0001")
                .anggota(anggotaAktif)
                .jenisSimpanan("POKOK")
                .nominal(100000L)
                .tanggalSetor(LocalDate.of(2026, 1, 15))
                .status("AKTIF")
                .build();

        simpananWajib = Simpanan.builder()
                .id("SMP0002")
                .anggota(anggotaAktif)
                .jenisSimpanan("WAJIB")
                .nominal(50000L)
                .periode("2026-02")
                .tanggalSetor(LocalDate.of(2026, 2, 10))
                .status("AKTIF")
                .build();

        simpananSukarela = Simpanan.builder()
                .id("SMP0003")
                .anggota(anggotaAktif)
                .jenisSimpanan("SUKARELA")
                .nominal(200000L)
                .tanggalSetor(LocalDate.of(2026, 3, 10))
                .status("AKTIF")
                .build();
    }

    @Test
    @DisplayName("getAllSimpanan: Berhasil mengambil seluruh simpanan dengan filter")
    void testGetAllSimpanan() {
        when(simpananRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(simpananPokok, simpananWajib));

        List<Simpanan> list1 = simpananService.getAllSimpanan("budi", "POKOK", "2026-01", 50000L, 200000L);
        List<Simpanan> list2 = simpananService.getAllSimpanan("budi", "ALL", "ALL", "AKTIF", 50000L, 200000L, "ANG0001");

        assertNotNull(list1);
        assertNotNull(list2);
        assertEquals(2, list1.size());
    }

    @Test
    @DisplayName("getSimpananById: Ditemukan dan tidak ditemukan")
    void testGetSimpananById() {
        when(simpananRepository.findById("SMP0001")).thenReturn(Optional.of(simpananPokok));
        when(simpananRepository.findById("SMP9999")).thenReturn(Optional.empty());

        assertNotNull(simpananService.getSimpananById("SMP0001"));
        assertThrows(ResourceNotFoundException.class, () -> simpananService.getSimpananById("SMP9999"));
    }

    @Test
    @DisplayName("createSimpananPokok: Berhasil mencatat simpanan pokok dan mengaktifkan anggota")
    void testCreateSimpananPokok_Success() {
        CreateSimpananPokokRequest req = new CreateSimpananPokokRequest();
        req.setAnggotaId("ANG0002");
        req.setNominal(100000L);
        req.setTanggalSetor(LocalDate.now());

        when(anggotaRepository.findById("ANG0002")).thenReturn(Optional.of(anggotaMenungguPokok));
        when(simpananRepository.findLatestSimpananIds()).thenReturn(List.of("SMP0005"));
        when(simpananRepository.save(any(Simpanan.class))).thenAnswer(i -> i.getArgument(0));

        Simpanan result = simpananService.createSimpananPokok(req);

        assertNotNull(result);
        assertEquals("SMP0006", result.getId());
        assertEquals("AKTIF", anggotaMenungguPokok.getStatusKeanggotaan());
        assertNotNull(anggotaMenungguPokok.getTanggalAktivasi());
        verify(riwayatStatusAnggotaRepository, times(1)).save(any());
    }

    @Test
    @DisplayName("createSimpananPokok: Validasi gagal jika status bukan MENUNGGU_SETORAN_POKOK")
    void testCreateSimpananPokok_InvalidStatus() {
        CreateSimpananPokokRequest req = new CreateSimpananPokokRequest();
        req.setAnggotaId("ANG0001");
        req.setNominal(100000L);
        req.setTanggalSetor(LocalDate.now());

        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(anggotaAktif));

        assertThrows(BadRequestException.class, () -> simpananService.createSimpananPokok(req));
    }

    @Test
    @DisplayName("createSimpananPokok: Validasi gagal jika tanggal di masa depan atau nominal < 100rb")
    void testCreateSimpananPokok_InvalidNominalOrDate() {
        CreateSimpananPokokRequest reqDate = new CreateSimpananPokokRequest();
        reqDate.setAnggotaId("ANG0002");
        reqDate.setNominal(100000L);
        reqDate.setTanggalSetor(LocalDate.now().plusDays(2));

        when(anggotaRepository.findById("ANG0002")).thenReturn(Optional.of(anggotaMenungguPokok));
        assertThrows(BadRequestException.class, () -> simpananService.createSimpananPokok(reqDate));

        CreateSimpananPokokRequest reqNom = new CreateSimpananPokokRequest();
        reqNom.setAnggotaId("ANG0002");
        reqNom.setNominal(50000L);
        reqNom.setTanggalSetor(LocalDate.now());
        assertThrows(BadRequestException.class, () -> simpananService.createSimpananPokok(reqNom));
    }

    @Test
    @DisplayName("createSimpanan: WAJIB sukses dan validasi periode")
    void testCreateSimpanan_Wajib() {
        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(anggotaAktif));

        // Format periode salah
        CreateSimpananRequest reqBad = new CreateSimpananRequest();
        reqBad.setAnggotaId("ANG0001");
        reqBad.setJenisSimpanan("WAJIB");
        reqBad.setNominal(50000L);
        reqBad.setTanggalSetor(LocalDate.now());
        reqBad.setPeriode("2026/02");
        assertThrows(BadRequestException.class, () -> simpananService.createSimpanan(reqBad));

        // Periode sebelum aktivasi (aktivasi Jan 2026, request 2025-12)
        reqBad.setPeriode("2025-12");
        assertThrows(BadRequestException.class, () -> simpananService.createSimpanan(reqBad));

        // Periode masa depan
        String futureYm = YearMonth.now().plusMonths(3).toString();
        reqBad.setPeriode(futureYm);
        assertThrows(BadRequestException.class, () -> simpananService.createSimpanan(reqBad));

        // Sukses
        CreateSimpananRequest reqOk = new CreateSimpananRequest();
        reqOk.setAnggotaId("ANG0001");
        reqOk.setJenisSimpanan("WAJIB");
        reqOk.setNominal(50000L);
        reqOk.setTanggalSetor(LocalDate.now());
        reqOk.setPeriode("2026-02");

        when(simpananRepository.findLatestSimpananIds()).thenReturn(List.of("SMP0010"));
        when(simpananRepository.save(any(Simpanan.class))).thenAnswer(i -> i.getArgument(0));

        Simpanan result = simpananService.createSimpanan(reqOk);
        assertNotNull(result);
        assertEquals("SMP0011", result.getId());
    }

    @Test
    @DisplayName("createSimpanan: SUKARELA ditolak jika menyertakan periode (PBI-BE-KD1-21)")
    void testCreateSimpanan_SukarelaWithPeriodeRejected() {
        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(anggotaAktif));

        CreateSimpananRequest req = new CreateSimpananRequest();
        req.setAnggotaId("ANG0001");
        req.setJenisSimpanan("SUKARELA");
        req.setNominal(100000L);
        req.setTanggalSetor(LocalDate.now());
        req.setPeriode("2026-02");

        assertThrows(BadRequestException.class, () -> simpananService.createSimpanan(req));
    }

    @Test
    @DisplayName("createSimpanan: SUKARELA sukses tanpa periode")
    void testCreateSimpanan_SukarelaSuccess() {
        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(anggotaAktif));
        when(simpananRepository.findLatestSimpananIds()).thenReturn(List.of("SMP0020"));
        when(simpananRepository.save(any(Simpanan.class))).thenAnswer(i -> i.getArgument(0));

        CreateSimpananRequest req = new CreateSimpananRequest();
        req.setAnggotaId("ANG0001");
        req.setJenisSimpanan("SUKARELA");
        req.setNominal(100000L);
        req.setTanggalSetor(LocalDate.now());

        Simpanan result = simpananService.createSimpanan(req);
        assertNotNull(result);
        assertEquals("SMP0021", result.getId());
        assertEquals("SUKARELA", result.getJenisSimpanan());
    }

    @Test
    @DisplayName("updateSimpanan: Validasi koreksi simpanan")
    void testUpdateSimpanan() {
        when(simpananRepository.findById("SMP0001")).thenReturn(Optional.of(simpananPokok));
        when(simpananRepository.findById("SMP0003")).thenReturn(Optional.of(simpananSukarela));

        UpdateSimpananRequest req = new UpdateSimpananRequest();
        req.setNominal(150000L);
        req.setKeterangan("Koreksi nominal");

        // POKOK tidak boleh dikoreksi (throws ConflictException)
        assertThrows(ConflictException.class, () -> simpananService.updateSimpanan("SMP0001", req));

        // SUKARELA sukses jika saldo aman
        when(simpananRepository.sumSimpananByAnggotaIdAndJenis("ANG0001", "SUKARELA")).thenReturn(200000L);
        when(penarikanSimpananRepository.sumPenarikanBerhasilByAnggotaId("ANG0001")).thenReturn(50000L);
        when(simpananRepository.save(any(Simpanan.class))).thenAnswer(i -> i.getArgument(0));

        Simpanan updated = simpananService.updateSimpanan("SMP0003", req);
        assertNotNull(updated);
        assertEquals(150000L, updated.getNominal());

        // Koreksi yang membuat saldo negatif melempar ConflictException
        when(penarikanSimpananRepository.sumPenarikanBerhasilByAnggotaId("ANG0001")).thenReturn(190000L);
        req.setNominal(10000L);
        assertThrows(ConflictException.class, () -> simpananService.updateSimpanan("SMP0003", req));
    }

    @Test
    @DisplayName("batalSimpanan: Soft delete dan validasi pembatalan simpanan")
    void testBatalSimpanan() {
        when(simpananRepository.findById("SMP0001")).thenReturn(Optional.of(simpananPokok));
        when(simpananRepository.findById("SMP0002")).thenReturn(Optional.of(simpananWajib));
        when(simpananRepository.findById("SMP0003")).thenReturn(Optional.of(simpananSukarela));

        BatalSimpananRequest req = new BatalSimpananRequest();
        req.setAlasanPembatalan("Salah setor");

        // POKOK tidak boleh dibatalkan (throws ConflictException)
        assertThrows(ConflictException.class, () -> simpananService.batalSimpanan("SMP0001", req, "pengurus"));

        // Simpanan hasil pembagian SHU terkunci: tidak boleh dikoreksi maupun dibatalkan (409 Conflict)
        Simpanan simpananShu = Simpanan.builder()
                .id("SMP0099")
                .anggota(anggotaAktif)
                .jenisSimpanan("SUKARELA")
                .nominal(250000L)
                .tanggalSetor(LocalDate.now())
                .status("AKTIF")
                .keterangan("Pembagian SHU Tahun 2025")
                .build();
        when(simpananRepository.findById("SMP0099")).thenReturn(Optional.of(simpananShu));
        UpdateSimpananRequest updateShuReq = new UpdateSimpananRequest();
        updateShuReq.setNominal(300000L);
        assertThrows(ConflictException.class, () -> simpananService.updateSimpanan("SMP0099", updateShuReq));
        assertThrows(ConflictException.class, () -> simpananService.batalSimpanan("SMP0099", req, "pengurus"));

        // WAJIB sukses dibatalkan
        when(simpananRepository.save(any(Simpanan.class))).thenAnswer(i -> i.getArgument(0));
        Simpanan cancelledWajib = simpananService.batalSimpanan("SMP0002", req, "pengurus");
        assertEquals("DIBATALKAN", cancelledWajib.getStatus());

        // Simpanan yang sudah BATAL tidak boleh dibatalkan lagi
        assertThrows(BadRequestException.class, () -> simpananService.batalSimpanan("SMP0002", req, "pengurus"));

        // SUKARELA ditolak jika membuat saldo negatif
        when(simpananRepository.sumSimpananByAnggotaIdAndJenis("ANG0001", "SUKARELA")).thenReturn(200000L);
        when(penarikanSimpananRepository.sumPenarikanBerhasilByAnggotaId("ANG0001")).thenReturn(150000L);
        assertThrows(ConflictException.class, () -> simpananService.batalSimpanan("SMP0003", req, "pengurus"));
    }

    @Test
    @DisplayName("getRingkasanSimpanan & getSaldoSukarela")
    void testRingkasanDanSaldo() {
        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(anggotaAktif));
        when(simpananRepository.sumSimpananByAnggotaIdAndJenis("ANG0001", "POKOK")).thenReturn(100000L);
        when(simpananRepository.sumSimpananByAnggotaIdAndJenis("ANG0001", "WAJIB")).thenReturn(50000L);
        when(simpananRepository.sumSimpananByAnggotaIdAndJenis("ANG0001", "SUKARELA")).thenReturn(200000L);
        when(penarikanSimpananRepository.sumPenarikanBerhasilByAnggotaId("ANG0001")).thenReturn(30000L);

        RingkasanSimpananResponse ringkasan = simpananService.getRingkasanSimpananByAnggotaId("ANG0001");
        assertNotNull(ringkasan);
        assertEquals(350000L, ringkasan.getTotal());

        long saldo = simpananService.getSaldoSukarela("ANG0001");
        assertEquals(170000L, saldo);
    }

    @Test
    @DisplayName("updateSimpanan: WAJIB sukses update dan validasi gagal")
    void testUpdateSimpanan_WajibDetails() {
        when(simpananRepository.findById("SMP0002")).thenReturn(Optional.of(simpananWajib));
        when(simpananRepository.save(any(Simpanan.class))).thenAnswer(i -> i.getArgument(0));

        // Update sukses
        UpdateSimpananRequest req = new UpdateSimpananRequest();
        req.setNominal(50000L);
        req.setKeterangan("Koreksi setor");
        req.setTanggalSetor(LocalDate.now());

        Simpanan updated = simpananService.updateSimpanan("SMP0002", req);
        assertNotNull(updated);
        assertEquals(50000L, updated.getNominal());

        // Nominal < 20000 -> BadRequest
        req.setNominal(10000L);
        assertThrows(BadRequestException.class, () -> simpananService.updateSimpanan("SMP0002", req));

        // Tanggal masa depan -> BadRequest
        req.setNominal(50000L);
        req.setTanggalSetor(LocalDate.now().plusDays(2));
        assertThrows(BadRequestException.class, () -> simpananService.updateSimpanan("SMP0002", req));

        // Format periode salah -> BadRequest
        req.setTanggalSetor(LocalDate.now());
        req.setPeriode("2026/01");
        assertThrows(BadRequestException.class, () -> simpananService.updateSimpanan("SMP0002", req));

        // Periode masa depan -> BadRequest
        req.setPeriode("2099-01");
        assertThrows(BadRequestException.class, () -> simpananService.updateSimpanan("SMP0002", req));

        // Periode duplikat -> ConflictException
        YearMonth past = YearMonth.now().minusMonths(1);
        req.setPeriode(past.toString());
        when(simpananRepository.existsByAnggota_IdAndJenisSimpananAndPeriodeAndStatus("ANG0001", "WAJIB", past.toString(), "AKTIF"))
                .thenReturn(true);
        assertThrows(ConflictException.class, () -> simpananService.updateSimpanan("SMP0002", req));
    }

    @Test
    @DisplayName("updateSimpanan: SUKARELA validasi gagal")
    void testUpdateSimpanan_SukarelaValidationFails() {
        when(simpananRepository.findById("SMP0003")).thenReturn(Optional.of(simpananSukarela));

        UpdateSimpananRequest req = new UpdateSimpananRequest();
        // Periode diisi untuk sukarela -> BadRequest
        req.setPeriode("2026-05");
        assertThrows(BadRequestException.class, () -> simpananService.updateSimpanan("SMP0003", req));

        // Tanggal masa depan -> BadRequest
        req.setPeriode(null);
        req.setTanggalSetor(LocalDate.now().plusDays(3));
        assertThrows(BadRequestException.class, () -> simpananService.updateSimpanan("SMP0003", req));

        // Nominal <= 0 -> BadRequest
        req.setTanggalSetor(LocalDate.now());
        req.setNominal(0L);
        assertThrows(BadRequestException.class, () -> simpananService.updateSimpanan("SMP0003", req));
    }

    @Test
    @DisplayName("getAllSimpanan: Execute Specification lambda with all filter combinations")
    @SuppressWarnings({"unchecked", "rawtypes"})
    void testGetAllSimpanan_SpecificationPredicates() {
        Root<Simpanan> root = mock(Root.class);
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

        when(simpananRepository.findAll(any(Specification.class), any(Sort.class))).thenAnswer(inv -> {
            Specification<Simpanan> spec = inv.getArgument(0);
            spec.toPredicate(root, query, cb);
            return List.of(simpananPokok);
        });

        simpananService.getAllSimpanan("budi", "WAJIB", "2026-01", "AKTIF", 10000L, 500000L, "ANG0001");
        simpananService.getAllSimpanan("  ", "  ", "  ", "  ", null, null, "  ");
        simpananService.getAllSimpanan(null, null, null, null, null, null, null);
        simpananService.getAllSimpanan("x", "ALL", "ALL", "ALL", null, null, null);

        verify(cb, atLeastOnce()).like(any(), anyString());
    }

    @Test
    @DisplayName("createSimpananPokok: Additional validation and ID generation branches")
    void testCreateSimpananPokok_AdditionalBranches() {
        when(anggotaRepository.findById("MISSING")).thenReturn(Optional.empty());
        CreateSimpananPokokRequest missingReq = new CreateSimpananPokokRequest();
        missingReq.setAnggotaId("MISSING");
        assertThrows(ResourceNotFoundException.class, () -> simpananService.createSimpananPokok(missingReq));

        when(anggotaRepository.findById("ANG0002")).thenReturn(Optional.of(anggotaMenungguPokok));

        // Null nominal
        CreateSimpananPokokRequest req = new CreateSimpananPokokRequest();
        req.setAnggotaId("ANG0002");
        req.setNominal(null);
        req.setTanggalSetor(LocalDate.now());
        assertThrows(BadRequestException.class, () -> simpananService.createSimpananPokok(req));

        // Null tanggalSetor
        req.setNominal(100000L);
        req.setTanggalSetor(null);
        assertThrows(BadRequestException.class, () -> simpananService.createSimpananPokok(req));

        // Already has POKOK
        req.setTanggalSetor(LocalDate.now());
        when(simpananRepository.existsByAnggota_IdAndJenisSimpananAndStatus("ANG0002", "POKOK", "AKTIF")).thenReturn(true);
        assertThrows(BadRequestException.class, () -> simpananService.createSimpananPokok(req));

        // Already has tanggalAktivasi + ID edge cases
        when(simpananRepository.existsByAnggota_IdAndJenisSimpananAndStatus("ANG0002", "POKOK", "AKTIF")).thenReturn(false);
        anggotaMenungguPokok.setTanggalAktivasi(LocalDateTime.now().minusDays(1));
        when(simpananRepository.findLatestSimpananIds()).thenReturn(Arrays.asList(null, "XXX", "SMPbad", "SMP0005", "SMP0002"));
        when(riwayatStatusAnggotaRepository.findLatestRiwayatIds()).thenReturn(Arrays.asList(null, "XXX", "RSTbad", "RST0005", "RST0002"));
        when(simpananRepository.save(any(Simpanan.class))).thenAnswer(i -> i.getArgument(0));

        Simpanan res = simpananService.createSimpananPokok(req);
        assertEquals("SMP0006", res.getId());
    }

    @Test
    @DisplayName("createSimpanan: Remaining validation branches for POKOK, invalid jenis, WAJIB, SUKARELA")
    void testCreateSimpanan_AllBranches() {
        CreateSimpananRequest req = new CreateSimpananRequest();
        req.setAnggotaId("ANG0001");

        // null jenis, POKOK jenis, invalid jenis
        req.setJenisSimpanan(null);
        assertThrows(BadRequestException.class, () -> simpananService.createSimpanan(req));
        req.setJenisSimpanan("POKOK");
        assertThrows(BadRequestException.class, () -> simpananService.createSimpanan(req));
        req.setJenisSimpanan("LAIN");
        assertThrows(BadRequestException.class, () -> simpananService.createSimpanan(req));

        // Member not found
        req.setJenisSimpanan("WAJIB");
        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> simpananService.createSimpanan(req));

        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(anggotaAktif));

        // Tanggal null / future
        req.setTanggalSetor(null);
        assertThrows(BadRequestException.class, () -> simpananService.createSimpanan(req));
        req.setTanggalSetor(LocalDate.now().plusDays(1));
        assertThrows(BadRequestException.class, () -> simpananService.createSimpanan(req));

        // WAJIB: invalid status DIBEKUKAN
        req.setTanggalSetor(LocalDate.now());
        anggotaAktif.setStatusKeanggotaan("DIBEKUKAN");
        assertThrows(BadRequestException.class, () -> simpananService.createSimpanan(req));

        // WAJIB: status NONAKTIF allowed, nominal null / < 20000, periode null, duplicate periode, null tanggalAktivasi
        anggotaAktif.setStatusKeanggotaan("NONAKTIF");
        req.setNominal(null);
        assertThrows(BadRequestException.class, () -> simpananService.createSimpanan(req));
        req.setNominal(10000L);
        assertThrows(BadRequestException.class, () -> simpananService.createSimpanan(req));

        req.setNominal(25000L);
        req.setPeriode(null);
        assertThrows(BadRequestException.class, () -> simpananService.createSimpanan(req));

        req.setPeriode("2026-02");
        when(simpananRepository.existsByAnggota_IdAndJenisSimpananAndPeriodeAndStatus("ANG0001", "WAJIB", "2026-02", "AKTIF"))
                .thenReturn(true);
        assertThrows(ConflictException.class, () -> simpananService.createSimpanan(req));

        // Null tanggalAktivasi succeeds for WAJIB
        anggotaAktif.setTanggalAktivasi(null);
        when(simpananRepository.existsByAnggota_IdAndJenisSimpananAndPeriodeAndStatus("ANG0001", "WAJIB", "2026-02", "AKTIF"))
                .thenReturn(false);
        when(simpananRepository.findLatestSimpananIds()).thenReturn(List.of());
        when(simpananRepository.save(any(Simpanan.class))).thenAnswer(i -> i.getArgument(0));
        assertNotNull(simpananService.createSimpanan(req));

        // SUKARELA: non-AKTIF rejected
        req.setJenisSimpanan("SUKARELA");
        assertThrows(BadRequestException.class, () -> simpananService.createSimpanan(req));

        anggotaAktif.setStatusKeanggotaan("AKTIF");
        req.setNominal(null);
        assertThrows(BadRequestException.class, () -> simpananService.createSimpanan(req));
        req.setNominal(0L);
        assertThrows(BadRequestException.class, () -> simpananService.createSimpanan(req));

        // SUKARELA with blank periode allowed
        req.setNominal(50000L);
        req.setPeriode("   ");
        assertNotNull(simpananService.createSimpanan(req));
    }

    @Test
    @DisplayName("getSaldoSukarela, getRingkasan, updateSimpanan & batalSimpanan: Remaining edge branches")
    void testRemainingSimpananBranches() {
        // Null sums
        when(simpananRepository.sumSimpananByAnggotaIdAndJenis("ANG0001", "SUKARELA")).thenReturn(null);
        when(penarikanSimpananRepository.sumPenarikanBerhasilByAnggotaId("ANG0001")).thenReturn(null);
        assertEquals(0L, simpananService.getSaldoSukarela("ANG0001"));

        when(anggotaRepository.findById("MISSING")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> simpananService.getRingkasanSimpananByAnggotaId("MISSING"));

        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(anggotaAktif));
        when(simpananRepository.sumSimpananByAnggotaIdAndJenis(eq("ANG0001"), anyString())).thenReturn(null);
        assertEquals(0L, simpananService.getRingkasanSimpananByAnggotaId("ANG0001").getTotal());

        // updateSimpanan on non-AKTIF
        Simpanan dibatalkan = Simpanan.builder().id("SMP0050").status("DIBATALKAN").jenisSimpanan("WAJIB").build();
        when(simpananRepository.findById("SMP0050")).thenReturn(Optional.of(dibatalkan));
        assertThrows(BadRequestException.class, () -> simpananService.updateSimpanan("SMP0050", new UpdateSimpananRequest()));

        // updateSimpanan WAJIB: non-SHU keterangan, all null fields, blank periode, same periode, before aktivasi, null aktivasi, valid new periode
        simpananWajib.setKeterangan("Setoran biasa");
        when(simpananRepository.findById("SMP0002")).thenReturn(Optional.of(simpananWajib));
        when(simpananRepository.save(any(Simpanan.class))).thenAnswer(i -> i.getArgument(0));

        // All null fields
        assertNotNull(simpananService.updateSimpanan("SMP0002", new UpdateSimpananRequest()));

        // Blank periode
        UpdateSimpananRequest blankPeriodeReq = new UpdateSimpananRequest();
        blankPeriodeReq.setPeriode("   ");
        assertNotNull(simpananService.updateSimpanan("SMP0002", blankPeriodeReq));

        // Before aktivasi
        UpdateSimpananRequest earlyReq = new UpdateSimpananRequest();
        earlyReq.setPeriode("2025-01");
        assertThrows(BadRequestException.class, () -> simpananService.updateSimpanan("SMP0002", earlyReq));

        // Same periode (skips duplicate check)
        UpdateSimpananRequest sameReq = new UpdateSimpananRequest();
        sameReq.setPeriode("2026-02");
        assertNotNull(simpananService.updateSimpanan("SMP0002", sameReq));

        // Different periode not duplicate + null tanggalAktivasi
        anggotaAktif.setTanggalAktivasi(null);
        UpdateSimpananRequest newPeriodReq = new UpdateSimpananRequest();
        newPeriodReq.setPeriode("2026-03");
        when(simpananRepository.existsByAnggota_IdAndJenisSimpananAndPeriodeAndStatus("ANG0001", "WAJIB", "2026-03", "AKTIF"))
                .thenReturn(false);
        assertEquals("2026-03", simpananService.updateSimpanan("SMP0002", newPeriodReq).getPeriode());

        // updateSimpanan SUKARELA: blank periode, null fields
        when(simpananRepository.findById("SMP0003")).thenReturn(Optional.of(simpananSukarela));
        UpdateSimpananRequest sukNull = new UpdateSimpananRequest();
        sukNull.setPeriode("  ");
        assertNotNull(simpananService.updateSimpanan("SMP0003", sukNull));

        // updateSimpanan unknown jenis (neither WAJIB nor SUKARELA)
        Simpanan lain = Simpanan.builder().id("SMP0051").status("AKTIF").jenisSimpanan("LAIN").anggota(anggotaAktif).build();
        when(simpananRepository.findById("SMP0051")).thenReturn(Optional.of(lain));
        assertNotNull(simpananService.updateSimpanan("SMP0051", new UpdateSimpananRequest()));

        // batalSimpanan: null request, blank alasan, SUKARELA success with null username & non-SHU keterangan
        simpananSukarela.setKeterangan("Tabungan biasa");
        assertThrows(BadRequestException.class, () -> simpananService.batalSimpanan("SMP0003", null, "admin"));
        BatalSimpananRequest blankAlasan = new BatalSimpananRequest();
        blankAlasan.setAlasanPembatalan("   ");
        assertThrows(BadRequestException.class, () -> simpananService.batalSimpanan("SMP0003", blankAlasan, "admin"));

        when(simpananRepository.sumSimpananByAnggotaIdAndJenis("ANG0001", "SUKARELA")).thenReturn(500000L);
        when(penarikanSimpananRepository.sumPenarikanBerhasilByAnggotaId("ANG0001")).thenReturn(0L);
        BatalSimpananRequest okBatal = new BatalSimpananRequest();
        okBatal.setAlasanPembatalan("Batal valid");
        Simpanan cancelled = simpananService.batalSimpanan("SMP0003", okBatal, null);
        assertEquals("PENGURUS", cancelled.getDibatalkanOleh());
    }
}
