package apap.tk.c01.kd1.seeder;

import apap.tk.c01.kd1.model.Akun;
import apap.tk.c01.kd1.model.Anggota;
import apap.tk.c01.kd1.model.PemeriksaanKepatuhan;
import apap.tk.c01.kd1.repository.AkunRepository;
import apap.tk.c01.kd1.repository.AnggotaRepository;
import apap.tk.c01.kd1.repository.PemeriksaanKepatuhanRepository;
import apap.tk.c01.kd1.repository.PenarikanSimpananRepository;
import apap.tk.c01.kd1.service.ExternalClientService;
import apap.tk.c01.kd1.service.KepatuhanService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:seeder_testdb;DB_CLOSE_DELAY=-1;MODE=PostgreSQL")
class DataSeederTest {

    @Autowired
    private AkunRepository akunRepository;

    @Autowired
    private AnggotaRepository anggotaRepository;

    @Autowired
    private PemeriksaanKepatuhanRepository pemeriksaanKepatuhanRepository;

    @Autowired
    private PenarikanSimpananRepository penarikanSimpananRepository;

    @Autowired
    private KepatuhanService kepatuhanService;

    @Autowired
    private DataSeeder dataSeeder;

    @MockitoBean
    private ExternalClientService externalClientService;

    @Test
    void seededAnggotaAccountsMatchLinkedAnggotaNames() {
        assertAccountMatchesAnggota("anggota1", "ANG0001", "Ahmad Anggota");
        assertAccountMatchesAnggota("anggota2", "ANG0002", "Dewi Anggota");
        assertAccountMatchesAnggota("anggota3", "ANG0007", "Rian Anggota Aktif");
        assertAccountMatchesAnggota("anggota4", "ANG0008", "Siti Rahmawati");
        assertAccountMatchesAnggota("anggota10", "ANG0023", "Dimas Nugroho");
    }

    @Test
    void seedsRichDataAndCompliantMembersSurviveComplianceJob() {
        assertTrue(anggotaRepository.count() >= 55, "Minimal 55 anggota harus tersedia dari seeder");
        assertTrue(akunRepository.count() >= 15, "Minimal 15 akun harus tersedia dari seeder");
        assertTrue(penarikanSimpananRepository.count() >= 12, "Minimal 12 penarikan simpanan harus tersedia");
        assertTrue(pemeriksaanKepatuhanRepository.count() >= 3, "Minimal 3 riwayat pemeriksaan kepatuhan harus tersedia");

        PemeriksaanKepatuhan hasil = kepatuhanService.executeComplianceJob();
        assertEquals(3, hasil.getJumlahDinonaktifkan(), "Hanya 3 anggota menunggak (ANG0041-ANG0043) yang boleh dinonaktifkan");

        // Seluruh anggota utama & historis patuh harus tetap AKTIF setelah job berjalan
        List<String> mustStayAktif = List.of(
                "ANG0007", "ANG0008", "ANG0009", "ANG0010", "ANG0011", "ANG0012", "ANG0013", "ANG0014",
                "ANG0021", "ANG0025", "ANG0035", "ANG0036", "ANG0040",
                "ANG0201", "ANG0202", "ANG0204", "ANG0205"
        );
        for (String id : mustStayAktif) {
            Anggota a = anggotaRepository.findById(id).orElseThrow();
            assertEquals("AKTIF", a.getStatusKeanggotaan(), "Anggota " + id + " seharusnya tetap AKTIF setelah job kepatuhan");
        }

        // Kelompok menunggak memang berubah menjadi NONAKTIF
        for (String id : List.of("ANG0041", "ANG0042", "ANG0043")) {
            Anggota a = anggotaRepository.findById(id).orElseThrow();
            assertEquals("NONAKTIF", a.getStatusKeanggotaan(), "Anggota menunggak " + id + " harus berubah menjadi NONAKTIF");
        }
    }

    @Test
    void syncsLegacyMismatchedSeededAnggotaNamesOnExistingDatabase() {
        Anggota ang0007 = anggotaRepository.findById("ANG0007").orElseThrow();
        ang0007.setNama("Nama Lama Faker");
        anggotaRepository.save(ang0007);

        dataSeeder.run();

        Anggota synced = anggotaRepository.findById("ANG0007").orElseThrow();
        assertEquals("Rian Anggota Aktif", synced.getNama());
    }

    @Test
    void seededKasirAndGudangAccountsUseContractIds() {
        Akun kasir = akunRepository.findByUsername("kasir1").orElse(null);
        Akun gudang = akunRepository.findByUsername("gudang1").orElse(null);

        assertNotNull(kasir, "Akun kasir1 harus tersedia dari seeder");
        assertNotNull(gudang, "Akun gudang1 harus tersedia dari seeder");
        assertEquals("GRI0001", kasir.getGeraiId());
        assertEquals("GUD0001", gudang.getGudangId());
    }

    @Test
    void syncsLegacySeededGeraiAndGudangIdsOnExistingDatabase() {
        Akun kasir = akunRepository.findByUsername("kasir1").orElseThrow();
        kasir.setGeraiId("GERAI01");
        akunRepository.save(kasir);

        Akun gudang = akunRepository.findByUsername("gudang1").orElseThrow();
        gudang.setGudangId("GDG01");
        akunRepository.save(gudang);

        dataSeeder.run();

        assertEquals("GRI0001", akunRepository.findByUsername("kasir1").orElseThrow().getGeraiId());
        assertEquals("GUD0001", akunRepository.findByUsername("gudang1").orElseThrow().getGudangId());
    }

    private void assertAccountMatchesAnggota(String username, String anggotaId, String expectedName) {
        Akun akun = akunRepository.findByUsername(username).orElse(null);
        Anggota anggota = anggotaRepository.findById(anggotaId).orElse(null);

        assertNotNull(akun, "Akun " + username + " harus tersedia dari seeder");
        assertNotNull(anggota, "Anggota " + anggotaId + " harus tersedia dari seeder");
        assertEquals(anggotaId, akun.getAnggotaId());
        assertEquals(expectedName, anggota.getNama());
        assertEquals(anggota.getNama(), akun.getNama());
    }
}
