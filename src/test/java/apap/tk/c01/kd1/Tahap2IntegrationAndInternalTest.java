package apap.tk.c01.kd1;

import apap.tk.c01.kd1.config.security.JwtTokenProvider;
import apap.tk.c01.kd1.dto.request.BatchAnggotaRequest;
import apap.tk.c01.kd1.dto.request.BekukanAnggotaInternalRequest;
import apap.tk.c01.kd1.dto.request.CreateAkunRequest;
import apap.tk.c01.kd1.dto.request.KeluarAnggotaRequest;
import apap.tk.c01.kd1.dto.request.UpdateAkunRequest;
import apap.tk.c01.kd1.dto.request.UpdateStatusAnggotaRequest;
import apap.tk.c01.kd1.dto.response.Kd2RingkasanAnggotaResponse;
import apap.tk.c01.kd1.dto.response.Kd5RingkasanAnggotaResponse;
import apap.tk.c01.kd1.exception.BadRequestException;
import apap.tk.c01.kd1.exception.ServiceUnavailableException;
import apap.tk.c01.kd1.model.Akun;
import apap.tk.c01.kd1.model.Anggota;
import apap.tk.c01.kd1.model.RiwayatStatusAnggota;
import apap.tk.c01.kd1.model.Role;
import apap.tk.c01.kd1.model.Simpanan;
import apap.tk.c01.kd1.repository.AkunRepository;
import apap.tk.c01.kd1.repository.AnggotaRepository;
import apap.tk.c01.kd1.repository.RiwayatStatusAnggotaRepository;
import apap.tk.c01.kd1.repository.SimpananRepository;
import apap.tk.c01.kd1.service.ExternalClientService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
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
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
public class Tahap2IntegrationAndInternalTest {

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
    private RiwayatStatusAnggotaRepository riwayatStatusAnggotaRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private ExternalClientService externalClientService;

    @Value("${api.internal.key:sikopdes-internal-api-key-c01}")
    private String apiKey;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    private String adminToken;
    private String pengurusToken;
    private Anggota testAnggotaAktif;
    private Anggota testAnggotaDibekukan;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();

        Akun admin = akunRepository.findByUsername("admin").orElseGet(() ->
                akunRepository.save(Akun.builder()
                        .id("AKN9901")
                        .username("admin")
                        .password(passwordEncoder.encode("admin123"))
                        .nama("Admin Test")
                        .role(Role.ADMIN)
                        .isAktif(true)
                        .build())
        );

        Akun pengurus = akunRepository.findByUsername("pengurus").orElseGet(() ->
                akunRepository.save(Akun.builder()
                        .id("AKN9902")
                        .username("pengurus")
                        .password(passwordEncoder.encode("pengurus123"))
                        .nama("Pengurus Test")
                        .role(Role.PENGURUS)
                        .isAktif(true)
                        .build())
        );

        adminToken = jwtTokenProvider.generateToken(admin);
        pengurusToken = jwtTokenProvider.generateToken(pengurus);

        // Siapkan anggota untuk pengujian jika belum ada
        testAnggotaAktif = anggotaRepository.findById("ANG0010").orElseGet(() -> {
            LocalDateTime now = LocalDateTime.now();
            return anggotaRepository.save(Anggota.builder()
                    .id("ANG0010")
                    .nomorAnggota("KOP-2026-0010")
                    .nama("Anggota Uji Coba Sepuluh")
                    .nik("3171010101010010")
                    .email("uji10@sikopdes.id")
                    .telepon("081234567890")
                    .alamat("Jl. Uji No. 10")
                    .tanggalDaftar(now)
                    .tanggalAktivasi(now.minusMonths(5))
                    .statusKeanggotaan("AKTIF")
                    .createdAt(now)
                    .updatedAt(now)
                    .build());
        });

