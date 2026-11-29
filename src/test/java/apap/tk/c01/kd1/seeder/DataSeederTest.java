package apap.tk.c01.kd1.seeder;

import apap.tk.c01.kd1.model.Akun;
import apap.tk.c01.kd1.model.Anggota;
import apap.tk.c01.kd1.repository.AkunRepository;
import apap.tk.c01.kd1.repository.AnggotaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:seeder_testdb;DB_CLOSE_DELAY=-1;MODE=PostgreSQL")
class DataSeederTest {

    @Autowired
    private AkunRepository akunRepository;

    @Autowired
    private AnggotaRepository anggotaRepository;

    @Autowired
    private DataSeeder dataSeeder;

    @Test
    void seededAnggotaAccountsMatchLinkedAnggotaNames() {
        assertAccountMatchesAnggota("anggota1", "ANG0001", "Ahmad Anggota");
        assertAccountMatchesAnggota("anggota2", "ANG0002", "Dewi Anggota");
        assertAccountMatchesAnggota("anggota3", "ANG0007", "Rian Anggota Aktif");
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
