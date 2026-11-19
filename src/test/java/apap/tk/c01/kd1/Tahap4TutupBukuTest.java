package apap.tk.c01.kd1;

import apap.tk.c01.kd1.config.security.JwtTokenProvider;
import apap.tk.c01.kd1.dto.request.CreatePeriodeTutupBukuRequest;
import apap.tk.c01.kd1.exception.ServiceUnavailableException;
import apap.tk.c01.kd1.model.*;
import apap.tk.c01.kd1.repository.*;
import apap.tk.c01.kd1.service.ExternalClientService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
public class Tahap4TutupBukuTest {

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
    private PeriodeTutupBukuRepository periodeTutupBukuRepository;

    @Autowired
    private AlokasiSHURepository alokasiSHURepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private ExternalClientService externalClientService;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    private String adminToken;
    private String pengurusToken;
    private String anggota1Token;
    private String anggota2Token;

    private Anggota testAnggota1;
    private Anggota testAnggota2;
    private Anggota testAnggotaKeluar;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        alokasiSHURepository.deleteAll();
        periodeTutupBukuRepository.deleteAll();
        penarikanSimpananRepository.deleteAll();
        simpananRepository.deleteAll();
        akunRepository.deleteAll();
        anggotaRepository.deleteAll();

        // Anggota 1: Aktif tahun 2024
        testAnggota1 = Anggota.builder()
                .id("ANG0100")
                .nomorAnggota("AGT-0100")
                .nama("Ahmad Dahlan")
                .nik("3171010000000100")
                .email("ahmad100@koperasi.id")
                .telepon("081200000100")
                .alamat("Jl. Sudirman 100")
                .tanggalDaftar(LocalDateTime.of(2024, 1, 1, 8, 0))
                .tanggalAktivasi(LocalDateTime.of(2024, 1, 5, 8, 0))
                .statusKeanggotaan("AKTIF")
                .build();
        testAnggota1 = anggotaRepository.save(testAnggota1);

        // Simpanan Anggota 1 di tahun 2024: 600.000
        Simpanan s1 = Simpanan.builder()
                .id("SMP0100")
                .anggota(testAnggota1)
                .jenisSimpanan("POKOK")
                .nominal(600000L)
                .tanggalSetor(LocalDate.of(2024, 6, 1))
                .status("AKTIF")
                .build();
        simpananRepository.save(s1);

        // Anggota 2: Aktif tahun 2024
        testAnggota2 = Anggota.builder()
                .id("ANG0200")
                .nomorAnggota("AGT-0200")
                .nama("Nurul Hidayah")
                .nik("3171010000000200")
                .email("nurul200@koperasi.id")
                .telepon("081200000200")
                .alamat("Jl. Thamrin 200")
                .tanggalDaftar(LocalDateTime.of(2024, 2, 1, 8, 0))
                .tanggalAktivasi(LocalDateTime.of(2024, 2, 10, 8, 0))
                .statusKeanggotaan("AKTIF")
                .build();
        testAnggota2 = anggotaRepository.save(testAnggota2);

        // Simpanan Anggota 2 di tahun 2024: 400.000
        Simpanan s2 = Simpanan.builder()
                .id("SMP0200")
                .anggota(testAnggota2)
                .jenisSimpanan("WAJIB")
                .nominal(400000L)
                .tanggalSetor(LocalDate.of(2024, 7, 1))
                .periode("2024-07")
                .status("AKTIF")
                .build();
        simpananRepository.save(s2);

        // Anggota Keluar: Aktif tahun 2024, tapi status KELUAR
        testAnggotaKeluar = Anggota.builder()
                .id("ANG0300")
                .nomorAnggota("AGT-0300")
                .nama("Hendra Keluar")
                .nik("3171010000000300")
                .email("hendra300@koperasi.id")
                .telepon("081200000300")
                .alamat("Jl. Gatot Subroto 300")
                .tanggalDaftar(LocalDateTime.of(2024, 3, 1, 8, 0))
                .tanggalAktivasi(LocalDateTime.of(2024, 3, 15, 8, 0))
                .statusKeanggotaan("KELUAR")
                .build();
        testAnggotaKeluar = anggotaRepository.save(testAnggotaKeluar);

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
                .id("AKN0100")
                .username("ahmad100")
                .password(passwordEncoder.encode("ahmad123"))
                .nama("Ahmad Dahlan")
                .role(Role.ANGGOTA)
                .anggotaId(testAnggota1.getId())
                .isAktif(true)
                .build();
        akunRepository.save(akunAnggota1);
        anggota1Token = jwtTokenProvider.generateToken(akunAnggota1);

