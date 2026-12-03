package apap.tk.c01.kd1.service;

import apap.tk.c01.kd1.dto.request.CreatePeriodeTutupBukuRequest;
import apap.tk.c01.kd1.dto.response.DetailPeriodeResponse;
import apap.tk.c01.kd1.dto.response.PeriodeTutupBukuResponse;
import apap.tk.c01.kd1.dto.response.RiwayatSHUAnggotaResponse;
import apap.tk.c01.kd1.exception.BadRequestException;
import apap.tk.c01.kd1.exception.ConflictException;
import apap.tk.c01.kd1.exception.ResourceNotFoundException;
import apap.tk.c01.kd1.model.AlokasiSHU;
import apap.tk.c01.kd1.model.Anggota;
import apap.tk.c01.kd1.model.PeriodeTutupBuku;
import apap.tk.c01.kd1.model.Simpanan;
import apap.tk.c01.kd1.repository.AlokasiSHURepository;
import apap.tk.c01.kd1.repository.AnggotaRepository;
import apap.tk.c01.kd1.repository.PenarikanSimpananRepository;
import apap.tk.c01.kd1.repository.PeriodeTutupBukuRepository;
import apap.tk.c01.kd1.repository.SimpananRepository;
import apap.tk.c01.kd1.service.impl.TutupBukuServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class TutupBukuServiceTest {

    @Mock
    private PeriodeTutupBukuRepository periodeTutupBukuRepository;
    @Mock
    private AlokasiSHURepository alokasiSHURepository;
    @Mock
    private AnggotaRepository anggotaRepository;
    @Mock
    private SimpananRepository simpananRepository;
    @Mock
    private PenarikanSimpananRepository penarikanSimpananRepository;
    @Mock
    private ExternalClientService externalClientService;

    @InjectMocks
    private TutupBukuServiceImpl tutupBukuService;

    private PeriodeTutupBuku periodeDraf;
    private int pastYear;

    @BeforeEach
    void setUp() {
        pastYear = LocalDate.now().getYear() - 1;
        periodeDraf = PeriodeTutupBuku.builder()
                .id("TBK0001")
                .tahun(pastYear)
                .totalSHU(1_000_000L)
                .persenJasaModal(40)
                .persenJasaUsaha(60)
                .status("DRAF")
                .sisaPembulatan(0L)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    void testGetAllPeriode() {
        when(periodeTutupBukuRepository.findAllByOrderByTahunDesc()).thenReturn(List.of(periodeDraf));
        when(alokasiSHURepository.countByPeriode_IdAndTotalSHUGreaterThan("TBK0001", 0L)).thenReturn(3L);

        List<PeriodeTutupBukuResponse> result = tutupBukuService.getAllPeriode();
        assertEquals(1, result.size());
        assertEquals(3L, result.get(0).getJumlahAnggotaPenerima());
    }

    @Test
    void testCreatePeriode_ValidationBranches() {
        // tahun null
        CreatePeriodeTutupBukuRequest req = new CreatePeriodeTutupBukuRequest();
        assertThrows(BadRequestException.class, () -> tutupBukuService.createPeriode(req));

        // tahun >= currentYear
        req.setTahun(LocalDate.now().getYear());
        assertThrows(BadRequestException.class, () -> tutupBukuService.createPeriode(req));

        // duplicate tahun
        req.setTahun(pastYear);
        when(periodeTutupBukuRepository.findByTahun(pastYear)).thenReturn(Optional.of(periodeDraf));
        assertThrows(ConflictException.class, () -> tutupBukuService.createPeriode(req));

        when(periodeTutupBukuRepository.findByTahun(pastYear)).thenReturn(Optional.empty());

        // totalSHU null & <= 0
        req.setTotalSHU(null);
        assertThrows(BadRequestException.class, () -> tutupBukuService.createPeriode(req));
        req.setTotalSHU(0L);
        assertThrows(BadRequestException.class, () -> tutupBukuService.createPeriode(req));

        // persen null
        req.setTotalSHU(1_000_000L);
        req.setPersenJasaModal(null);
        req.setPersenJasaUsaha(50);
        assertThrows(BadRequestException.class, () -> tutupBukuService.createPeriode(req));
        req.setPersenJasaModal(50);
        req.setPersenJasaUsaha(null);
        assertThrows(BadRequestException.class, () -> tutupBukuService.createPeriode(req));

        // persen out of range / sum != 100
        req.setPersenJasaModal(-1);
        req.setPersenJasaUsaha(101);
        assertThrows(BadRequestException.class, () -> tutupBukuService.createPeriode(req));

        req.setPersenJasaModal(101);
        req.setPersenJasaUsaha(-1);
        assertThrows(BadRequestException.class, () -> tutupBukuService.createPeriode(req));

        req.setPersenJasaModal(50);
        req.setPersenJasaUsaha(-1);
        assertThrows(BadRequestException.class, () -> tutupBukuService.createPeriode(req));

        req.setPersenJasaModal(50);
        req.setPersenJasaUsaha(101);
        assertThrows(BadRequestException.class, () -> tutupBukuService.createPeriode(req));

        req.setPersenJasaModal(40);
        req.setPersenJasaUsaha(50);
        assertThrows(BadRequestException.class, () -> tutupBukuService.createPeriode(req));
    }

    @Test
    void testCreatePeriode_SuccessAndIdGeneration() {
        CreatePeriodeTutupBukuRequest req = new CreatePeriodeTutupBukuRequest();
        req.setTahun(pastYear);
        req.setTotalSHU(5_000_000L);
        req.setPersenJasaModal(40);
        req.setPersenJasaUsaha(60);

        when(periodeTutupBukuRepository.findByTahun(pastYear)).thenReturn(Optional.empty());
        when(periodeTutupBukuRepository.findLatestPeriodeIds()).thenReturn(
                Arrays.asList(null, "OTHER", "TBKbad", "TBK0005", "TBK0002")
        );
        when(periodeTutupBukuRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(alokasiSHURepository.countByPeriode_IdAndTotalSHUGreaterThan(anyString(), eq(0L))).thenReturn(0L);

        PeriodeTutupBukuResponse res = tutupBukuService.createPeriode(req);
        assertEquals("TBK0006", res.getId());
        assertEquals("DRAF", res.getStatus());
    }

    @Test
    void testDeletePeriode_AllBranches() {
        when(periodeTutupBukuRepository.findById("MISSING")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> tutupBukuService.deletePeriode("MISSING"));

        periodeDraf.setStatus("DITETAPKAN");
        when(periodeTutupBukuRepository.findById("TBK0001")).thenReturn(Optional.of(periodeDraf));
        assertThrows(ConflictException.class, () -> tutupBukuService.deletePeriode("TBK0001"));

        periodeDraf.setStatus("DIBAGIKAN");
        assertThrows(ConflictException.class, () -> tutupBukuService.deletePeriode("TBK0001"));

        periodeDraf.setStatus("DRAF");
        tutupBukuService.deletePeriode("TBK0001");
        verify(alokasiSHURepository).deleteByPeriode_Id("TBK0001");
        verify(periodeTutupBukuRepository).delete(periodeDraf);
    }

    @Test
    void testHitungSHU_ErrorAndEmptyEligible() {
        when(periodeTutupBukuRepository.findById("MISSING")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> tutupBukuService.hitungSHU("MISSING"));

        periodeDraf.setStatus("DITETAPKAN");
        when(periodeTutupBukuRepository.findById("TBK0001")).thenReturn(Optional.of(periodeDraf));
        assertThrows(ConflictException.class, () -> tutupBukuService.hitungSHU("TBK0001"));

        periodeDraf.setStatus("DIBAGIKAN");
        assertThrows(ConflictException.class, () -> tutupBukuService.hitungSHU("TBK0001"));

        // Eligible empty: null aktivasi, after cutoff, DITOLAK
        periodeDraf.setStatus("DRAF");
        Anggota aNull = Anggota.builder().id("ANG0001").tanggalAktivasi(null).statusKeanggotaan("AKTIF").build();
        Anggota aFuture = Anggota.builder().id("ANG0002")
                .tanggalAktivasi(LocalDateTime.of(pastYear + 1, 1, 5, 0, 0)).statusKeanggotaan("AKTIF").build();
        Anggota aDitolak = Anggota.builder().id("ANG0003")
                .tanggalAktivasi(LocalDateTime.of(pastYear, 5, 1, 0, 0)).statusKeanggotaan("DITOLAK").build();

        when(anggotaRepository.findAll()).thenReturn(List.of(aNull, aFuture, aDitolak));
        when(periodeTutupBukuRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(alokasiSHURepository.findByPeriode_Id("TBK0001")).thenReturn(Collections.emptyList());

        DetailPeriodeResponse res = tutupBukuService.hitungSHU("TBK0001");
        assertEquals("DIHITUNG", res.getStatus());
        assertEquals(1_000_000L, res.getSisaPembulatan());
    }

    @Test
    void testHitungSHU_WithEligibleAndZeroBranches() {
        Anggota a1 = Anggota.builder().id("ANG0001").nama("Budi").nomorAnggota("A-01")
                .tanggalAktivasi(LocalDateTime.of(pastYear, 1, 10, 0, 0)).statusKeanggotaan("AKTIF").build();
        Anggota a2 = Anggota.builder().id("ANG0002").nama("Siti").nomorAnggota("A-02")
                .tanggalAktivasi(LocalDateTime.of(pastYear, 6, 10, 0, 0)).statusKeanggotaan("AKTIF").build();

        when(periodeTutupBukuRepository.findById("TBK0001")).thenReturn(Optional.of(periodeDraf));
        when(anggotaRepository.findAll()).thenReturn(List.of(a1, a2));
        when(simpananRepository.sumSimpananAktifByAnggotaIdUntilCutoff(eq("ANG0001"), any())).thenReturn(1_000_000L);
        when(penarikanSimpananRepository.sumPenarikanBerhasilByAnggotaIdUntilCutoff(eq("ANG0001"), any())).thenReturn(200_000L);
        when(simpananRepository.sumSimpananAktifByAnggotaIdUntilCutoff(eq("ANG0002"), any())).thenReturn(null);
        when(penarikanSimpananRepository.sumPenarikanBerhasilByAnggotaIdUntilCutoff(eq("ANG0002"), any())).thenReturn(null);
        when(externalClientService.getKontribusiTransaksi(eq(pastYear), anyList()))
                .thenReturn(Map.of("ANG0001", 500_000L, "ANG0002", 0L));
        when(alokasiSHURepository.findLatestAlokasiIds()).thenReturn(
                Arrays.asList(null, "XXX", "SHUbad", "SHU0005", "SHU0002")
        );
        when(periodeTutupBukuRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(alokasiSHURepository.findByPeriode_Id("TBK0001")).thenReturn(Collections.emptyList());

        tutupBukuService.hitungSHU("TBK0001");
        verify(alokasiSHURepository).saveAll(anyList());

        // Case: persenModal = 0, persenUsaha = 100 and grandTotalTransaksi = 0
        periodeDraf.setStatus("DRAF");
        periodeDraf.setPersenJasaModal(0);
        periodeDraf.setPersenJasaUsaha(100);
        when(externalClientService.getKontribusiTransaksi(eq(pastYear), anyList())).thenReturn(Collections.emptyMap());
        tutupBukuService.hitungSHU("TBK0001");

        // Case: grandTotalSimpanan = 0 and persenUsaha = 0
        periodeDraf.setStatus("DRAF");
        periodeDraf.setPersenJasaModal(100);
        periodeDraf.setPersenJasaUsaha(0);
        when(simpananRepository.sumSimpananAktifByAnggotaIdUntilCutoff(eq("ANG0001"), any())).thenReturn(0L);
        when(externalClientService.getKontribusiTransaksi(eq(pastYear), anyList())).thenReturn(Map.of("ANG0001", 100L));
        tutupBukuService.hitungSHU("TBK0001");
    }

    @Test
    void testGetDetailPeriode_SearchSortAndNullFields() {
        when(periodeTutupBukuRepository.findById("MISSING")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> tutupBukuService.getDetailPeriode("MISSING", null, null, null));

        Anggota a1 = Anggota.builder().id("ANG0001").nama("Budi").nomorAnggota("A-01").statusKeanggotaan("AKTIF").build();
        Anggota a2 = Anggota.builder().id("ANG0002").nama(null).nomorAnggota(null).statusKeanggotaan("AKTIF").build();
        Anggota a3 = Anggota.builder().id(null).nama("Citra").nomorAnggota("A-03").statusKeanggotaan("AKTIF").build();

        Simpanan smp = Simpanan.builder().id("SMP0001").build();
        AlokasiSHU al1 = AlokasiSHU.builder().id("SHU0001").periode(periodeDraf).anggota(a1)
                .totalSimpanan(100L).totalTransaksi(200L).shuJasaModal(10L).shuJasaUsaha(20L).totalSHU(30L).simpanan(smp).build();
        AlokasiSHU al2 = AlokasiSHU.builder().id("SHU0002").periode(periodeDraf).anggota(a2)
                .totalSimpanan(50L).totalTransaksi(300L).shuJasaModal(0L).shuJasaUsaha(0L).totalSHU(0L).simpanan(null).build();
        AlokasiSHU al3 = AlokasiSHU.builder().id("SHU0003").periode(periodeDraf).anggota(a3)
                .totalSimpanan(200L).totalTransaksi(100L).shuJasaModal(5L).shuJasaUsaha(5L).totalSHU(10L).simpanan(null).build();

        when(periodeTutupBukuRepository.findById("TBK0001")).thenReturn(Optional.of(periodeDraf));
        when(alokasiSHURepository.findByPeriode_Id("TBK0001")).thenReturn(List.of(al1, al2, al3));

        // Blank search, sort by nama asc
        DetailPeriodeResponse r1 = tutupBukuService.getDetailPeriode("TBK0001", "   ", "nama", "asc");
        assertEquals(3, r1.getAlokasi().size());
        assertEquals(2L, r1.getJumlahPenerima());

        // Search by nama
        assertEquals(1, tutupBukuService.getDetailPeriode("TBK0001", "budi", "simpanan", "desc").getAlokasi().size());
        // Search by nomorAnggota
        assertEquals(1, tutupBukuService.getDetailPeriode("TBK0001", "a-03", "transaksi", "asc").getAlokasi().size());
        // Search by id
        assertEquals(1, tutupBukuService.getDetailPeriode("TBK0001", "ang0002", null, null).getAlokasi().size());
        // Search non-matching
        assertEquals(0, tutupBukuService.getDetailPeriode("TBK0001", "zzzz", null, "desc").getAlokasi().size());

        // Alokasi with null anggota (covers mapToAlokasiResponse null branches)
        AlokasiSHU alNullAnggota = AlokasiSHU.builder().id("SHU0004").periode(periodeDraf).anggota(null)
                .totalSimpanan(0L).totalTransaksi(0L).shuJasaModal(0L).shuJasaUsaha(0L).totalSHU(0L).simpanan(null).build();
        when(alokasiSHURepository.findByPeriode_Id("TBK0001")).thenReturn(List.of(alNullAnggota));
        DetailPeriodeResponse rNull = tutupBukuService.getDetailPeriode("TBK0001", null, null, null);
        assertNull(rNull.getAlokasi().get(0).getAnggotaId());
    }

    @Test
    void testTetapkanSHU_AllBranches() {
        when(periodeTutupBukuRepository.findById("MISSING")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> tutupBukuService.tetapkanSHU("MISSING"));

        when(periodeTutupBukuRepository.findById("TBK0001")).thenReturn(Optional.of(periodeDraf));
        periodeDraf.setStatus("DRAF");
        assertThrows(BadRequestException.class, () -> tutupBukuService.tetapkanSHU("TBK0001"));

        periodeDraf.setStatus("DITETAPKAN");
        assertThrows(ConflictException.class, () -> tutupBukuService.tetapkanSHU("TBK0001"));

        periodeDraf.setStatus("DIBAGIKAN");
        assertThrows(ConflictException.class, () -> tutupBukuService.tetapkanSHU("TBK0001"));

        periodeDraf.setStatus("DIHITUNG");
        when(periodeTutupBukuRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(alokasiSHURepository.countByPeriode_IdAndTotalSHUGreaterThan("TBK0001", 0L)).thenReturn(1L);
        PeriodeTutupBukuResponse res = tutupBukuService.tetapkanSHU("TBK0001");
        assertEquals("DITETAPKAN", res.getStatus());
        assertNotNull(res.getTanggalDitetapkan());
    }

    @Test
    void testBagikanSHU_AllBranches() {
        when(periodeTutupBukuRepository.findById("MISSING")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> tutupBukuService.bagikanSHU("MISSING"));

        when(periodeTutupBukuRepository.findById("TBK0001")).thenReturn(Optional.of(periodeDraf));
        // Already DIBAGIKAN -> idempotent
        periodeDraf.setStatus("DIBAGIKAN");
        assertEquals("DIBAGIKAN", tutupBukuService.bagikanSHU("TBK0001").getStatus());

        // Not DITETAPKAN -> 400
        periodeDraf.setStatus("DIHITUNG");
        assertThrows(BadRequestException.class, () -> tutupBukuService.bagikanSHU("TBK0001"));

        // DITETAPKAN with mixed alokasi
        periodeDraf.setStatus("DITETAPKAN");
        Anggota aktif = Anggota.builder().id("ANG0001").statusKeanggotaan("AKTIF").build();
        Anggota keluar = Anggota.builder().id("ANG0002").statusKeanggotaan("KELUAR").build();
        Simpanan existingSmp = Simpanan.builder().id("SMP0001").build();

        AlokasiSHU alEligible = AlokasiSHU.builder().id("SHU0001").anggota(aktif).totalSHU(100_000L).simpanan(null).build();
        AlokasiSHU alKeluar = AlokasiSHU.builder().id("SHU0002").anggota(keluar).totalSHU(50_000L).simpanan(null).build();
        AlokasiSHU alZero = AlokasiSHU.builder().id("SHU0003").anggota(aktif).totalSHU(0L).simpanan(null).build();
        AlokasiSHU alAlreadyPaid = AlokasiSHU.builder().id("SHU0004").anggota(aktif).totalSHU(50_000L).simpanan(existingSmp).build();
        AlokasiSHU alNullAnggota = AlokasiSHU.builder().id("SHU0005").anggota(null).totalSHU(0L).simpanan(null).build();

        when(alokasiSHURepository.findByPeriode_Id("TBK0001"))
                .thenReturn(List.of(alEligible, alKeluar, alZero, alAlreadyPaid, alNullAnggota));
        when(simpananRepository.findLatestSimpananIds())
                .thenReturn(Arrays.asList(null, "XXX", "SMPbad", "SMP0010", "SMP0002"));
        when(simpananRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(periodeTutupBukuRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PeriodeTutupBukuResponse res = tutupBukuService.bagikanSHU("TBK0001");
        assertEquals("DIBAGIKAN", res.getStatus());
        verify(simpananRepository, times(1)).save(any());
        verify(alokasiSHURepository, times(1)).save(alEligible);
    }

    @Test
    void testGetRiwayatSHUAnggota_AllBranches() {
        when(anggotaRepository.existsById("MISSING")).thenReturn(false);
        assertThrows(ResourceNotFoundException.class, () -> tutupBukuService.getRiwayatSHUAnggota("MISSING"));

        when(anggotaRepository.existsById("ANG0001")).thenReturn(true);
        Simpanan smp = Simpanan.builder().id("SMP0099").build();
        AlokasiSHU a1 = AlokasiSHU.builder().id("SHU0001").periode(periodeDraf).totalSimpanan(100L)
                .totalTransaksi(200L).shuJasaModal(10L).shuJasaUsaha(20L).totalSHU(30L).simpanan(smp).build();
        AlokasiSHU a2 = AlokasiSHU.builder().id("SHU0002").periode(periodeDraf).totalSimpanan(100L)
                .totalTransaksi(200L).shuJasaModal(10L).shuJasaUsaha(20L).totalSHU(30L).simpanan(null).build();
        when(alokasiSHURepository.findByAnggotaIdAndPeriodeStatusIn(eq("ANG0001"), anyList()))
                .thenReturn(List.of(a1, a2));

        List<RiwayatSHUAnggotaResponse> res = tutupBukuService.getRiwayatSHUAnggota("ANG0001");
        assertEquals(2, res.size());
        assertEquals("SMP0099", res.get(0).getSimpananId());
        assertNull(res.get(1).getSimpananId());
    }
}
