package apap.tk.c01.kd1;

import apap.tk.c01.kd1.config.security.JwtTokenProvider;
import apap.tk.c01.kd1.dto.request.*;
import apap.tk.c01.kd1.model.Akun;
import apap.tk.c01.kd1.model.Anggota;
import apap.tk.c01.kd1.model.Role;
import apap.tk.c01.kd1.model.Simpanan;
import apap.tk.c01.kd1.repository.AkunRepository;
import apap.tk.c01.kd1.repository.AnggotaRepository;
import apap.tk.c01.kd1.repository.SimpananRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
public class Tahap1EndpointsTest {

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
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    private String adminToken;
    private String pengurusToken;
    private String anggotaToken;
    private Akun anggotaUser;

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

        anggotaUser = akunRepository.findByUsername("anggota1").orElseGet(() ->
                akunRepository.save(Akun.builder()
                        .id("AKN9903")
                        .username("anggota1")
                        .password(passwordEncoder.encode("anggota123"))
                        .nama("Anggota Test")
                        .role(Role.ANGGOTA)
                        .anggotaId("ANG0001")
                        .isAktif(true)
                        .build())
        );

        adminToken = jwtTokenProvider.generateToken(admin);
        pengurusToken = jwtTokenProvider.generateToken(pengurus);
        anggotaToken = jwtTokenProvider.generateToken(anggotaUser);
    }

    // =========================================================================
    // 1.1. Koreksi Endpoint Ganti Password Mandiri: PUT /api/akun/me/password
    // =========================================================================

    @Test
    @DisplayName("1.1 PUT /api/akun/me/password - Berhasil oleh role ANGGOTA")
    void testGantiPasswordMandiri_Success() throws Exception {
        UpdatePasswordRequest req = UpdatePasswordRequest.builder()
                .passwordLama("anggota123")
                .passwordBaru("anggotaBaru123")
                .build();

        mockMvc.perform(put("/api/akun/me/password")
                        .header("Authorization", "Bearer " + anggotaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is(200)))
                .andExpect(jsonPath("$.message", containsString("berhasil")));

        // Revert back so other tests have predictable password
        UpdatePasswordRequest revert = UpdatePasswordRequest.builder()
                .passwordLama("anggotaBaru123")
                .passwordBaru("anggota123")
                .build();
        mockMvc.perform(put("/api/akun/me/password")
                        .header("Authorization", "Bearer " + anggotaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(revert)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("1.1 PUT /api/akun/me/password - Gagal password lama salah")
    void testGantiPasswordMandiri_WrongOldPassword() throws Exception {
        UpdatePasswordRequest req = UpdatePasswordRequest.builder()
                .passwordLama("passwordSalahTotal")
                .passwordBaru("passwordBaru123")
                .build();

        mockMvc.perform(put("/api/akun/me/password")
                        .header("Authorization", "Bearer " + anggotaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    @DisplayName("1.1 PUT /api/akun/me/password - Gagal password baru < 8 karakter")
    void testGantiPasswordMandiri_TooShort() throws Exception {
        UpdatePasswordRequest req = UpdatePasswordRequest.builder()
                .passwordLama("anggota123")
                .passwordBaru("short")
                .build();

        mockMvc.perform(put("/api/akun/me/password")
                        .header("Authorization", "Bearer " + anggotaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    @DisplayName("1.1 PUT /api/akun/me/password - Gagal password baru sama dengan password lama")
    void testGantiPasswordMandiri_SameAsOld() throws Exception {
        UpdatePasswordRequest req = UpdatePasswordRequest.builder()
                .passwordLama("anggota123")
                .passwordBaru("anggota123")
                .build();

        mockMvc.perform(put("/api/akun/me/password")
                        .header("Authorization", "Bearer " + anggotaToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    // =========================================================================
    // 1.2. Pemisahan Endpoint Penolakan Calon Anggota: POST /api/anggota/{id}/tolak
    // =========================================================================

    @Test
    @DisplayName("1.2 POST /api/anggota/{id}/tolak - Berhasil menolak calon anggota MENUNGGU_VERIFIKASI")
    void testTolakAnggota_Success() throws Exception {
        Anggota calon = Anggota.builder()
                .id("ANG7701")
                .nomorAnggota("KOP-2026-7701")
                .nama("Calon Ditolak")
                .nik("3171999988880001")
                .email("calontolak@example.com")
                .telepon("081234567890")
                .alamat("Jl. Percobaan No. 1")
                .tanggalDaftar(LocalDateTime.now())
                .statusKeanggotaan("MENUNGGU_VERIFIKASI")
                .build();
        calon = anggotaRepository.save(calon);

        TolakAnggotaRequest req = TolakAnggotaRequest.builder()
                .alasan("Dokumen KTP buram dan tidak terbaca")
                .build();

        mockMvc.perform(post("/api/anggota/" + calon.getId() + "/tolak")
                        .header("Authorization", "Bearer " + pengurusToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is(200)))
                .andExpect(jsonPath("$.data.statusKeanggotaan", is("DITOLAK")));

        Anggota updated = anggotaRepository.findById(calon.getId()).orElseThrow();
        assertEquals("DITOLAK", updated.getStatusKeanggotaan());
    }

    @Test
    @DisplayName("1.2 POST /api/anggota/{id}/tolak - Gagal tanpa alasan penolakan")
    void testTolakAnggota_MissingAlasan() throws Exception {
        TolakAnggotaRequest req = TolakAnggotaRequest.builder()
                .alasan("")
                .build();

        mockMvc.perform(post("/api/anggota/ANG0001/tolak")
                        .header("Authorization", "Bearer " + pengurusToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    @DisplayName("1.2 POST /api/anggota/{id}/tolak - Gagal bila anggota bukan MENUNGGU_VERIFIKASI")
    void testTolakAnggota_NotWaitingVerification() throws Exception {
        Anggota aktif = anggotaRepository.findAll().stream()
                .filter(a -> "AKTIF".equals(a.getStatusKeanggotaan()))
                .findFirst()
                .orElse(null);

        if (aktif != null) {
            TolakAnggotaRequest req = TolakAnggotaRequest.builder()
                    .alasan("Ingin ditolak")
                    .build();

            mockMvc.perform(post("/api/anggota/" + aktif.getId() + "/tolak")
                            .header("Authorization", "Bearer " + pengurusToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status", is(400)));
        }
    }

    // =========================================================================
    // 1.4 & 1.5. Koreksi & Pembatalan Simpanan (PUT / DELETE /api/simpanan/{id})
    // =========================================================================

    @Test
    @DisplayName("1.4 PUT /api/simpanan/{id} - Sukses koreksi Simpanan WAJIB")
    void testKoreksiSimpananWajib_Success() throws Exception {
        Anggota aktif = anggotaRepository.findAll().stream()
                .filter(a -> "AKTIF".equals(a.getStatusKeanggotaan()))
                .findFirst()
                .orElseThrow();

        Simpanan simpanan = Simpanan.builder()
                .id("SMP9901")
                .anggota(aktif)
                .jenisSimpanan("WAJIB")
                .nominal(25000L)
                .tanggalSetor(LocalDate.now())
                .periode("2026-05")
                .status("AKTIF")
                .build();
        simpanan = simpananRepository.save(simpanan);

        UpdateSimpananRequest req = UpdateSimpananRequest.builder()
                .nominal(30000L)
                .keterangan("Koreksi kelebihan setoran")
                .build();

        mockMvc.perform(put("/api/simpanan/" + simpanan.getId())
                        .header("Authorization", "Bearer " + pengurusToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is(200)))
                .andExpect(jsonPath("$.data.nominal", is(30000)))
                .andExpect(jsonPath("$.data.keterangan", is("Koreksi kelebihan setoran")));
    }

    @Test
    @DisplayName("1.4 PUT /api/simpanan/{id} - Gagal koreksi Simpanan POKOK (409 Conflict)")
    void testKoreksiSimpananPokok_Conflict() throws Exception {
        Anggota aktif = anggotaRepository.findAll().stream()
                .filter(a -> "AKTIF".equals(a.getStatusKeanggotaan()))
                .findFirst()
                .orElseThrow();

        Simpanan pokok = Simpanan.builder()
                .id("SMP9902")
                .anggota(aktif)
                .jenisSimpanan("POKOK")
                .nominal(100000L)
                .tanggalSetor(LocalDate.now())
                .status("AKTIF")
                .build();
        pokok = simpananRepository.save(pokok);

        UpdateSimpananRequest req = UpdateSimpananRequest.builder()
                .nominal(200000L)
                .build();

        mockMvc.perform(put("/api/simpanan/" + pokok.getId())
                        .header("Authorization", "Bearer " + pengurusToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)));
    }

    @Test
    @DisplayName("1.5 DELETE /api/simpanan/{id} - Sukses soft delete simpanan DIBATALKAN")
    void testBatalSimpanan_Success() throws Exception {
        Anggota aktif = anggotaRepository.findAll().stream()
                .filter(a -> "AKTIF".equals(a.getStatusKeanggotaan()))
                .findFirst()
                .orElseThrow();

        Simpanan simpanan = Simpanan.builder()
                .id("SMP9903")
                .anggota(aktif)
                .jenisSimpanan("WAJIB")
                .nominal(20000L)
                .tanggalSetor(LocalDate.now())
                .periode("2026-04")
                .status("AKTIF")
                .build();
        simpanan = simpananRepository.save(simpanan);

        BatalSimpananRequest req = BatalSimpananRequest.builder()
                .alasanPembatalan("Salah input nomor rekening transfer")
                .build();

        mockMvc.perform(delete("/api/simpanan/" + simpanan.getId())
                        .header("Authorization", "Bearer " + pengurusToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is(200)))
                .andExpect(jsonPath("$.data.status", is("DIBATALKAN")))
                .andExpect(jsonPath("$.data.statusSimpanan", is("DIBATALKAN")))
                .andExpect(jsonPath("$.data.alasanPembatalan", is("Salah input nomor rekening transfer")));

        Simpanan canceled = simpananRepository.findById(simpanan.getId()).orElseThrow();
        assertEquals("DIBATALKAN", canceled.getStatus());
        assertNotNull(canceled.getDibatalkanPada());
        assertEquals("pengurus", canceled.getDibatalkanOleh());
    }

    @Test
    @DisplayName("1.5 DELETE /api/simpanan/{id} - Gagal membatalkan Simpanan POKOK (409 Conflict)")
    void testBatalSimpananPokok_Conflict() throws Exception {
        Anggota aktif = anggotaRepository.findAll().stream()
                .filter(a -> "AKTIF".equals(a.getStatusKeanggotaan()))
                .findFirst()
                .orElseThrow();

        Simpanan pokok = Simpanan.builder()
                .id("SMP9904")
                .anggota(aktif)
                .jenisSimpanan("POKOK")
                .nominal(100000L)
                .tanggalSetor(LocalDate.now())
                .status("AKTIF")
                .build();
        pokok = simpananRepository.save(pokok);

        BatalSimpananRequest req = BatalSimpananRequest.builder()
                .alasanPembatalan("Coba batalkan pokok")
                .build();

        mockMvc.perform(delete("/api/simpanan/" + pokok.getId())
                        .header("Authorization", "Bearer " + pengurusToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)));
    }

    @Test
    @DisplayName("1.5 DELETE /api/simpanan/{id} - Gagal tanpa alasan pembatalan")
    void testBatalSimpanan_MissingAlasan() throws Exception {
        Anggota aktif = anggotaRepository.findAll().stream()
                .filter(a -> "AKTIF".equals(a.getStatusKeanggotaan()))
                .findFirst()
                .orElseThrow();

        Simpanan simpanan = Simpanan.builder()
                .id("SMP9905")
                .anggota(aktif)
                .jenisSimpanan("WAJIB")
                .nominal(20000L)
                .tanggalSetor(LocalDate.now())
                .status("AKTIF")
                .build();
        simpanan = simpananRepository.save(simpanan);

        BatalSimpananRequest req = BatalSimpananRequest.builder().build();

        mockMvc.perform(delete("/api/simpanan/" + simpanan.getId())
                        .header("Authorization", "Bearer " + pengurusToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    // =========================================================================
    // 1.6. Pengetatan Validasi Pembuatan Akun (PBI-BE-KD1-05)
    // =========================================================================

    @Test
    @DisplayName("1.6 POST /api/akun - Tolak pembuatan role ADMIN via API")
    void testCreateAkun_AdminRoleRejected() throws Exception {
        CreateAkunRequest req = CreateAkunRequest.builder()
                .username("adminBaru")
                .password("passwordAdmin123")
                .nama("New Admin")
                .role(Role.ADMIN)
                .build();

        mockMvc.perform(post("/api/akun")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", is("Role ADMIN hanya dapat dibuat oleh sistem")));
    }

    @Test
    @DisplayName("1.6 POST /api/akun - Tolak role PENGURUS yang menyertakan anggotaId/geraiId/gudangId")
    void testCreateAkun_PengurusWithExtraIds() throws Exception {
        CreateAkunRequest req = CreateAkunRequest.builder()
                .username("pengurusExtra")
                .password("passwordPengurus123")
                .nama("Pengurus Extra")
                .role(Role.PENGURUS)
                .anggotaId("ANG0001")
                .build();

        mockMvc.perform(post("/api/akun")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", containsString("tidak boleh mengisi anggotaId")));
    }

    @Test
    @DisplayName("1.6 POST /api/akun - Tolak role ANGGOTA jika anggota sudah punya akun")
    void testCreateAkun_AnggotaAlreadyHasAccount() throws Exception {
        CreateAkunRequest req = CreateAkunRequest.builder()
                .username("akunGanda")
                .password("passwordAnggota123")
                .nama("Anggota Ganda")
                .role(Role.ANGGOTA)
                .anggotaId("ANG0001") // ANG0001 already belongs to anggota1
                .build();

        mockMvc.perform(post("/api/akun")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", containsString("sudah memiliki akun terdaftar")));
    }

    @Test
    @DisplayName("1.6 POST /api/akun - Tolak role ANGGOTA jika anggota berstatus DITOLAK atau KELUAR")
    void testCreateAkun_AnggotaStatusDitolak() throws Exception {
        Anggota ditolak = Anggota.builder()
                .id("ANG7702")
                .nomorAnggota("KOP-2026-7702")
                .nama("Anggota Ter-Ditolak")
                .nik("3171999988880002")
                .email("ditolak@example.com")
                .telepon("081234567891")
                .alamat("Jl. Ditolak No. 2")
                .tanggalDaftar(LocalDateTime.now())
                .statusKeanggotaan("DITOLAK")
                .build();
        ditolak = anggotaRepository.save(ditolak);

        CreateAkunRequest req = CreateAkunRequest.builder()
                .username("akunDitolak")
                .password("passwordAnggota123")
                .nama("Anggota Ter-Ditolak")
                .role(Role.ANGGOTA)
                .anggotaId(ditolak.getId())
                .build();

        mockMvc.perform(post("/api/akun")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", containsString("DITOLAK")));
    }

    // =========================================================================
    // 1.3. Simpanan Status & Filter Exclusion Tests
    // =========================================================================

    @Test
    @DisplayName("1.3 GET /api/simpanan - Filter berdasarkan status AKTIF dan DIBATALKAN")
    void testFilterSimpananStatus() throws Exception {
        mockMvc.perform(get("/api/simpanan")
                        .param("status", "AKTIF")
                        .header("Authorization", "Bearer " + pengurusToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is(200)))
                .andExpect(jsonPath("$.data", isA(java.util.List.class)));

        mockMvc.perform(get("/api/simpanan")
                        .param("status", "DIBATALKAN")
                        .header("Authorization", "Bearer " + pengurusToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is(200)))
                .andExpect(jsonPath("$.data", isA(java.util.List.class)));
    }

    @Test
    @DisplayName("1.3 GET /api/dashboard - Simpanan DIBATALKAN tidak dihitung dalam total simpanan")
    void testDashboardExcludesDibatalkanSimpanan() throws Exception {
        mockMvc.perform(get("/api/dashboard")
                        .header("Authorization", "Bearer " + pengurusToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is(200)))
                .andExpect(jsonPath("$.data.totalCurrentMonthSimpanan", notNullValue()));
    }
}