        testAnggotaDibekukan = anggotaRepository.findById("ANG0011").orElseGet(() -> {
            LocalDateTime now = LocalDateTime.now();
            return anggotaRepository.save(Anggota.builder()
                    .id("ANG0011")
                    .nomorAnggota("KOP-2026-0011")
                    .nama("Anggota Uji Coba Sebelas")
                    .nik("3171010101010011")
                    .email("uji11@sikopdes.id")
                    .telepon("081234567891")
                    .alamat("Jl. Uji No. 11")
                    .tanggalDaftar(now)
                    .tanggalAktivasi(now.minusMonths(6))
                    .statusKeanggotaan("DIBEKUKAN")
                    .createdAt(now)
                    .updatedAt(now)
                    .build());
        });
    }

    // =========================================================================
    // 1. KEAMANAN ENDPOINT INTERNAL (API KEY - PBI-BE-KD1-29)
    // =========================================================================

    @Test
    @DisplayName("Internal - Ditolak 401 tanpa header X-API-KEY")
    void testInternalEndpoint_WithoutApiKey_ShouldReturn401() throws Exception {
        mockMvc.perform(get("/api/internal/anggota"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));
    }

    @Test
    @DisplayName("Internal - Ditolak 401 jika X-API-KEY salah")
    void testInternalEndpoint_WithInvalidApiKey_ShouldReturn401() throws Exception {
        mockMvc.perform(get("/api/internal/anggota")
                        .header("X-API-KEY", "kunci-palsu-salah"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));
    }

    @Test
    @DisplayName("Internal - Diterima 200 jika X-API-KEY valid tanpa perlu JWT")
    void testInternalEndpoint_WithValidApiKey_ShouldReturn200() throws Exception {
        mockMvc.perform(get("/api/internal/anggota")
                        .header("X-API-KEY", apiKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is(200)))
                .andExpect(jsonPath("$.data", notNullValue()));
    }

    // =========================================================================
    // 2. ENDPOINT INTERNAL ANGGOTA: I-1 (PBI-BE-KD1-31, 32, 33)
    // =========================================================================

    @Test
    @DisplayName("PBI-BE-KD1-31: GET /api/internal/anggota - Filter aktif dan search")
    void testInternalGetAnggota_FilterAndSearch() throws Exception {
        // Query param aktif=true
        mockMvc.perform(get("/api/internal/anggota")
                        .header("X-API-KEY", apiKey)
                        .param("aktif", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].aktif", everyItem(is(true))))
                .andExpect(jsonPath("$.data[*].statusKeanggotaan", everyItem(is("AKTIF"))));

        // Query param aktif=false
        mockMvc.perform(get("/api/internal/anggota")
                        .header("X-API-KEY", apiKey)
                        .param("aktif", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].aktif", everyItem(is(false))));

        // Query search
        mockMvc.perform(get("/api/internal/anggota")
                        .header("X-API-KEY", apiKey)
                        .param("search", testAnggotaAktif.getNomorAnggota()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data[0].nomorAnggota", is(testAnggotaAktif.getNomorAnggota())));
    }

    @Test
    @DisplayName("PBI-BE-KD1-32: GET /api/internal/anggota/{id} - Detail satu anggota")
    void testInternalGetAnggotaById() throws Exception {
        // ID ditemukan
        mockMvc.perform(get("/api/internal/anggota/{id}", testAnggotaAktif.getId())
                        .header("X-API-KEY", apiKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id", is(testAnggotaAktif.getId())))
                .andExpect(jsonPath("$.data.nomorAnggota", is(testAnggotaAktif.getNomorAnggota())))
                .andExpect(jsonPath("$.data.aktif", is(true)));

        // ID tidak ditemukan -> 404
        mockMvc.perform(get("/api/internal/anggota/{id}", "ANG9999")
                        .header("X-API-KEY", apiKey))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.message", containsString("tidak ditemukan")));
    }

    @Test
    @DisplayName("PBI-BE-KD1-33: POST /api/internal/anggota/batch - Ambil banyak anggota sekaligus")
    void testInternalGetAnggotaBatch() throws Exception {
        BatchAnggotaRequest request = BatchAnggotaRequest.builder()
                .ids(List.of(testAnggotaAktif.getId(), testAnggotaDibekukan.getId(), "ANG9999"))
                .build();

        mockMvc.perform(post("/api/internal/anggota/batch")
                        .header("X-API-KEY", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2))) // ANG9999 diabaikan
                .andExpect(jsonPath("$.data[*].id", containsInAnyOrder(testAnggotaAktif.getId(), testAnggotaDibekukan.getId())));
    }

    // =========================================================================
    // 3. ENDPOINT INTERNAL SIMPANAN: I-4 (PBI-BE-KD1-34)
    // =========================================================================

    @Test
    @DisplayName("PBI-BE-KD1-34: GET /api/internal/anggota/{id}/ringkasan-simpanan - Hanya simpanan AKTIF")
    void testInternalGetRingkasanSimpanan() throws Exception {
        // Buat simpanan untuk testAnggotaAktif: POKOK, WAJIB, dan satu BATAL
        LocalDateTime now = LocalDateTime.now();
        simpananRepository.save(Simpanan.builder()
                .id("SMP9901")
                .anggota(testAnggotaAktif)
                .jenisSimpanan("POKOK")
                .nominal(100000L)
                .tanggalSetor(LocalDate.now())
                .status("AKTIF")
                .createdAt(now)
                .updatedAt(now)
                .build());

        simpananRepository.save(Simpanan.builder()
                .id("SMP9902")
                .anggota(testAnggotaAktif)
                .jenisSimpanan("WAJIB")
                .nominal(50000L)
                .periode("2026-05")
                .tanggalSetor(LocalDate.now())
                .status("AKTIF")
                .createdAt(now)
                .updatedAt(now)
                .build());

        simpananRepository.save(Simpanan.builder()
                .id("SMP9903")
                .anggota(testAnggotaAktif)
                .jenisSimpanan("SUKARELA")
                .nominal(300000L)
                .tanggalSetor(LocalDate.now())
                .status("DIBATALKAN") // Simpanan DIBATALKAN tidak boleh dihitung
                .keterangan("Dibatalkan")
                .createdAt(now)
                .updatedAt(now)
                .build());

        mockMvc.perform(get("/api/internal/anggota/{id}/ringkasan-simpanan", testAnggotaAktif.getId())
                        .header("X-API-KEY", apiKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalPokok", greaterThanOrEqualTo(100000)))
                .andExpect(jsonPath("$.data.totalWajib", greaterThanOrEqualTo(50000)))
                .andExpect(jsonPath("$.data.total", greaterThanOrEqualTo(150000)));

        // Non-existent member -> 404
        mockMvc.perform(get("/api/internal/anggota/{id}/ringkasan-simpanan", "ANG9999")
                        .header("X-API-KEY", apiKey))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    // =========================================================================
    // 4. ENDPOINT INTERNAL PEMBEKUAN DARI KD2: I-13 (PBI-BE-KD1-49)
    // =========================================================================

    @Test
    @DisplayName("PBI-BE-KD1-49: POST /api/internal/anggota/{id}/bekukan - Dari KD2 saat angsuran macet")
    void testInternalBekukanAnggota_FromKd2() throws Exception {
        BekukanAnggotaInternalRequest request = BekukanAnggotaInternalRequest.builder()
                .alasan("Angsuran pinjaman macet 90 hari")
                .sumber("KD2")
                .build();

        // 1. Bekukan anggota yang AKTIF
        mockMvc.perform(post("/api/internal/anggota/{id}/bekukan", testAnggotaAktif.getId())
                        .header("X-API-KEY", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.statusKeanggotaan", is("DIBEKUKAN")));

        // Verifikasi I-2: notifyBekukanPlafon terpanggil
        verify(externalClientService, atLeastOnce()).notifyBekukanPlafon(eq(testAnggotaAktif.getId()), anyString());

        // 2. Idempotent: jika dipanggil ulang untuk anggota yang sudah DIBEKUKAN
        mockMvc.perform(post("/api/internal/anggota/{id}/bekukan", testAnggotaAktif.getId())
                        .header("X-API-KEY", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.statusKeanggotaan", is("DIBEKUKAN")));

        // Kembalikan status anggota aktif untuk tes lain
        testAnggotaAktif.setStatusKeanggotaan("AKTIF");
        anggotaRepository.save(testAnggotaAktif);
    }

    // =========================================================================
    // 5. PENYEMPURNAAN KELUAR ANGGOTA: I-3 (PBI-BE-KD1-17)
    // =========================================================================

    @Test
    @DisplayName("PBI-BE-KD1-17: DELETE /api/anggota/{id}/keluar - Gagal 503 jika KD2 atau KD5 down")
    void testKeluarAnggota_ExternalServiceDown_ShouldReturn503() throws Exception {
        when(externalClientService.getKd2RingkasanAnggota(anyString()))
                .thenThrow(new ServiceUnavailableException("Layanan Simpan Pinjam (KD2) tidak dapat dihubungi"));

        KeluarAnggotaRequest request = KeluarAnggotaRequest.builder()
                .alasan("Ingin mengundurkan diri")
                .build();

        mockMvc.perform(delete("/api/anggota/{id}/keluar", testAnggotaAktif.getId())
                        .header("Authorization", "Bearer " + pengurusToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status", is(503)))
                .andExpect(jsonPath("$.message", containsString("tidak dapat dihubungi")));

        // Verifikasi status keanggotaan TIDAK berubah
        Anggota reloaded = anggotaRepository.findById(testAnggotaAktif.getId()).orElseThrow();
        assertEquals("AKTIF", reloaded.getStatusKeanggotaan());
    }

    @Test
    @DisplayName("PBI-BE-KD1-17: DELETE /api/anggota/{id}/keluar - Gagal 409 jika ada pinjaman berjalan di KD2")
    void testKeluarAnggota_HasActiveLoanInKd2_ShouldReturn409() throws Exception {
        when(externalClientService.getKd2RingkasanAnggota(testAnggotaAktif.getId()))
                .thenReturn(Kd2RingkasanAnggotaResponse.builder()
                        .jumlahPinjamanBerjalan(1L)
                        .totalSisaPokok(5000000L)
                        .jumlahPengajuanDiajukan(0L)
                        .build());
        when(externalClientService.getKd5RingkasanAnggota(testAnggotaAktif.getId()))
                .thenReturn(Kd5RingkasanAnggotaResponse.builder()
                        .jumlahTagihanTerbuka(0L)
                        .totalSisaTagihan(0.0)
                        .build());

        KeluarAnggotaRequest request = KeluarAnggotaRequest.builder()
                .alasan("Pindah domisili")
                .build();

        mockMvc.perform(delete("/api/anggota/{id}/keluar", testAnggotaAktif.getId())
                        .header("Authorization", "Bearer " + pengurusToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.message", containsString("pinjaman berjalan di KD2")));

        // Status tidak berubah
        Anggota reloaded = anggotaRepository.findById(testAnggotaAktif.getId()).orElseThrow();
        assertEquals("AKTIF", reloaded.getStatusKeanggotaan());
    }

    @Test
    @DisplayName("PBI-BE-KD1-17: DELETE /api/anggota/{id}/keluar - Gagal 409 jika ada tagihan terbuka di KD5")
    void testKeluarAnggota_HasOpenBillInKd5_ShouldReturn409() throws Exception {
        when(externalClientService.getKd2RingkasanAnggota(testAnggotaAktif.getId()))
                .thenReturn(Kd2RingkasanAnggotaResponse.builder()
                        .jumlahPinjamanBerjalan(0L)
                        .jumlahPengajuanDiajukan(0L)
                        .build());
        when(externalClientService.getKd5RingkasanAnggota(testAnggotaAktif.getId()))
                .thenReturn(Kd5RingkasanAnggotaResponse.builder()
                        .jumlahTagihanTerbuka(2L)
                        .totalSisaTagihan(350000.0)
                        .jumlahTagihanJatuhTempo(1L)
                        .totalKlaimBelumDitagih(0.0)
                        .build());

        KeluarAnggotaRequest request = KeluarAnggotaRequest.builder()
                .alasan("Mengundurkan diri")
                .build();

        mockMvc.perform(delete("/api/anggota/{id}/keluar", testAnggotaAktif.getId())
                        .header("Authorization", "Bearer " + pengurusToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.message", containsString("tagihan terbuka")));

        // Status tidak berubah
        Anggota reloaded = anggotaRepository.findById(testAnggotaAktif.getId()).orElseThrow();
        assertEquals("AKTIF", reloaded.getStatusKeanggotaan());
    }

    @Test
    @DisplayName("PBI-BE-KD1-17: DELETE /api/anggota/{id}/keluar - Sukses jika bebas kewajiban + nonaktifkan akun + panggil tutup plafon")
    void testKeluarAnggota_Success() throws Exception {
        // Buat akun anggota dummy
        Akun userAkun = akunRepository.findByUsername("anggota_keluar_test").orElseGet(() ->
                akunRepository.save(Akun.builder()
                        .id("AKN9915")
                        .username("anggota_keluar_test")
                        .password(passwordEncoder.encode("password123"))
                        .nama("Anggota Keluar")
                        .role(Role.ANGGOTA)
                        .anggotaId(testAnggotaAktif.getId())
                        .isAktif(true)
                        .build())
        );
        userAkun.setIsAktif(true);
        akunRepository.save(userAkun);

        when(externalClientService.getKd2RingkasanAnggota(testAnggotaAktif.getId()))
                .thenReturn(Kd2RingkasanAnggotaResponse.builder()
                        .jumlahPinjamanBerjalan(0L)
                        .jumlahPengajuanDiajukan(0L)
                        .build());
        when(externalClientService.getKd5RingkasanAnggota(testAnggotaAktif.getId()))
                .thenReturn(Kd5RingkasanAnggotaResponse.builder()
                        .jumlahTagihanTerbuka(0L)
                        .totalSisaTagihan(0.0)
                        .jumlahTagihanJatuhTempo(0L)
                        .totalKlaimBelumDitagih(0.0)
                        .build());

        KeluarAnggotaRequest request = KeluarAnggotaRequest.builder()
                .alasan("Telah melunasi seluruh kewajiban dan pindah ke luar negeri")
                .build();

        mockMvc.perform(delete("/api/anggota/{id}/keluar", testAnggotaAktif.getId())
                        .header("Authorization", "Bearer " + pengurusToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.statusKeanggotaan", is("KELUAR")));

        // Verifikasi akun dinonaktifkan
        Akun updatedAkun = akunRepository.findByAnggotaId(testAnggotaAktif.getId()).orElseThrow();
        assertFalse(updatedAkun.getIsAktif());

        // Verifikasi panggil tutup-plafon di KD2 dan KD5
        verify(externalClientService, atLeastOnce()).notifyTutupPlafon(testAnggotaAktif.getId());

        // Kembalikan status
        testAnggotaAktif.setStatusKeanggotaan("AKTIF");
        anggotaRepository.save(testAnggotaAktif);
    }

    // =========================================================================
    // 6. PEMBEKUAN ANGGOTA MANUAL: I-2 (PBI-BE-KD1-16)
    // =========================================================================

    @Test
    @DisplayName("PBI-BE-KD1-16: PUT /api/anggota/{id}/status - Bekukan memicu notifyBekukanPlafon")
    void testUpdateStatusAnggota_Bekukan_TriggersI2() throws Exception {
        UpdateStatusAnggotaRequest request = UpdateStatusAnggotaRequest.builder()
                .statusBaru("DIBEKUKAN")
                .alasan("Indikasi ketidakpatuhan aturan koperasi")
                .build();

        mockMvc.perform(put("/api/anggota/{id}/status", testAnggotaAktif.getId())
                        .header("Authorization", "Bearer " + pengurusToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.statusKeanggotaan", is("DIBEKUKAN")));

        // Verifikasi I-2 dipanggil
        verify(externalClientService, atLeastOnce()).notifyBekukanPlafon(eq(testAnggotaAktif.getId()), eq("Indikasi ketidakpatuhan aturan koperasi"));

        // Aktifkan kembali
        UpdateStatusAnggotaRequest restoreRequest = UpdateStatusAnggotaRequest.builder()
                .statusBaru("AKTIF")
                .alasan("Klarifikasi selesai")
                .build();
        mockMvc.perform(put("/api/anggota/{id}/status", testAnggotaAktif.getId())
                        .header("Authorization", "Bearer " + pengurusToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(restoreRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.statusKeanggotaan", is("AKTIF")));
    }

    // =========================================================================
    // 7. VALIDASI MASTER DATA AKUN KASIR & GUDANG (I-6, I-7 — PBI-BE-KD1-05, 06)
    // =========================================================================

    @Test
    @DisplayName("PBI-BE-KD1-05: POST /api/akun - Role KASIR memvalidasi geraiId ke KD3")
    void testCreateAkunKasir_ValidateGerai() throws Exception {
        doThrow(new BadRequestException("Gerai dengan ID GRI0099 tidak aktif"))
                .when(externalClientService).validateGerai("GRI0099");

        CreateAkunRequest request = CreateAkunRequest.builder()
                .username("kasir_invalid_gerai")
                .password("password123")
                .nama("Kasir Test")
                .role(Role.KASIR)
                .geraiId("GRI0099")
                .build();

        mockMvc.perform(post("/api/akun")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("tidak aktif")));
    }

    @Test
    @DisplayName("PBI-BE-KD1-05: POST /api/akun - Role KASIR gagal 503 jika KD3 down")
    void testCreateAkunKasir_Kd3Down_ShouldReturn503() throws Exception {
        doThrow(new ServiceUnavailableException("Layanan Gerai (KD3) tidak dapat dihubungi saat memvalidasi gerai"))
                .when(externalClientService).validateGerai("GRI0001");

        CreateAkunRequest request = CreateAkunRequest.builder()
                .username("kasir_kd3_down")
                .password("password123")
                .nama("Kasir KD3 Down")
                .role(Role.KASIR)
                .geraiId("GRI0001")
                .build();

        mockMvc.perform(post("/api/akun")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status", is(503)));
    }

    @Test
    @DisplayName("PBI-BE-KD1-05: POST /api/akun - Role PETUGAS_GUDANG memvalidasi gudangId ke KD4")
    void testCreateAkunGudang_ValidateGudang() throws Exception {
        doThrow(new BadRequestException("Gudang dengan ID GUD0099 tidak ditemukan"))
                .when(externalClientService).validateGudang("GUD0099");

        CreateAkunRequest request = CreateAkunRequest.builder()
                .username("gudang_invalid_id")
                .password("password123")
                .nama("Gudang Test")
                .role(Role.PETUGAS_GUDANG)
                .gudangId("GUD0099")
                .build();

        mockMvc.perform(post("/api/akun")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("tidak ditemukan")));
    }

    @Test
    @DisplayName("PBI-BE-KD1-06: PUT /api/akun/{id} - Ditolak mengaktifkan akun jika anggota berstatus KELUAR")
    void testUpdateAkun_ReactivateAnggotaKeluar_ShouldReturn400() throws Exception {
        // Buat anggota berstatus KELUAR
        LocalDateTime now = LocalDateTime.now();
        Anggota anggotaKeluar = anggotaRepository.save(Anggota.builder()
                .id("ANG0088")
                .nomorAnggota("KOP-2026-0088")
                .nama("Anggota Sudah Keluar")
                .nik("3171010101010088")
                .email("keluar88@sikopdes.id")
                .telepon("081234567888")
                .alamat("Jl. Keluar No. 88")
                .tanggalDaftar(now)
                .statusKeanggotaan("KELUAR")
                .createdAt(now)
                .updatedAt(now)
                .build());

        Akun akunKeluar = akunRepository.save(Akun.builder()
                .id("AKN0088")
                .username("user_keluar_88")
                .password(passwordEncoder.encode("password123"))
                .nama("Akun Keluar 88")
                .role(Role.ANGGOTA)
                .anggotaId(anggotaKeluar.getId())
                .isAktif(false)
                .build());

        UpdateAkunRequest request = UpdateAkunRequest.builder()
                .isAktif(true)
                .build();

        mockMvc.perform(put("/api/akun/{id}", akunKeluar.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("tidak dapat diaktifkan kembali")));
    }
}
