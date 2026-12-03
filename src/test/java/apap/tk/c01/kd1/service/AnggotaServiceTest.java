package apap.tk.c01.kd1.service;

import apap.tk.c01.kd1.dto.request.*;
import apap.tk.c01.kd1.dto.response.DetailAnggotaResponse;
import apap.tk.c01.kd1.dto.response.InternalAnggotaResponse;
import apap.tk.c01.kd1.dto.response.Kd2RingkasanAnggotaResponse;
import apap.tk.c01.kd1.dto.response.Kd5RingkasanAnggotaResponse;
import apap.tk.c01.kd1.exception.BadRequestException;
import apap.tk.c01.kd1.exception.ConflictException;
import apap.tk.c01.kd1.exception.ResourceNotFoundException;
import apap.tk.c01.kd1.model.Akun;
import apap.tk.c01.kd1.model.Anggota;
import apap.tk.c01.kd1.model.RiwayatStatusAnggota;
import apap.tk.c01.kd1.repository.AkunRepository;
import apap.tk.c01.kd1.repository.AnggotaRepository;
import apap.tk.c01.kd1.repository.RiwayatStatusAnggotaRepository;
import apap.tk.c01.kd1.repository.SimpananRepository;
import apap.tk.c01.kd1.service.impl.AnggotaServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class AnggotaServiceTest {

    @Mock
    private AnggotaRepository anggotaRepository;

    @Mock
    private SimpananRepository simpananRepository;

    @Mock
    private RiwayatStatusAnggotaRepository riwayatStatusAnggotaRepository;

    @Mock
    private AkunRepository akunRepository;

    @Mock
    private ExternalClientService externalClientService;

    @InjectMocks
    private AnggotaServiceImpl anggotaService;

    private Anggota anggotaVerif;
    private Anggota anggotaAktif;

    @BeforeEach
    void setUp() {
        anggotaVerif = Anggota.builder()
                .id("ANG0001")
                .nomorAnggota("KOP-2026-0001")
                .nama("Budi Calon")
                .nik("1234567890123456")
                .email("budi@mail.com")
                .telepon("081234567890")
                .alamat("Jl. Desa")
                .statusKeanggotaan("MENUNGGU_VERIFIKASI")
                .build();

        anggotaAktif = Anggota.builder()
                .id("ANG0002")
                .nomorAnggota("KOP-2026-0002")
                .nama("Siti Aktif")
                .nik("6543210987654321")
                .email("siti@mail.com")
                .telepon("081298765432")
                .alamat("Jl. Mawar")
                .statusKeanggotaan("AKTIF")
                .tanggalAktivasi(LocalDateTime.now().minusMonths(2))
                .build();
    }

    @Test
    @DisplayName("getAllAnggota: Berhasil mengambil seluruh anggota")
    void testGetAllAnggota() {
        when(anggotaRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(anggotaVerif, anggotaAktif));

        List<Anggota> result = anggotaService.getAllAnggota("budi", "ALL");
        assertNotNull(result);
        assertEquals(2, result.size());
    }

    @Test
    @DisplayName("getAnggotaById: Berhasil mengembalikan DetailAnggotaResponse")
    void testGetAnggotaById() {
        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(anggotaVerif));
        when(simpananRepository.findByAnggota_IdOrderByTanggalSetorDesc("ANG0001"))
                .thenReturn(Collections.emptyList());
        when(riwayatStatusAnggotaRepository.findByAnggota_IdOrderByTanggalPerubahanDesc("ANG0001"))
                .thenReturn(Collections.emptyList());

        DetailAnggotaResponse detail = anggotaService.getAnggotaById("ANG0001");
        assertNotNull(detail);
        assertEquals("ANG0001", detail.getId());
        assertEquals("Budi Calon", detail.getNama());
    }

    @Test
    @DisplayName("createAnggota: Berhasil mendaftarkan calon anggota baru")
    void testCreateAnggota_Success() {
        CreateAnggotaRequest req = new CreateAnggotaRequest();
        req.setNama("Rudi Baru");
        req.setNik("9876543210987654");
        req.setEmail("rudi@mail.com");
        req.setTelepon("081122334455");
        req.setAlamat("Desa Baru");

        when(anggotaRepository.existsByNikAndStatusKeanggotaanNot(anyString(), eq("DITOLAK"))).thenReturn(false);
        when(anggotaRepository.existsByEmailAndStatusKeanggotaanNot(anyString(), eq("DITOLAK"))).thenReturn(false);
        when(anggotaRepository.findLatestAnggotaIds()).thenReturn(List.of("ANG0010"));
        when(anggotaRepository.findNomorAnggotaByTahun(anyInt())).thenReturn(List.of("KOP-2026-0010"));
        when(anggotaRepository.save(any(Anggota.class))).thenAnswer(i -> i.getArgument(0));

        Anggota created = anggotaService.createAnggota(req);
        assertNotNull(created);
        assertEquals("ANG0011", created.getId());
        assertEquals("MENUNGGU_VERIFIKASI", created.getStatusKeanggotaan());

        ArgumentCaptor<RiwayatStatusAnggota> riwayatCaptor = ArgumentCaptor.forClass(RiwayatStatusAnggota.class);
        verify(riwayatStatusAnggotaRepository, times(1)).save(riwayatCaptor.capture());
        RiwayatStatusAnggota savedRiwayat = riwayatCaptor.getValue();
        assertNull(savedRiwayat.getStatusSebelumnya());
        assertEquals("MENUNGGU_VERIFIKASI", savedRiwayat.getStatusBaru());
        assertEquals("PENGURUS", savedRiwayat.getDiubahOleh());
    }

    @Test
    @DisplayName("createAnggota: Gagal 409 Conflict jika NIK atau Email duplikat")
    void testCreateAnggota_DuplicateNikOrEmail() {
        CreateAnggotaRequest req = new CreateAnggotaRequest();
        req.setNama("Rudi Baru");
        req.setNik("1234567890123456");
        req.setEmail("budi@mail.com");
        req.setTelepon("081122334455");

        when(anggotaRepository.existsByNikAndStatusKeanggotaanNot("1234567890123456", "DITOLAK")).thenReturn(true);
        assertThrows(ConflictException.class, () -> anggotaService.createAnggota(req));

        when(anggotaRepository.existsByNikAndStatusKeanggotaanNot("1234567890123456", "DITOLAK")).thenReturn(false);
        when(anggotaRepository.existsByEmailAndStatusKeanggotaanNot("budi@mail.com", "DITOLAK")).thenReturn(true);
        assertThrows(ConflictException.class, () -> anggotaService.createAnggota(req));
    }

    @Test
    @DisplayName("updateAnggota: Berhasil mengubah data profil anggota")
    void testUpdateAnggota_Success() {
        when(anggotaRepository.findById("ANG0002")).thenReturn(Optional.of(anggotaAktif));
        when(anggotaRepository.existsByEmailAndStatusKeanggotaanNotAndIdNot(anyString(), eq("DITOLAK"), eq("ANG0002"))).thenReturn(false);
        when(anggotaRepository.save(any(Anggota.class))).thenAnswer(i -> i.getArgument(0));

        UpdateAnggotaRequest req = new UpdateAnggotaRequest();
        req.setNama("Siti Update");
        req.setEmail("siti.baru@mail.com");
        req.setTelepon("081298765432");
        req.setAlamat("Jl. Baru 2");

        Anggota updated = anggotaService.updateAnggota("ANG0002", req);
        assertEquals("Siti Update", updated.getNama());
        assertEquals("siti.baru@mail.com", updated.getEmail());
    }

    @Test
    @DisplayName("verifikasiAnggota: Berhasil verifikasi status ke MENUNGGU_SETORAN_POKOK")
    void testVerifikasiAnggota_Success() {
        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(anggotaVerif));
        when(anggotaRepository.save(any(Anggota.class))).thenAnswer(i -> i.getArgument(0));

        VerifikasiAnggotaRequest req = new VerifikasiAnggotaRequest();
        req.setAlasan("Berkas lengkap");

        Anggota res = anggotaService.verifikasiAnggota("ANG0001", req);
        assertEquals("MENUNGGU_SETORAN_POKOK", res.getStatusKeanggotaan());
        verify(riwayatStatusAnggotaRepository, times(1)).save(any(RiwayatStatusAnggota.class));
    }

    @Test
    @DisplayName("tolakAnggota: Berhasil tolak calon anggota dan nonaktifkan akun jika ada")
    void testTolakAnggota_Success() {
        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(anggotaVerif));
        when(anggotaRepository.save(any(Anggota.class))).thenAnswer(i -> i.getArgument(0));
        when(akunRepository.findByAnggotaId("ANG0001")).thenReturn(Optional.empty());

        TolakAnggotaRequest req = new TolakAnggotaRequest();
        req.setAlasan("KTP buram");

        Anggota res = anggotaService.tolakAnggota("ANG0001", req);
        assertEquals("DITOLAK", res.getStatusKeanggotaan());
    }

    @Test
    @DisplayName("updateStatusKeanggotaan: Membekukan dan mengaktifkan anggota")
    void testUpdateStatusAnggota() {
        when(anggotaRepository.findById("ANG0002")).thenReturn(Optional.of(anggotaAktif));
        when(anggotaRepository.save(any(Anggota.class))).thenAnswer(i -> i.getArgument(0));

        // Bekukan
        UpdateStatusAnggotaRequest reqBekukan = new UpdateStatusAnggotaRequest();
        reqBekukan.setStatusBaru("DIBEKUKAN");
        reqBekukan.setAlasan("Pelanggaran aturan");

        Anggota dibekukan = anggotaService.updateStatusKeanggotaan("ANG0002", reqBekukan);
        assertEquals("DIBEKUKAN", dibekukan.getStatusKeanggotaan());
        verify(externalClientService, times(1)).notifyBekukanPlafon(eq("ANG0002"), anyString());

        // Aktifkan kembali dari DIBEKUKAN
        UpdateStatusAnggotaRequest reqAktif = new UpdateStatusAnggotaRequest();
        reqAktif.setStatusBaru("AKTIF");
        reqAktif.setAlasan("Masalah selesai");

        Anggota diaktifkan = anggotaService.updateStatusKeanggotaan("ANG0002", reqAktif);
        assertEquals("AKTIF", diaktifkan.getStatusKeanggotaan());
    }

    @Test
    @DisplayName("updateStatusKeanggotaan: Aktivasi ulang NONAKTIF -> AKTIF wajib lunas 3 periode simpanan wajib terakhir")
    void testUpdateStatusAnggota_NonaktifReactivation() {
        Anggota anggotaNonaktif = Anggota.builder()
                .id("ANG0003")
                .nomorAnggota("KOP-2026-0003")
                .nama("Dedi Nonaktif")
                .statusKeanggotaan("NONAKTIF")
                .tanggalAktivasi(LocalDateTime.now().minusMonths(6))
                .build();

        when(anggotaRepository.findById("ANG0003")).thenReturn(Optional.of(anggotaNonaktif));
        when(anggotaRepository.save(any(Anggota.class))).thenAnswer(i -> i.getArgument(0));

        UpdateStatusAnggotaRequest reqAktif = UpdateStatusAnggotaRequest.builder()
                .statusBaru("AKTIF")
                .alasan("Pelunasan simpanan wajib")
                .build();

        // Masih menunggak -> 409 Conflict
        when(simpananRepository.existsByAnggota_IdAndJenisSimpananAndPeriodeAndStatus(
                eq("ANG0003"), eq("WAJIB"), anyString(), eq("AKTIF"))).thenReturn(false);
        ConflictException ex = assertThrows(ConflictException.class,
                () -> anggotaService.updateStatusKeanggotaan("ANG0003", reqAktif));
        assertTrue(ex.getMessage().contains("menunggak"));

        // Lunas 3 periode terakhir -> sukses AKTIF
        when(simpananRepository.existsByAnggota_IdAndJenisSimpananAndPeriodeAndStatus(
                eq("ANG0003"), eq("WAJIB"), anyString(), eq("AKTIF"))).thenReturn(true);
        Anggota aktifKembali = anggotaService.updateStatusKeanggotaan("ANG0003", reqAktif);
        assertEquals("AKTIF", aktifKembali.getStatusKeanggotaan());
    }

    @Test
    @DisplayName("keluarAnggota: Ditolak ConflictException 409 jika memiliki pinjaman di KD2 atau tagihan di KD5")
    void testKeluarAnggota_HasObligations() {
        when(anggotaRepository.findById("ANG0002")).thenReturn(Optional.of(anggotaAktif));

        Kd2RingkasanAnggotaResponse kd2WithLoan = Kd2RingkasanAnggotaResponse.builder()
                .jumlahPinjamanBerjalan(1L)
                .build();
        when(externalClientService.getKd2RingkasanAnggota("ANG0002")).thenReturn(kd2WithLoan);
        when(externalClientService.getKd5RingkasanAnggota("ANG0002")).thenReturn(null);

        KeluarAnggotaRequest req = new KeluarAnggotaRequest();
        req.setAlasan("Pindah domisili");

        assertThrows(ConflictException.class, () -> anggotaService.keluarAnggota("ANG0002", req));
    }

    @Test
    @DisplayName("keluarAnggota: Berhasil jika bebas kewajiban, menonaktifkan akun dan menutup plafon di KD2/KD5")
    void testKeluarAnggota_Success() {
        when(anggotaRepository.findById("ANG0002")).thenReturn(Optional.of(anggotaAktif));
        when(anggotaRepository.save(any(Anggota.class))).thenAnswer(i -> i.getArgument(0));

        Kd2RingkasanAnggotaResponse kd2Clean = Kd2RingkasanAnggotaResponse.builder()
                .jumlahPinjamanBerjalan(0L)
                .jumlahPengajuanDiajukan(0L)
                .build();
        Kd5RingkasanAnggotaResponse kd5Clean = Kd5RingkasanAnggotaResponse.builder()
                .jumlahTagihanTerbuka(0L)
                .totalSisaTagihan(0.0)
                .jumlahTagihanJatuhTempo(0L)
                .totalKlaimBelumDitagih(0.0)
                .build();

        when(externalClientService.getKd2RingkasanAnggota("ANG0002")).thenReturn(kd2Clean);
        when(externalClientService.getKd5RingkasanAnggota("ANG0002")).thenReturn(kd5Clean);

        Akun akunAnggota = Akun.builder().id("AKN0005").isAktif(true).build();
        when(akunRepository.findByAnggotaId("ANG0002")).thenReturn(Optional.of(akunAnggota));

        KeluarAnggotaRequest req = new KeluarAnggotaRequest();
        req.setAlasan("Pindah domisili luar kota");

        Anggota res = anggotaService.keluarAnggota("ANG0002", req);
        assertEquals("KELUAR", res.getStatusKeanggotaan());
        assertFalse(akunAnggota.getIsAktif());

        verify(externalClientService, times(1)).notifyTutupPlafon("ANG0002");
    }

    @Test
    @DisplayName("Internal endpoints: getInternalAnggota, getInternalAnggotaById, getInternalAnggotaBatch, bekukanAnggotaInternal")
    void testInternalEndpoints() {
        when(anggotaRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(anggotaAktif));

        List<InternalAnggotaResponse> activeList = anggotaService.getInternalAnggota(true, null);
        assertEquals(1, activeList.size());

        when(anggotaRepository.findById("ANG0002")).thenReturn(Optional.of(anggotaAktif));
        InternalAnggotaResponse single = anggotaService.getInternalAnggotaById("ANG0002");
        assertEquals("ANG0002", single.getId());

        when(anggotaRepository.findAllById(List.of("ANG0002"))).thenReturn(List.of(anggotaAktif));
        BatchAnggotaRequest batchReq = new BatchAnggotaRequest();
        batchReq.setIds(List.of("ANG0002"));
        List<InternalAnggotaResponse> batchList = anggotaService.getInternalAnggotaBatch(batchReq);
        assertEquals(1, batchList.size());

        // Bekukan dari KD2
        when(anggotaRepository.save(any(Anggota.class))).thenAnswer(i -> i.getArgument(0));
        BekukanAnggotaInternalRequest bekukanReq = new BekukanAnggotaInternalRequest();
        bekukanReq.setAlasan("Angsuran macet 3 bulan");
        bekukanReq.setSumber("KD2");

        Anggota bekuk = anggotaService.bekukanAnggotaInternal("ANG0002", bekukanReq);
        assertEquals("DIBEKUKAN", bekuk.getStatusKeanggotaan());
    }

    @Test
    @DisplayName("getAllAnggota & getInternalAnggota: Specification predicates and filter edge cases")
    @SuppressWarnings({"unchecked", "rawtypes"})
    void testSpecificationLambdasAndFilters() {
        Root<Anggota> root = mock(Root.class);
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        Path path = mock(Path.class);
        Predicate pred = mock(Predicate.class);

        when(root.get(anyString())).thenReturn(path);
        when(cb.lower(any())).thenReturn(path);
        when(cb.equal(any(), any())).thenReturn(pred);
        when(cb.notEqual(any(), any())).thenReturn(pred);
        when(cb.like(any(), anyString())).thenReturn(pred);
        when(cb.or(any(Predicate[].class))).thenReturn(pred);
        when(cb.and(any(Predicate[].class))).thenReturn(pred);

        when(anggotaRepository.findAll(any(Specification.class), any(Sort.class))).thenAnswer(inv -> {
            Specification<Anggota> spec = inv.getArgument(0);
            spec.toPredicate(root, query, cb);
            return List.of(anggotaAktif);
        });

        anggotaService.getAllAnggota("budi", "AKTIF");
        anggotaService.getAllAnggota("  ", "  ");
        anggotaService.getAllAnggota(null, null);
        anggotaService.getAllAnggota("a", "ALL");

        anggotaService.getInternalAnggota(true, "budi");
        anggotaService.getInternalAnggota(false, "  ");
        anggotaService.getInternalAnggota(null, null);

        verify(cb, atLeastOnce()).like(any(), anyString());
        verify(cb, atLeastOnce()).notEqual(any(), eq("AKTIF"));
    }

    @Test
    @DisplayName("createAnggota & updateAnggota: Validation and ID generation branches")
    void testCreateAndUpdateValidationBranches() {
        CreateAnggotaRequest req = new CreateAnggotaRequest();
        req.setNama("Test");
        req.setEmail("test@mail.com");
        req.setAlamat("Jl Test");

        // NIK null / invalid
        req.setNik(null);
        assertThrows(BadRequestException.class, () -> anggotaService.createAnggota(req));
        req.setNik("12345");
        assertThrows(BadRequestException.class, () -> anggotaService.createAnggota(req));

        // Telepon null / invalid
        req.setNik("1234567890123456");
        when(anggotaRepository.existsByNikAndStatusKeanggotaanNot(anyString(), eq("DITOLAK"))).thenReturn(false);
        when(anggotaRepository.existsByEmailAndStatusKeanggotaanNot(anyString(), eq("DITOLAK"))).thenReturn(false);
        req.setTelepon(null);
        assertThrows(BadRequestException.class, () -> anggotaService.createAnggota(req));
        req.setTelepon("123");
        assertThrows(BadRequestException.class, () -> anggotaService.createAnggota(req));

        // ID & Nomor & Riwayat ID generation edge cases
        req.setTelepon("081234567890");
        when(anggotaRepository.findLatestAnggotaIds()).thenReturn(Arrays.asList(null, "XXX", "ANGbad", "ANG0005", "ANG0002"));
        when(anggotaRepository.findNomorAnggotaByTahun(anyInt())).thenReturn(Arrays.asList(null, "BAD", "KOP-2026-bad", "KOP-2026-0005", "KOP-2026-0002"));
        when(riwayatStatusAnggotaRepository.findLatestRiwayatIds()).thenReturn(Arrays.asList(null, "XXX", "RSTbad", "RST0005", "RST0002"));
        when(anggotaRepository.save(any(Anggota.class))).thenAnswer(i -> i.getArgument(0));
        Anggota saved = anggotaService.createAnggota(req);
        assertEquals("ANG0006", saved.getId());

        // updateAnggota: DITOLAK, KELUAR, duplicate email, invalid telepon
        Anggota ditolak = Anggota.builder().id("ANG0099").statusKeanggotaan("DITOLAK").build();
        Anggota keluar = Anggota.builder().id("ANG0098").statusKeanggotaan("KELUAR").build();
        when(anggotaRepository.findById("ANG0099")).thenReturn(Optional.of(ditolak));
        when(anggotaRepository.findById("ANG0098")).thenReturn(Optional.of(keluar));
        when(anggotaRepository.findById("ANG0002")).thenReturn(Optional.of(anggotaAktif));

        UpdateAnggotaRequest ureq = new UpdateAnggotaRequest();
        ureq.setNama("U");
        ureq.setEmail("u@mail.com");
        ureq.setTelepon("081234567890");
        ureq.setAlamat("Jl");

        assertThrows(ConflictException.class, () -> anggotaService.updateAnggota("ANG0099", ureq));
        assertThrows(ConflictException.class, () -> anggotaService.updateAnggota("ANG0098", ureq));

        when(anggotaRepository.existsByEmailAndStatusKeanggotaanNotAndIdNot("u@mail.com", "DITOLAK", "ANG0002")).thenReturn(true);
        assertThrows(ConflictException.class, () -> anggotaService.updateAnggota("ANG0002", ureq));

        when(anggotaRepository.existsByEmailAndStatusKeanggotaanNotAndIdNot("u@mail.com", "DITOLAK", "ANG0002")).thenReturn(false);
        ureq.setTelepon(null);
        assertThrows(BadRequestException.class, () -> anggotaService.updateAnggota("ANG0002", ureq));
        ureq.setTelepon("abc");
        assertThrows(BadRequestException.class, () -> anggotaService.updateAnggota("ANG0002", ureq));
    }

    @Test
    @DisplayName("verifikasiAnggota & tolakAnggota: All edge branches")
    void testVerifikasiDanTolakBranches() {
        when(anggotaRepository.findById("ANG0002")).thenReturn(Optional.of(anggotaAktif));
        assertThrows(ConflictException.class, () -> anggotaService.verifikasiAnggota("ANG0002", null));
        assertThrows(ConflictException.class, () -> anggotaService.tolakAnggota("ANG0002", new TolakAnggotaRequest()));

        // verifikasi with null request
        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(anggotaVerif));
        when(anggotaRepository.save(any(Anggota.class))).thenAnswer(i -> i.getArgument(0));
        anggotaService.verifikasiAnggota("ANG0001", null);

        // verifikasi with blank alasan
        anggotaVerif.setStatusKeanggotaan("MENUNGGU_VERIFIKASI");
        VerifikasiAnggotaRequest blankReq = new VerifikasiAnggotaRequest();
        blankReq.setAction("VERIFIKASI");
        blankReq.setAlasan("   ");
        anggotaService.verifikasiAnggota("ANG0001", blankReq);

        // verifikasi with action TOLAK -> delegates to tolakAnggota (also deactivates akun!)
        anggotaVerif.setStatusKeanggotaan("MENUNGGU_VERIFIKASI");
        Akun akun = Akun.builder().id("AKN0010").isAktif(true).build();
        when(akunRepository.findByAnggotaId("ANG0001")).thenReturn(Optional.of(akun));
        VerifikasiAnggotaRequest tolakViaVerif = new VerifikasiAnggotaRequest();
        tolakViaVerif.setAction("TOLAK");
        tolakViaVerif.setAlasan("Data tidak valid");
        Anggota rejected = anggotaService.verifikasiAnggota("ANG0001", tolakViaVerif);
        assertEquals("DITOLAK", rejected.getStatusKeanggotaan());
        assertFalse(akun.getIsAktif());

        // tolakAnggota with null / blank alasan
        anggotaVerif.setStatusKeanggotaan("MENUNGGU_VERIFIKASI");
        assertThrows(BadRequestException.class, () -> anggotaService.tolakAnggota("ANG0001", null));
        assertThrows(BadRequestException.class, () -> anggotaService.tolakAnggota("ANG0001", new TolakAnggotaRequest()));
        TolakAnggotaRequest blankTolak = new TolakAnggotaRequest();
        blankTolak.setAlasan("  ");
        assertThrows(BadRequestException.class, () -> anggotaService.tolakAnggota("ANG0001", blankTolak));
    }

    @Test
    @DisplayName("keluarAnggota: All status, alasan, and KD2/KD5 obligation branches")
    void testKeluarAnggota_AllBranches() {
        KeluarAnggotaRequest req = new KeluarAnggotaRequest();
        req.setAlasan("Alasan keluar");

        // Invalid status MENUNGGU_VERIFIKASI
        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(anggotaVerif));
        assertThrows(ConflictException.class, () -> anggotaService.keluarAnggota("ANG0001", req));

        // Blank/null alasan
        when(anggotaRepository.findById("ANG0002")).thenReturn(Optional.of(anggotaAktif));
        KeluarAnggotaRequest nullAlasan = new KeluarAnggotaRequest();
        assertThrows(BadRequestException.class, () -> anggotaService.keluarAnggota("ANG0002", nullAlasan));
        nullAlasan.setAlasan("   ");
        assertThrows(BadRequestException.class, () -> anggotaService.keluarAnggota("ANG0002", nullAlasan));

        // KD2 pengajuanDiajukan > 0 and KD5 sisaTagihan / jatuhTempo / klaimBelumDitagih > 0
        when(externalClientService.getKd2RingkasanAnggota("ANG0002")).thenReturn(
                Kd2RingkasanAnggotaResponse.builder().jumlahPinjamanBerjalan(null).jumlahPengajuanDiajukan(2L).build()
        );
        when(externalClientService.getKd5RingkasanAnggota("ANG0002")).thenReturn(
                Kd5RingkasanAnggotaResponse.builder()
                        .jumlahTagihanTerbuka(0L).totalSisaTagihan(50000.0)
                        .jumlahTagihanJatuhTempo(1L).totalKlaimBelumDitagih(25000.0).build()
        );
        assertThrows(ConflictException.class, () -> anggotaService.keluarAnggota("ANG0002", req));

        // KD5 with only jumlahTagihanJatuhTempo > 0 and null other fields
        when(externalClientService.getKd2RingkasanAnggota("ANG0002")).thenReturn(null);
        when(externalClientService.getKd5RingkasanAnggota("ANG0002")).thenReturn(
                Kd5RingkasanAnggotaResponse.builder()
                        .jumlahTagihanTerbuka(null).totalSisaTagihan(null)
                        .jumlahTagihanJatuhTempo(1L).totalKlaimBelumDitagih(null).build()
        );
        assertThrows(ConflictException.class, () -> anggotaService.keluarAnggota("ANG0002", req));

        // Allowed from DIBEKUKAN and NONAKTIF with null KD2 & null KD5
        when(externalClientService.getKd2RingkasanAnggota(anyString())).thenReturn(null);
        when(externalClientService.getKd5RingkasanAnggota(anyString())).thenReturn(null);
        when(anggotaRepository.save(any(Anggota.class))).thenAnswer(i -> i.getArgument(0));
        when(akunRepository.findByAnggotaId(anyString())).thenReturn(Optional.empty());

        Anggota dibekukan = Anggota.builder().id("ANG0010").statusKeanggotaan("DIBEKUKAN").build();
        when(anggotaRepository.findById("ANG0010")).thenReturn(Optional.of(dibekukan));
        assertEquals("KELUAR", anggotaService.keluarAnggota("ANG0010", req).getStatusKeanggotaan());

        Anggota nonaktif = Anggota.builder().id("ANG0011").statusKeanggotaan("NONAKTIF").build();
        when(anggotaRepository.findById("ANG0011")).thenReturn(Optional.of(nonaktif));
        assertEquals("KELUAR", anggotaService.keluarAnggota("ANG0011", req).getStatusKeanggotaan());
    }

    @Test
    @DisplayName("updateStatusKeanggotaan & internal methods: Remaining error and default branches")
    void testUpdateStatusAndInternalBranches() {
        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(anggotaVerif));
        when(anggotaRepository.findById("ANG0002")).thenReturn(Optional.of(anggotaAktif));
        when(anggotaRepository.save(any(Anggota.class))).thenAnswer(i -> i.getArgument(0));

        // DIBEKUKAN on non-AKTIF -> 409
        UpdateStatusAnggotaRequest reqBeku = UpdateStatusAnggotaRequest.builder().statusBaru("DIBEKUKAN").alasan("A").build();
        assertThrows(ConflictException.class, () -> anggotaService.updateStatusKeanggotaan("ANG0001", reqBeku));

        // DIBEKUKAN with null / blank alasan -> 400
        assertThrows(BadRequestException.class, () -> anggotaService.updateStatusKeanggotaan("ANG0002",
                UpdateStatusAnggotaRequest.builder().statusBaru("DIBEKUKAN").alasan(null).build()));
        assertThrows(BadRequestException.class, () -> anggotaService.updateStatusKeanggotaan("ANG0002",
                UpdateStatusAnggotaRequest.builder().statusBaru("DIBEKUKAN").alasan("  ").build()));

        // AKTIF on MENUNGGU_VERIFIKASI -> 409
        assertThrows(ConflictException.class, () -> anggotaService.updateStatusKeanggotaan("ANG0001",
                UpdateStatusAnggotaRequest.builder().statusBaru("AKTIF").build()));

        // Invalid / null target status -> 400
        assertThrows(BadRequestException.class, () -> anggotaService.updateStatusKeanggotaan("ANG0002",
                UpdateStatusAnggotaRequest.builder().statusBaru("INVALID").build()));
        assertThrows(BadRequestException.class, () -> anggotaService.updateStatusKeanggotaan("ANG0002",
                new UpdateStatusAnggotaRequest()));

        // DIBEKUKAN -> AKTIF with null & blank alasan
        Anggota dibekukan = Anggota.builder().id("ANG0020").statusKeanggotaan("DIBEKUKAN").build();
        when(anggotaRepository.findById("ANG0020")).thenReturn(Optional.of(dibekukan));
        anggotaService.updateStatusKeanggotaan("ANG0020", UpdateStatusAnggotaRequest.builder().statusBaru("AKTIF").alasan("  ").build());

        // NONAKTIF -> AKTIF with null alasan
        Anggota nonaktif = Anggota.builder().id("ANG0021").statusKeanggotaan("NONAKTIF").build();
        when(anggotaRepository.findById("ANG0021")).thenReturn(Optional.of(nonaktif));
        when(simpananRepository.existsByAnggota_IdAndJenisSimpananAndPeriodeAndStatus(eq("ANG0021"), eq("WAJIB"), anyString(), eq("AKTIF")))
                .thenReturn(true);
        anggotaService.updateStatusKeanggotaan("ANG0021", UpdateStatusAnggotaRequest.builder().statusBaru("AKTIF").alasan(null).build());

        // Internal batch empty/null
        assertTrue(anggotaService.getInternalAnggotaBatch(null).isEmpty());
        assertTrue(anggotaService.getInternalAnggotaBatch(new BatchAnggotaRequest()).isEmpty());
        BatchAnggotaRequest emptyBatch = new BatchAnggotaRequest();
        emptyBatch.setIds(Collections.emptyList());
        assertTrue(anggotaService.getInternalAnggotaBatch(emptyBatch).isEmpty());

        // getInternalAnggotaById not found
        when(anggotaRepository.findById("NONE")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> anggotaService.getInternalAnggotaById("NONE"));

        // bekukanAnggotaInternal: not found, non-AKTIF (idempotent), null/blank request fields
        assertThrows(ResourceNotFoundException.class, () -> anggotaService.bekukanAnggotaInternal("NONE", null));
        assertEquals("MENUNGGU_VERIFIKASI", anggotaService.bekukanAnggotaInternal("ANG0001", null).getStatusKeanggotaan());

        anggotaAktif.setStatusKeanggotaan("AKTIF");
        assertEquals("DIBEKUKAN", anggotaService.bekukanAnggotaInternal("ANG0002", null).getStatusKeanggotaan());

        anggotaAktif.setStatusKeanggotaan("AKTIF");
        BekukanAnggotaInternalRequest blankBeku = new BekukanAnggotaInternalRequest();
        blankBeku.setSumber("  ");
        blankBeku.setAlasan("  ");
        assertEquals("DIBEKUKAN", anggotaService.bekukanAnggotaInternal("ANG0002", blankBeku).getStatusKeanggotaan());
    }
}
