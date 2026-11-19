package apap.tk.c01.kd1;

import apap.tk.c01.kd1.config.security.JwtTokenProvider;
import apap.tk.c01.kd1.dto.request.BatalDebitRequest;
import apap.tk.c01.kd1.dto.request.CreatePenarikanRequest;
import apap.tk.c01.kd1.dto.request.DebitSukarelaRequest;
import apap.tk.c01.kd1.model.Akun;
import apap.tk.c01.kd1.model.Anggota;
import apap.tk.c01.kd1.model.PenarikanSimpanan;
import apap.tk.c01.kd1.model.Role;
import apap.tk.c01.kd1.model.Simpanan;
import apap.tk.c01.kd1.repository.AkunRepository;
import apap.tk.c01.kd1.repository.AnggotaRepository;
import apap.tk.c01.kd1.repository.PenarikanSimpananRepository;
import apap.tk.c01.kd1.repository.SimpananRepository;
import apap.tk.c01.kd1.service.ExternalClientService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
public class Tahap3PenarikanTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private AkunRepository akunRepository;

    @Autowired
    private AnggotaRepository anggotaRepository;

    @Autowired
    private SimpananRepository simpananRepository;

    @Autowired
    private PenarikanSimpananRepository penarikanSimpananRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private ExternalClientService externalClientService;

    @Value("${api.internal.key:sikopdes-internal-api-key-c01}")
    private String internalApiKey;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    private String adminToken;
    private String pengurusToken;
    private String anggota1Token;
    private String anggota2Token;

    private Anggota testAnggota1;
    private Anggota testAnggota2;
    private Anggota testAnggotaDitolak;
    private Anggota testAnggotaKeluar;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        penarikanSimpananRepository.deleteAll();
        simpananRepository.deleteAll();
        akunRepository.deleteAll();
        anggotaRepository.deleteAll();

        // 1. Create Anggota 1 (Aktif, has Sukarela 500.000)
        testAnggota1 = Anggota.builder()
                .id("ANG0010")
                .nomorAnggota("AGT-0010")
                .nama("Budi Santoso")
                .nik("3171010000000010")
                .email("budi10@koperasi.id")
                .telepon("081200000010")
                .alamat("Jl. Mawar No. 10")
                .tanggalDaftar(LocalDateTime.of(2025, 1, 10, 8, 0))
                .tanggalAktivasi(LocalDateTime.of(2025, 1, 12, 10, 0))
                .statusKeanggotaan("AKTIF")
                .build();
        testAnggota1 = anggotaRepository.save(testAnggota1);

        // Simpanan Sukarela 500.000 for Anggota 1
        Simpanan s1 = Simpanan.builder()
                .id("SMP0010")
                .anggota(testAnggota1)
                .jenisSimpanan("SUKARELA")
                .nominal(500000L)
                .tanggalSetor(LocalDate.of(2025, 2, 1))
                .periode(null)
                .status("AKTIF")
                .keterangan("Setoran sukarela pertama")
                .build();
        simpananRepository.save(s1);

        // 2. Create Anggota 2 (Aktif, has Sukarela 200.000)
        testAnggota2 = Anggota.builder()
                .id("ANG0020")
                .nomorAnggota("AGT-0020")
                .nama("Siti Aminah")
                .nik("3171010000000020")
                .email("siti20@koperasi.id")
                .telepon("081200000020")
                .alamat("Jl. Melati No. 20")
                .tanggalDaftar(LocalDateTime.of(2025, 1, 15, 8, 0))
                .tanggalAktivasi(LocalDateTime.of(2025, 1, 18, 10, 0))
                .statusKeanggotaan("AKTIF")
                .build();
        testAnggota2 = anggotaRepository.save(testAnggota2);

        Simpanan s2 = Simpanan.builder()
                .id("SMP0020")
                .anggota(testAnggota2)
                .jenisSimpanan("SUKARELA")
                .nominal(200000L)
                .tanggalSetor(LocalDate.of(2025, 2, 5))
                .periode(null)
                .status("AKTIF")
                .keterangan("Setoran sukarela Siti")
                .build();
        simpananRepository.save(s2);

        // 3. Create Anggota Ditolak
        testAnggotaDitolak = Anggota.builder()
                .id("ANG0030")
                .nomorAnggota("AGT-0030")
                .nama("Calon Ditolak")
                .nik("3171010000000030")
                .email("ditolak@koperasi.id")
                .telepon("081200000030")
                .alamat("Jl. Kenanga No. 30")
                .tanggalDaftar(LocalDateTime.of(2025, 3, 1, 8, 0))
                .statusKeanggotaan("DITOLAK")
                .build();
        testAnggotaDitolak = anggotaRepository.save(testAnggotaDitolak);

        // 4. Create Anggota Keluar (has Sukarela 150.000)
        testAnggotaKeluar = Anggota.builder()
                .id("ANG0040")
                .nomorAnggota("AGT-0040")
                .nama("Anggota Keluar")
                .nik("3171010000000040")
                .email("keluar@koperasi.id")
                .telepon("081200000040")
                .alamat("Jl. Cempaka No. 40")
                .tanggalDaftar(LocalDateTime.of(2025, 1, 1, 8, 0))
                .tanggalAktivasi(LocalDateTime.of(2025, 1, 5, 8, 0))
                .statusKeanggotaan("KELUAR")
                .build();
        testAnggotaKeluar = anggotaRepository.save(testAnggotaKeluar);

        Simpanan s4 = Simpanan.builder()
                .id("SMP0040")
                .anggota(testAnggotaKeluar)
                .jenisSimpanan("SUKARELA")
                .nominal(150000L)
                .tanggalSetor(LocalDate.of(2025, 2, 1))
                .status("AKTIF")
                .build();
        simpananRepository.save(s4);

        // Akun
        Akun admin = Akun.builder()
                .id("AKN0001")
                .username("admin")
                .password(passwordEncoder.encode("admin123"))
                .nama("Administrator")
                .role(Role.ADMIN)
                .isAktif(true)
                .build();
        akunRepository.save(admin);
        adminToken = jwtTokenProvider.generateToken(admin);

        Akun pengurus = Akun.builder()
                .id("AKN0002")
                .username("pengurus")
                .password(passwordEncoder.encode("pengurus123"))
                .nama("Pengurus Koperasi")
                .role(Role.PENGURUS)
                .isAktif(true)
                .build();
        akunRepository.save(pengurus);
        pengurusToken = jwtTokenProvider.generateToken(pengurus);

        Akun akunAnggota1 = Akun.builder()
                .id("AKN0010")
                .username("budi10")
                .password(passwordEncoder.encode("budi12345"))
                .nama("Budi Santoso")
                .role(Role.ANGGOTA)
                .anggotaId(testAnggota1.getId())
                .isAktif(true)
                .build();
        akunRepository.save(akunAnggota1);
        anggota1Token = jwtTokenProvider.generateToken(akunAnggota1);

        Akun akunAnggota2 = Akun.builder()
                .id("AKN0020")
                .username("siti20")
                .password(passwordEncoder.encode("siti12345"))
                .nama("Siti Aminah")
                .role(Role.ANGGOTA)
                .anggotaId(testAnggota2.getId())
                .isAktif(true)
                .build();
        akunRepository.save(akunAnggota2);
        anggota2Token = jwtTokenProvider.generateToken(akunAnggota2);
    }

    // ==========================================
    // PBI-BE-KD1-43: GET Saldo Simpanan Sukarela
    // ==========================================
    @Test
    @DisplayName("PBI-BE-KD1-43: Pengurus & Admin dapat melihat saldo sukarela anggota")
    void testGetSaldoSukarelaByPengurus() throws Exception {
        mockMvc.perform(get("/api/anggota/" + testAnggota1.getId() + "/saldo-sukarela")
                        .header("Authorization", "Bearer " + pengurusToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.totalSukarela").value(500000))
                .andExpect(jsonPath("$.data.totalPenarikan").value(0))
                .andExpect(jsonPath("$.data.saldo").value(500000));
    }

    @Test
    @DisplayName("PBI-BE-KD1-43: Anggota dapat melihat saldo sukarela miliknya sendiri")
    void testGetSaldoSukarelaByOwner() throws Exception {
        mockMvc.perform(get("/api/anggota/" + testAnggota1.getId() + "/saldo-sukarela")
                        .header("Authorization", "Bearer " + anggota1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.saldo").value(500000));
    }

    @Test
    @DisplayName("PBI-BE-KD1-43: Anggota dilarang melihat saldo sukarela anggota lain -> 403")
    void testGetSaldoSukarelaForbiddenForOtherAnggota() throws Exception {
        mockMvc.perform(get("/api/anggota/" + testAnggota2.getId() + "/saldo-sukarela")
                        .header("Authorization", "Bearer " + anggota1Token))
                .andExpect(status().isForbidden());
    }

    // ==========================================
    // PBI-BE-KD1-45: POST Catat Penarikan Manual
    // ==========================================
    @Test
    @DisplayName("PBI-BE-KD1-45: Catat penarikan manual berhasil mengurangi saldo")
    void testCreatePenarikanManualSuccess() throws Exception {
        CreatePenarikanRequest request = CreatePenarikanRequest.builder()
                .anggotaId(testAnggota1.getId())
                .nominal(150000L)
                .tanggal(LocalDateTime.now().minusHours(1))
                .keterangan("Penarikan tunai untuk keperluan darurat")
                .build();

        mockMvc.perform(post("/api/penarikan")
                        .header("Authorization", "Bearer " + pengurusToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.data.id", startsWith("TRK")))
                .andExpect(jsonPath("$.data.nominal").value(150000))
                .andExpect(jsonPath("$.data.sumber").value("MANUAL"))
                .andExpect(jsonPath("$.data.status").value("BERHASIL"));

        // Cek saldo sukarela setelah penarikan
        mockMvc.perform(get("/api/anggota/" + testAnggota1.getId() + "/saldo-sukarela")
                        .header("Authorization", "Bearer " + pengurusToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalPenarikan").value(150000))
                .andExpect(jsonPath("$.data.saldo").value(350000));
    }

    @Test
    @DisplayName("PBI-BE-KD1-45: Penarikan nominal melebihi saldo sukarela -> 409 Conflict")
    void testCreatePenarikanMelebihiSaldo() throws Exception {
        CreatePenarikanRequest request = CreatePenarikanRequest.builder()
                .anggotaId(testAnggota1.getId())
                .nominal(600000L) // Saldo hanya 500.000
                .build();

        mockMvc.perform(post("/api/penarikan")
                        .header("Authorization", "Bearer " + pengurusToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("Saldo simpanan sukarela tidak mencukupi")));
    }

    @Test
    @DisplayName("PBI-BE-KD1-45: Anggota DITOLAK tidak dapat menarik simpanan -> 400 Bad Request")
    void testCreatePenarikanAnggotaDitolak() throws Exception {
        CreatePenarikanRequest request = CreatePenarikanRequest.builder()
                .anggotaId(testAnggotaDitolak.getId())
                .nominal(50000L)
                .build();

        mockMvc.perform(post("/api/penarikan")
                        .header("Authorization", "Bearer " + pengurusToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("DITOLAK")));
    }

    @Test
    @DisplayName("PBI-BE-KD1-45: Anggota KELUAR tetap berhak menarik saldo sukarelanya")
    void testCreatePenarikanAnggotaKeluarSuccess() throws Exception {
        CreatePenarikanRequest request = CreatePenarikanRequest.builder()
                .anggotaId(testAnggotaKeluar.getId())
                .nominal(100000L)
                .build();

        mockMvc.perform(post("/api/penarikan")
                        .header("Authorization", "Bearer " + pengurusToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("BERHASIL"));
    }

    // ==========================================
    // PBI-BE-KD1-44: GET Daftar Penarikan Simpanan
    // ==========================================
    @Test
    @DisplayName("PBI-BE-KD1-44: Pengurus dapat melihat semua penarikan dengan filter")
    void testGetAllPenarikanPengurus() throws Exception {
        // Create 1 penarikan
        PenarikanSimpanan p1 = PenarikanSimpanan.builder()
                .id("TRK0001")
                .anggota(testAnggota1)
                .nominal(100000L)
                .tanggal(LocalDateTime.now().minusDays(1))
                .sumber("MANUAL")
                .status("BERHASIL")
                .build();
        penarikanSimpananRepository.save(p1);

        mockMvc.perform(get("/api/penarikan?sumber=MANUAL")
                        .header("Authorization", "Bearer " + pengurusToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].id").value("TRK0001"));
    }

    @Test
    @DisplayName("PBI-BE-KD1-44: Anggota hanya dapat melihat penarikan miliknya sendiri")
    void testGetAllPenarikanAnggotaIsolation() throws Exception {
        PenarikanSimpanan p1 = PenarikanSimpanan.builder()
                .id("TRK0001")
                .anggota(testAnggota1)
                .nominal(100000L)
                .tanggal(LocalDateTime.now())
                .sumber("MANUAL")
                .status("BERHASIL")
                .build();
        penarikanSimpananRepository.save(p1);

        PenarikanSimpanan p2 = PenarikanSimpanan.builder()
                .id("TRK0002")
                .anggota(testAnggota2)
                .nominal(50000L)
                .tanggal(LocalDateTime.now())
                .sumber("MANUAL")
                .status("BERHASIL")
                .build();
        penarikanSimpananRepository.save(p2);

        // Anggota 1 calling GET /api/penarikan only gets TRK0001
        mockMvc.perform(get("/api/penarikan")
                        .header("Authorization", "Bearer " + anggota1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].id").value("TRK0001"));

        // Anggota 1 trying to filter by other anggotaId -> 403
        mockMvc.perform(get("/api/penarikan?anggotaId=" + testAnggota2.getId())
                        .header("Authorization", "Bearer " + anggota1Token))
                .andExpect(status().isForbidden());
    }

    // ==========================================
    // PBI-BE-KD1-46: [Internal] Saldo Sukarela (I-10)
    // ==========================================
    @Test
    @DisplayName("PBI-BE-KD1-46: Internal Saldo Sukarela dengan X-API-KEY valid -> 200")
    void testInternalGetSaldoSukarela() throws Exception {
        mockMvc.perform(get("/api/internal/anggota/" + testAnggota1.getId() + "/saldo-sukarela")
                        .header("X-API-KEY", internalApiKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.saldo").value(500000));
    }

    @Test
    @DisplayName("PBI-BE-KD1-46: Internal Saldo Sukarela tanpa X-API-KEY -> 401 Unauthorized")
    void testInternalGetSaldoSukarelaUnauthorized() throws Exception {
        mockMvc.perform(get("/api/internal/anggota/" + testAnggota1.getId() + "/saldo-sukarela"))
                .andExpect(status().isUnauthorized());
    }

    // ==========================================
    // PBI-BE-KD1-47: [Internal] Debit Sukarela (I-10)
    // ==========================================
    @Test
    @DisplayName("PBI-BE-KD1-47: Internal Debit Sukarela berhasil & Idempoten")
    void testInternalDebitSukarelaSuccessAndIdempotent() throws Exception {
        DebitSukarelaRequest request = DebitSukarelaRequest.builder()
                .nominal(100000L)
                .referensiId("KD5-INV-0001")
                .keterangan("Pembayaran tagihan obat")
                .build();

        // Panggilan pertama -> 201 Created
        mockMvc.perform(post("/api/internal/anggota/" + testAnggota1.getId() + "/debit-sukarela")
                        .header("X-API-KEY", internalApiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.data.sisaSaldo").value(400000))
                .andExpect(jsonPath("$.data.referensiId").value("KD5-INV-0001"))
                .andExpect(jsonPath("$.data.status").value("BERHASIL"));

        // Panggilan kedua dengan referensiId yang sama -> idempoten, tidak mendebit lagi
        mockMvc.perform(post("/api/internal/anggota/" + testAnggota1.getId() + "/debit-sukarela")
                        .header("X-API-KEY", internalApiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.sisaSaldo").value(400000));
    }

    @Test
    @DisplayName("PBI-BE-KD1-47: Internal Debit Sukarela pada anggota KELUAR -> 409 Conflict")
    void testInternalDebitSukarelaAnggotaKeluar() throws Exception {
        DebitSukarelaRequest request = DebitSukarelaRequest.builder()
                .nominal(50000L)
                .referensiId("KD5-INV-0002")
                .build();

        mockMvc.perform(post("/api/internal/anggota/" + testAnggotaKeluar.getId() + "/debit-sukarela")
                        .header("X-API-KEY", internalApiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("tidak dapat didebit")));
    }

    @Test
    @DisplayName("PBI-BE-KD1-47: Internal Debit Sukarela saldo kurang -> 409 Conflict")
    void testInternalDebitSukarelaSaldoKurang() throws Exception {
        DebitSukarelaRequest request = DebitSukarelaRequest.builder()
                .nominal(999999L)
                .referensiId("KD5-INV-0003")
                .build();

        mockMvc.perform(post("/api/internal/anggota/" + testAnggota1.getId() + "/debit-sukarela")
                        .header("X-API-KEY", internalApiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("tidak mencukupi")));
    }

    // ==========================================
    // PBI-BE-KD1-48: [Internal] Batal Debit Sukarela (I-10 Reversal)
    // ==========================================
    @Test
    @DisplayName("PBI-BE-KD1-48: Internal Reversal Debit mengembalikan saldo & Idempoten")
    void testInternalBatalDebitSuccessAndIdempotent() throws Exception {
        // Debit first
        DebitSukarelaRequest debitReq = DebitSukarelaRequest.builder()
                .nominal(200000L)
                .referensiId("KD5-INV-0099")
                .build();

        String res = mockMvc.perform(post("/api/internal/anggota/" + testAnggota1.getId() + "/debit-sukarela")
                        .header("X-API-KEY", internalApiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(debitReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        String penarikanId = objectMapper.readTree(res).get("data").get("penarikanId").asText();

        // Saldo sekarang: 500.000 - 200.000 = 300.000
        mockMvc.perform(get("/api/internal/anggota/" + testAnggota1.getId() + "/saldo-sukarela")
                        .header("X-API-KEY", internalApiKey))
                .andExpect(jsonPath("$.data.saldo").value(300000));

        // Reversal
        BatalDebitRequest batalReq = BatalDebitRequest.builder()
                .alasan("Pembayaran transaksi tagihan dibatalkan oleh pengguna di KD5")
                .build();

        mockMvc.perform(post("/api/internal/penarikan/" + penarikanId + "/batal")
                        .header("X-API-KEY", internalApiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(batalReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DIBATALKAN"))
                .andExpect(jsonPath("$.data.alasanBatal", containsString("dibatalkan oleh pengguna")));

        // Saldo kembali 500.000!
        mockMvc.perform(get("/api/internal/anggota/" + testAnggota1.getId() + "/saldo-sukarela")
                        .header("X-API-KEY", internalApiKey))
                .andExpect(jsonPath("$.data.saldo").value(500000));

        // Idempoten reversal
        mockMvc.perform(post("/api/internal/penarikan/" + penarikanId + "/batal")
                        .header("X-API-KEY", internalApiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(batalReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DIBATALKAN"));
    }
}