        Akun akunAnggota2 = Akun.builder()
                .id("AKN0200")
                .username("nurul200")
                .password(passwordEncoder.encode("nurul123"))
                .nama("Nurul Hidayah")
                .role(Role.ANGGOTA)
                .anggotaId(testAnggota2.getId())
                .isAktif(true)
                .build();
        akunRepository.save(akunAnggota2);
        anggota2Token = jwtTokenProvider.generateToken(akunAnggota2);
    }

    // ==========================================
    // PBI-BE-KD1-36: POST Buka Periode Tutup Buku
    // ==========================================
    @Test
    @DisplayName("PBI-BE-KD1-36: Membuka periode tutup buku valid menghasilkan status DRAF")
    void testCreatePeriodeSuccess() throws Exception {
        CreatePeriodeTutupBukuRequest request = CreatePeriodeTutupBukuRequest.builder()
                .tahun(2024)
                .totalSHU(10000000L)
                .persenJasaModal(60)
                .persenJasaUsaha(40)
                .build();

        mockMvc.perform(post("/api/tutup-buku")
                        .header("Authorization", "Bearer " + pengurusToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.data.id", startsWith("TBK")))
                .andExpect(jsonPath("$.data.tahun").value(2024))
                .andExpect(jsonPath("$.data.totalSHU").value(10000000))
                .andExpect(jsonPath("$.data.status").value("DRAF"));
    }

    @Test
    @DisplayName("PBI-BE-KD1-36: Membuka periode tahun berjalan atau masa depan -> 400 Bad Request")
    void testCreatePeriodeTahunBerjalan() throws Exception {
        int currentYear = LocalDate.now().getYear();
        CreatePeriodeTutupBukuRequest request = CreatePeriodeTutupBukuRequest.builder()
                .tahun(currentYear)
                .totalSHU(5000000L)
                .persenJasaModal(50)
                .persenJasaUsaha(50)
                .build();

        mockMvc.perform(post("/api/tutup-buku")
                        .header("Authorization", "Bearer " + pengurusToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("lebih kecil dari tahun berjalan")));
    }

    @Test
    @DisplayName("PBI-BE-KD1-36: Membuka periode dengan persen modal + usaha != 100 -> 400 Bad Request")
    void testCreatePeriodeInvalidPersen() throws Exception {
        CreatePeriodeTutupBukuRequest request = CreatePeriodeTutupBukuRequest.builder()
                .tahun(2023)
                .totalSHU(5000000L)
                .persenJasaModal(50)
                .persenJasaUsaha(40) // total 90 != 100
                .build();

        mockMvc.perform(post("/api/tutup-buku")
                        .header("Authorization", "Bearer " + pengurusToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("harus tepat 100")));
    }

    @Test
    @DisplayName("PBI-BE-KD1-36: Membuka periode tahun yang sudah ada -> 409 Conflict")
    void testCreatePeriodeDuplicateYear() throws Exception {
        PeriodeTutupBuku existing = PeriodeTutupBuku.builder()
                .id("TBK0001")
                .tahun(2024)
                .totalSHU(5000000L)
                .persenJasaModal(50)
                .persenJasaUsaha(50)
                .status("DRAF")
                .build();
        periodeTutupBukuRepository.save(existing);

        CreatePeriodeTutupBukuRequest request = CreatePeriodeTutupBukuRequest.builder()
                .tahun(2024)
                .totalSHU(7000000L)
                .persenJasaModal(50)
                .persenJasaUsaha(50)
                .build();

        mockMvc.perform(post("/api/tutup-buku")
                        .header("Authorization", "Bearer " + pengurusToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("sudah ada")));
    }

    // ==========================================
    // PBI-BE-KD1-35: GET Daftar Periode Tutup Buku
    // ==========================================
    @Test
    @DisplayName("PBI-BE-KD1-35: Daftar periode terurut tahun descending")
    void testGetAllPeriode() throws Exception {
        PeriodeTutupBuku p1 = PeriodeTutupBuku.builder()
                .id("TBK0001").tahun(2023).totalSHU(5000000L).persenJasaModal(50).persenJasaUsaha(50).status("DIBAGIKAN").build();
        PeriodeTutupBuku p2 = PeriodeTutupBuku.builder()
                .id("TBK0002").tahun(2024).totalSHU(8000000L).persenJasaModal(60).persenJasaUsaha(40).status("DRAF").build();
        periodeTutupBukuRepository.saveAll(List.of(p1, p2));

        mockMvc.perform(get("/api/tutup-buku")
                        .header("Authorization", "Bearer " + pengurusToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].tahun").value(2024))
                .andExpect(jsonPath("$.data[1].tahun").value(2023));
    }

    // ==========================================
    // PBI-BE-KD1-37: DELETE Periode Tutup Buku
    // ==========================================
    @Test
    @DisplayName("PBI-BE-KD1-37: Hapus periode status DRAF atau DIHITUNG berhasil")
    void testDeletePeriodeDraf() throws Exception {
        PeriodeTutupBuku p = PeriodeTutupBuku.builder()
                .id("TBK0001").tahun(2024).totalSHU(5000000L).persenJasaModal(50).persenJasaUsaha(50).status("DRAF").build();
        periodeTutupBukuRepository.save(p);

        mockMvc.perform(delete("/api/tutup-buku/TBK0001")
                        .header("Authorization", "Bearer " + pengurusToken))
                .andExpect(status().isOk());

        assertTrue(periodeTutupBukuRepository.findById("TBK0001").isEmpty());
    }

    @Test
    @DisplayName("PBI-BE-KD1-37: Hapus periode status DITETAPKAN / DIBAGIKAN -> 409 Conflict")
    void testDeletePeriodeDitetapkanConflict() throws Exception {
        PeriodeTutupBuku p = PeriodeTutupBuku.builder()
                .id("TBK0001").tahun(2024).totalSHU(5000000L).persenJasaModal(50).persenJasaUsaha(50).status("DITETAPKAN").build();
        periodeTutupBukuRepository.save(p);

        mockMvc.perform(delete("/api/tutup-buku/TBK0001")
                        .header("Authorization", "Bearer " + pengurusToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("tidak dapat dihapus")));
    }

    // ==========================================
    // PBI-BE-KD1-38: POST Hitung SHU (I-9)
    // ==========================================
    @Test
    @DisplayName("PBI-BE-KD1-38: Hitung SHU proporsional & sisa pembulatan")
    void testHitungSHUSuccess() throws Exception {
        PeriodeTutupBuku p = PeriodeTutupBuku.builder()
                .id("TBK0001")
                .tahun(2024)
                .totalSHU(10000000L) // 10 juta
                .persenJasaModal(60) // 6 juta
                .persenJasaUsaha(40) // 4 juta
                .status("DRAF")
                .build();
        periodeTutupBukuRepository.save(p);

        // Mock kontribusi KD2, KD3, KD5
        Map<String, Long> mockKontribusi = new HashMap<>();
        mockKontribusi.put(testAnggota1.getId(), 3000000L); // 3 juta transaksi
        mockKontribusi.put(testAnggota2.getId(), 1000000L); // 1 juta transaksi
        mockKontribusi.put(testAnggotaKeluar.getId(), 0L);

        when(externalClientService.getKontribusiTransaksi(anyInt(), anyList())).thenReturn(mockKontribusi);

        mockMvc.perform(post("/api/tutup-buku/TBK0001/hitung")
                        .header("Authorization", "Bearer " + pengurusToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.status").value("DIHITUNG"))
                .andExpect(jsonPath("$.data.alokasi", hasSize(3)));

        // Total simpanan berhak: Anggota 1 (600k) + Anggota 2 (400k) = 1.000.000
        // Anggota 1 Jasa Modal = 6.000.000 * 600.000 / 1.000.000 = 3.600.000
        // Total transaksi berhak: Anggota 1 (3jt) + Anggota 2 (1jt) = 4.000.000
        // Anggota 1 Jasa Usaha = 4.000.000 * 3jt / 4jt = 3.000.000
        // Total SHU Anggota 1 = 6.600.000
        mockMvc.perform(get("/api/tutup-buku/TBK0001")
                        .header("Authorization", "Bearer " + pengurusToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalSHUDibagikan").value(10000000))
                .andExpect(jsonPath("$.data.sisaPembulatan").value(0));
    }

    @Test
    @DisplayName("PBI-BE-KD1-38: Hitung SHU ketika service eksternal mati -> 503 dan tidak ada alokasi disimpan")
    void testHitungSHUServiceDownReturns503() throws Exception {
        PeriodeTutupBuku p = PeriodeTutupBuku.builder()
                .id("TBK0001")
                .tahun(2024)
                .totalSHU(10000000L)
                .persenJasaModal(50)
                .persenJasaUsaha(50)
                .status("DRAF")
                .build();
        periodeTutupBukuRepository.save(p);

        when(externalClientService.getKontribusiTransaksi(anyInt(), anyList()))
                .thenThrow(new ServiceUnavailableException("Service KD2 tidak dapat dihubungi"));

        mockMvc.perform(post("/api/tutup-buku/TBK0001/hitung")
                        .header("Authorization", "Bearer " + pengurusToken))
                .andExpect(status().isServiceUnavailable());

        // Pastikan tidak ada alokasi yang tersimpan
        assertEquals(0, alokasiSHURepository.count());
    }

    // ==========================================
    // PBI-BE-KD1-40 & 41: Tetapkan & Bagikan SHU
    // ==========================================
    @Test
    @DisplayName("PBI-BE-KD1-40 & 41: Siklus Tetapkan -> Bagikan SHU menerbitkan simpanan sukarela")
    void testTetapkanAndBagikanSHUFlow() throws Exception {
        PeriodeTutupBuku p = PeriodeTutupBuku.builder()
                .id("TBK0001")
                .tahun(2024)
                .totalSHU(10000000L)
                .persenJasaModal(60)
                .persenJasaUsaha(40)
                .status("DRAF")
                .build();
        periodeTutupBukuRepository.save(p);

        Map<String, Long> mockKontribusi = new HashMap<>();
        mockKontribusi.put(testAnggota1.getId(), 2000000L);
        mockKontribusi.put(testAnggota2.getId(), 2000000L);
        when(externalClientService.getKontribusiTransaksi(anyInt(), anyList())).thenReturn(mockKontribusi);

        // 1. Hitung
        mockMvc.perform(post("/api/tutup-buku/TBK0001/hitung")
                        .header("Authorization", "Bearer " + pengurusToken))
                .andExpect(status().isOk());

        // 2. Tetapkan
        mockMvc.perform(put("/api/tutup-buku/TBK0001/tetapkan")
                        .header("Authorization", "Bearer " + pengurusToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DITETAPKAN"))
                .andExpect(jsonPath("$.data.tanggalDitetapkan").isNotEmpty());

        // 3. Bagikan
        mockMvc.perform(post("/api/tutup-buku/TBK0001/bagikan")
                        .header("Authorization", "Bearer " + pengurusToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DIBAGIKAN"));

        // Verifikasi terbitnya Simpanan SUKARELA untuk Anggota 1
        List<Simpanan> sukarelaAnggota1 = simpananRepository.findByAnggota_IdOrderByTanggalSetorDesc(testAnggota1.getId());
        boolean hasSHUSimpanan = sukarelaAnggota1.stream().anyMatch(s -> s.getKeterangan() != null && s.getKeterangan().contains("Pembagian SHU"));
        assertTrue(hasSHUSimpanan, "Simpanan sukarela hasil SHU harus terbentuk");

        // 4. Idempoten: panggil bagikan lagi tidak membuat duplikat
        long countSimpananBefore = simpananRepository.count();
        mockMvc.perform(post("/api/tutup-buku/TBK0001/bagikan")
                        .header("Authorization", "Bearer " + pengurusToken))
                .andExpect(status().isOk());
        assertEquals(countSimpananBefore, simpananRepository.count());

        // PBI-BE-KD1-42: Anggota melihat riwayat SHU miliknya
        mockMvc.perform(get("/api/tutup-buku/anggota/" + testAnggota1.getId())
                        .header("Authorization", "Bearer " + anggota1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].tahun").value(2024))
                .andExpect(jsonPath("$.data[0].simpananId").isNotEmpty());

        // Anggota dilarang melihat riwayat anggota lain -> 403
        mockMvc.perform(get("/api/tutup-buku/anggota/" + testAnggota2.getId())
                        .header("Authorization", "Bearer " + anggota1Token))
                .andExpect(status().isForbidden());
    }
}
