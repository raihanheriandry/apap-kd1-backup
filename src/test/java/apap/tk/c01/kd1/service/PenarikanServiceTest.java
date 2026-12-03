package apap.tk.c01.kd1.service;

import apap.tk.c01.kd1.dto.request.BatalDebitRequest;
import apap.tk.c01.kd1.dto.request.CreatePenarikanRequest;
import apap.tk.c01.kd1.dto.request.DebitSukarelaRequest;
import apap.tk.c01.kd1.dto.response.DebitSukarelaResponse;
import apap.tk.c01.kd1.dto.response.PenarikanResponse;
import apap.tk.c01.kd1.dto.response.SaldoSukarelaResponse;
import apap.tk.c01.kd1.exception.BadRequestException;
import apap.tk.c01.kd1.exception.ConflictException;
import apap.tk.c01.kd1.exception.ResourceNotFoundException;
import apap.tk.c01.kd1.model.Anggota;
import apap.tk.c01.kd1.model.PenarikanSimpanan;
import apap.tk.c01.kd1.repository.AnggotaRepository;
import apap.tk.c01.kd1.repository.PenarikanSimpananRepository;
import apap.tk.c01.kd1.repository.SimpananRepository;
import apap.tk.c01.kd1.service.impl.PenarikanServiceImpl;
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
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class PenarikanServiceTest {

    @Mock
    private PenarikanSimpananRepository penarikanSimpananRepository;

    @Mock
    private SimpananRepository simpananRepository;

    @Mock
    private AnggotaRepository anggotaRepository;

    @InjectMocks
    private PenarikanServiceImpl penarikanService;

    private Anggota anggota;
    private PenarikanSimpanan penarikan;

    @BeforeEach
    void setUp() {
        anggota = Anggota.builder()
                .id("ANG0001")
                .nomorAnggota("AGT001")
                .nama("Budi Santoso")
                .statusKeanggotaan("AKTIF")
                .build();

        penarikan = PenarikanSimpanan.builder()
                .id("TRK0001")
                .anggota(anggota)
                .nominal(50000L)
                .tanggal(LocalDateTime.now())
                .sumber("LAYANAN")
                .status("BERHASIL")
                .referensiId("REF001")
                .build();
    }

    @Test
    @DisplayName("getSaldoSukarela: Mengembalikan saldo sukarela aktif")
    void testGetSaldoSukarela() {
        when(anggotaRepository.existsById("ANG0001")).thenReturn(true);
        when(simpananRepository.sumSimpananByAnggotaIdAndJenis("ANG0001", "SUKARELA")).thenReturn(200000L);
        when(penarikanSimpananRepository.sumPenarikanBerhasilByAnggotaId("ANG0001")).thenReturn(50000L);

        SaldoSukarelaResponse res = penarikanService.getSaldoSukarela("ANG0001");
        assertNotNull(res);
        assertEquals(200000L, res.getTotalSukarela());
        assertEquals(50000L, res.getTotalPenarikan());
        assertEquals(150000L, res.getSaldo());

        when(anggotaRepository.existsById("ANG9999")).thenReturn(false);
        assertThrows(ResourceNotFoundException.class, () -> penarikanService.getSaldoSukarela("ANG9999"));
    }

    @Test
    @DisplayName("createPenarikanManual: Berhasil jika nominal <= saldo dan anggota tidak DITOLAK")
    void testCreatePenarikanManual_Success() {
        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(anggota));
        when(anggotaRepository.existsById("ANG0001")).thenReturn(true);
        when(simpananRepository.sumSimpananByAnggotaIdAndJenis("ANG0001", "SUKARELA")).thenReturn(200000L);
        when(penarikanSimpananRepository.sumPenarikanBerhasilByAnggotaId("ANG0001")).thenReturn(50000L);
        when(penarikanSimpananRepository.findLatestPenarikanIds()).thenReturn(List.of("TRK0005"));
        when(penarikanSimpananRepository.save(any(PenarikanSimpanan.class))).thenAnswer(i -> i.getArgument(0));

        CreatePenarikanRequest req = new CreatePenarikanRequest();
        req.setAnggotaId("ANG0001");
        req.setNominal(50000L);
        req.setTanggal(LocalDateTime.now().minusMinutes(5));
        req.setKeterangan("Penarikan kebutuhan mendesak");

        PenarikanResponse response = penarikanService.createPenarikanManual(req);
        assertNotNull(response);
        assertEquals("TRK0006", response.getId());
        assertEquals("MANUAL", response.getSumber());
        assertEquals("BERHASIL", response.getStatus());
    }

    @Test
    @DisplayName("createPenarikanManual: Ditolak jika nominal melebihi saldo atau anggota DITOLAK")
    void testCreatePenarikanManual_ValidationFails() {
        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(anggota));
        when(anggotaRepository.existsById("ANG0001")).thenReturn(true);
        when(simpananRepository.sumSimpananByAnggotaIdAndJenis("ANG0001", "SUKARELA")).thenReturn(100000L);
        when(penarikanSimpananRepository.sumPenarikanBerhasilByAnggotaId("ANG0001")).thenReturn(80000L);

        // Saldo tersisa 20.000, penarikan 50.000 -> ConflictException
        CreatePenarikanRequest req = new CreatePenarikanRequest();
        req.setAnggotaId("ANG0001");
        req.setNominal(50000L);
        req.setTanggal(LocalDateTime.now().minusMinutes(5));

        assertThrows(ConflictException.class, () -> penarikanService.createPenarikanManual(req));

        // Anggota berstatus DITOLAK
        Anggota ditolak = Anggota.builder().id("ANG0003").statusKeanggotaan("DITOLAK").build();
        when(anggotaRepository.findById("ANG0003")).thenReturn(Optional.of(ditolak));
        when(anggotaRepository.existsById("ANG0003")).thenReturn(true);
        req.setAnggotaId("ANG0003");
        assertThrows(BadRequestException.class, () -> penarikanService.createPenarikanManual(req));
    }

    @Test
    @DisplayName("getAllPenarikan")
    void testGetAllPenarikan() {
        when(penarikanSimpananRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(penarikan));

        List<PenarikanResponse> list = penarikanService.getAllPenarikan(
                "MANUAL", "BERHASIL", LocalDate.now().minusDays(7), LocalDate.now(), "budi", "ANG0001"
        );
        assertEquals(1, list.size());
    }

    @Test
    @DisplayName("debitSukarelaInternal: Idempoten untuk referensiId sama dan potong saldo")
    void testDebitSukarelaInternal() {
        DebitSukarelaRequest req = new DebitSukarelaRequest();
        req.setNominal(30000L);
        req.setReferensiId("TGH001-BAYAR-01");
        req.setKeterangan("Pembayaran tagihan KD5");

        // Idempoten jika referensiId sudah ada
        when(penarikanSimpananRepository.findByReferensiId("TGH001-BAYAR-01")).thenReturn(Optional.of(penarikan));
        when(anggotaRepository.existsById("ANG0001")).thenReturn(true);
        when(simpananRepository.sumSimpananByAnggotaIdAndJenis("ANG0001", "SUKARELA")).thenReturn(200000L);
        when(penarikanSimpananRepository.sumPenarikanBerhasilByAnggotaId("ANG0001")).thenReturn(50000L);

        DebitSukarelaResponse idempoten = penarikanService.debitSukarelaInternal("ANG0001", req);
        assertNotNull(idempoten);
        assertEquals("TRK0001", idempoten.getPenarikanId());

        // Transaksi baru
        when(penarikanSimpananRepository.findByReferensiId("TGH001-BAYAR-02")).thenReturn(Optional.empty());
        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(anggota));
        when(penarikanSimpananRepository.findLatestPenarikanIds()).thenReturn(List.of("TRK0010"));
        when(penarikanSimpananRepository.save(any(PenarikanSimpanan.class))).thenAnswer(i -> i.getArgument(0));

        req.setReferensiId("TGH001-BAYAR-02");
        DebitSukarelaResponse fresh = penarikanService.debitSukarelaInternal("ANG0001", req);
        assertNotNull(fresh);
        assertEquals("TRK0011", fresh.getPenarikanId());
    }

    @Test
    @DisplayName("batalDebitInternal: Reversal pembatalan debit")
    void testBatalDebitInternal() {
        when(penarikanSimpananRepository.findById("TRK0001")).thenReturn(Optional.of(penarikan));
        when(penarikanSimpananRepository.save(any(PenarikanSimpanan.class))).thenAnswer(i -> i.getArgument(0));

        BatalDebitRequest req = new BatalDebitRequest();
        req.setAlasan("Transaksi KD5 dibatalkan");

        PenarikanResponse cancelled = penarikanService.batalDebitInternal("TRK0001", req);
        assertEquals("DIBATALKAN", cancelled.getStatus());
        assertEquals("Transaksi KD5 dibatalkan", cancelled.getAlasanBatal());

        // Idempoten jika sudah dibatalkan
        PenarikanResponse idempotent = penarikanService.batalDebitInternal("TRK0001", req);
        assertEquals("DIBATALKAN", idempotent.getStatus());

        // Reversal ditolak jika bukan LAYANAN
        PenarikanSimpanan manual = PenarikanSimpanan.builder().id("TRK0002").sumber("MANUAL").status("BERHASIL").build();
        when(penarikanSimpananRepository.findById("TRK0002")).thenReturn(Optional.of(manual));
        assertThrows(BadRequestException.class, () -> penarikanService.batalDebitInternal("TRK0002", req));
    }

    @Test
    @DisplayName("debitSukarelaInternal: Validasi gagal untuk status anggota, nominal, dan saldo")
    void testDebitSukarelaInternal_ValidationFails() {
        DebitSukarelaRequest req = new DebitSukarelaRequest();
        req.setNominal(50000L);

        // Anggota KELUAR -> ConflictException
        Anggota keluar = Anggota.builder().id("ANG0002").statusKeanggotaan("KELUAR").build();
        when(anggotaRepository.findById("ANG0002")).thenReturn(Optional.of(keluar));
        assertThrows(ConflictException.class, () -> penarikanService.debitSukarelaInternal("ANG0002", req));

        // Anggota AKTIF tapi nominal <= 0 -> BadRequestException
        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(anggota));
        req.setNominal(0L);
        assertThrows(BadRequestException.class, () -> penarikanService.debitSukarelaInternal("ANG0001", req));

        // Saldo tidak mencukupi -> ConflictException
        req.setNominal(100000L);
        when(anggotaRepository.existsById("ANG0001")).thenReturn(true);
        when(simpananRepository.sumSimpananByAnggotaIdAndJenis("ANG0001", "SUKARELA")).thenReturn(50000L);
        when(penarikanSimpananRepository.sumPenarikanBerhasilByAnggotaId("ANG0001")).thenReturn(20000L);
        assertThrows(ConflictException.class, () -> penarikanService.debitSukarelaInternal("ANG0001", req));
    }

    @Test
    @DisplayName("PenarikanService: Remaining Specification, null, and validation branches")
    @SuppressWarnings({"unchecked", "rawtypes"})
    void testPenarikanRemainingBranches() {
        // Null sums in getSaldoSukarela
        when(anggotaRepository.existsById("ANG0001")).thenReturn(true);
        when(simpananRepository.sumSimpananByAnggotaIdAndJenis("ANG0001", "SUKARELA")).thenReturn(null);
        when(penarikanSimpananRepository.sumPenarikanBerhasilByAnggotaId("ANG0001")).thenReturn(null);
        assertEquals(0L, penarikanService.getSaldoSukarela("ANG0001").getSaldo());

        // Execute Specification lambda for all filter combos + null anggota in mapToResponse
        Root<PenarikanSimpanan> root = mock(Root.class);
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        Path path = mock(Path.class);
        Predicate pred = mock(Predicate.class);

        when(root.get(anyString())).thenReturn(path);
        when(path.get(anyString())).thenReturn(path);
        when(cb.upper(any())).thenReturn(path);
        when(cb.lower(any())).thenReturn(path);
        when(cb.equal(any(), any())).thenReturn(pred);
        when(cb.greaterThanOrEqualTo(any(), any(Comparable.class))).thenReturn(pred);
        when(cb.lessThanOrEqualTo(any(), any(Comparable.class))).thenReturn(pred);
        when(cb.like(any(), anyString())).thenReturn(pred);
        when(cb.or(any(Predicate[].class))).thenReturn(pred);
        when(cb.and(any(Predicate[].class))).thenReturn(pred);

        PenarikanSimpanan noAnggota = PenarikanSimpanan.builder().id("TRK0099").anggota(null).nominal(10L).sumber("MANUAL").status("BERHASIL").build();
        when(penarikanSimpananRepository.findAll(any(Specification.class), any(Sort.class))).thenAnswer(inv -> {
            Specification<PenarikanSimpanan> spec = inv.getArgument(0);
            spec.toPredicate(root, query, cb);
            return List.of(penarikan, noAnggota);
        });

        List<PenarikanResponse> res = penarikanService.getAllPenarikan("MANUAL", "BERHASIL", LocalDate.now().minusDays(1), LocalDate.now(), "budi", "ANG0001");
        assertNull(res.get(1).getAnggotaId());
        penarikanService.getAllPenarikan("ALL", "ALL", null, null, "   ", "   ");
        penarikanService.getAllPenarikan(null, null, null, null, null, null);
        penarikanService.getAllPenarikan("   ", "   ", null, null, null, null);

        // createPenarikanManual: not found, nominal null / <= 0, tanggal null (default), future tanggal, ID generation
        when(anggotaRepository.findById("MISSING")).thenReturn(Optional.empty());
        CreatePenarikanRequest req = new CreatePenarikanRequest();
        req.setAnggotaId("MISSING");
        assertThrows(ResourceNotFoundException.class, () -> penarikanService.createPenarikanManual(req));

        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(anggota));
        req.setAnggotaId("ANG0001");
        req.setNominal(null);
        assertThrows(BadRequestException.class, () -> penarikanService.createPenarikanManual(req));
        req.setNominal(0L);
        assertThrows(BadRequestException.class, () -> penarikanService.createPenarikanManual(req));

        req.setNominal(10000L);
        req.setTanggal(LocalDateTime.now().plusHours(2));
        assertThrows(BadRequestException.class, () -> penarikanService.createPenarikanManual(req));

        // Null tanggal defaults to now + ID gen edge cases
        req.setTanggal(null);
        when(simpananRepository.sumSimpananByAnggotaIdAndJenis("ANG0001", "SUKARELA")).thenReturn(100000L);
        when(penarikanSimpananRepository.sumPenarikanBerhasilByAnggotaId("ANG0001")).thenReturn(0L);
        when(penarikanSimpananRepository.findLatestPenarikanIds()).thenReturn(Arrays.asList(null, "XXX", "TRKbad", "TRK0005", "TRK0002"));
        when(penarikanSimpananRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        assertEquals("TRK0006", penarikanService.createPenarikanManual(req).getId());

        // debitSukarelaInternal: blank referensiId, not found, DITOLAK, null nominal
        DebitSukarelaRequest dreq = new DebitSukarelaRequest();
        dreq.setReferensiId("   ");
        dreq.setNominal(1000L);
        assertThrows(ResourceNotFoundException.class, () -> penarikanService.debitSukarelaInternal("MISSING", dreq));

        Anggota ditolak = Anggota.builder().id("ANG_D").statusKeanggotaan("DITOLAK").build();
        when(anggotaRepository.findById("ANG_D")).thenReturn(Optional.of(ditolak));
        assertThrows(ConflictException.class, () -> penarikanService.debitSukarelaInternal("ANG_D", dreq));

        dreq.setNominal(null);
        assertThrows(BadRequestException.class, () -> penarikanService.debitSukarelaInternal("ANG0001", dreq));

        // batalDebitInternal: not found, null request, null alasan, blank alasan
        when(penarikanSimpananRepository.findById("MISSING")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> penarikanService.batalDebitInternal("MISSING", null));

        PenarikanSimpanan p1 = PenarikanSimpanan.builder().id("TRK0101").anggota(anggota).sumber("LAYANAN").status("BERHASIL").build();
        when(penarikanSimpananRepository.findById("TRK0101")).thenReturn(Optional.of(p1));
        assertEquals("Dibatalkan oleh sistem KD5", penarikanService.batalDebitInternal("TRK0101", null).getAlasanBatal());

        p1.setStatus("BERHASIL");
        assertEquals("Dibatalkan oleh sistem KD5", penarikanService.batalDebitInternal("TRK0101", new BatalDebitRequest()).getAlasanBatal());

        p1.setStatus("BERHASIL");
        BatalDebitRequest blankBatal = new BatalDebitRequest();
        blankBatal.setAlasan("  ");
        assertEquals("Dibatalkan oleh sistem KD5", penarikanService.batalDebitInternal("TRK0101", blankBatal).getAlasanBatal());
    }
}
