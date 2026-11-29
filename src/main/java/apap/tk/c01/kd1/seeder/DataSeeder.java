package apap.tk.c01.kd1.seeder;

import apap.tk.c01.kd1.model.Akun;
import apap.tk.c01.kd1.model.Anggota;
import apap.tk.c01.kd1.model.PemeriksaanKepatuhan;
import apap.tk.c01.kd1.model.RiwayatStatusAnggota;
import apap.tk.c01.kd1.model.Role;
import apap.tk.c01.kd1.model.Simpanan;
import apap.tk.c01.kd1.repository.AkunRepository;
import apap.tk.c01.kd1.repository.AnggotaRepository;
import apap.tk.c01.kd1.repository.PemeriksaanKepatuhanRepository;
import apap.tk.c01.kd1.repository.RiwayatStatusAnggotaRepository;
import apap.tk.c01.kd1.repository.SimpananRepository;
import net.datafaker.Faker;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class DataSeeder implements CommandLineRunner {

    private static final Map<String, String> FIXED_ANGGOTA_NAMES = Map.of(
            "ANG0001", "Ahmad Anggota",
            "ANG0002", "Dewi Anggota",
            "ANG0007", "Rian Anggota Aktif"
    );

    private final AnggotaRepository anggotaRepository;
    private final SimpananRepository simpananRepository;
    private final RiwayatStatusAnggotaRepository riwayatStatusAnggotaRepository;
    private final PemeriksaanKepatuhanRepository pemeriksaanKepatuhanRepository;
    private final AkunRepository akunRepository;
    private final PasswordEncoder passwordEncoder;

    private int anggotaSeq = 1;
    private int simpananSeq = 1;
    private int riwayatSeq = 1;

    public DataSeeder(
            AnggotaRepository anggotaRepository,
            SimpananRepository simpananRepository,
            RiwayatStatusAnggotaRepository riwayatStatusAnggotaRepository,
            PemeriksaanKepatuhanRepository pemeriksaanKepatuhanRepository,
            AkunRepository akunRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.anggotaRepository = anggotaRepository;
        this.simpananRepository = simpananRepository;
        this.riwayatStatusAnggotaRepository = riwayatStatusAnggotaRepository;
        this.pemeriksaanKepatuhanRepository = pemeriksaanKepatuhanRepository;
        this.akunRepository = akunRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (anggotaRepository.count() == 0) {
            seedAnggotaData();
        }

        if (akunRepository.count() == 0) {
            seedAccounts();
        }

        seedHistorical2023AnggotaData();

        syncSeededAnggotaNames();
        syncSeededAssignmentIds();
    }

    private void syncSeededAssignmentIds() {
        akunRepository.findByUsername("kasir1").ifPresent(akun -> {
            if ("GERAI01".equals(akun.getGeraiId())) {
                akun.setGeraiId("GRI0001");
                akunRepository.save(akun);
            }
        });
        akunRepository.findByUsername("gudang1").ifPresent(akun -> {
            if ("GDG01".equals(akun.getGudangId())) {
                akun.setGudangId("GUD0001");
                akunRepository.save(akun);
            }
        });
    }

    private void syncSeededAnggotaNames() {
        FIXED_ANGGOTA_NAMES.forEach((anggotaId, expectedName) ->
                akunRepository.findByAnggotaId(anggotaId).ifPresent(akun -> {
                    if (expectedName.equals(akun.getNama())) {
                        anggotaRepository.findById(anggotaId).ifPresent(anggota -> {
                            if (!expectedName.equals(anggota.getNama())) {
                                anggota.setNama(expectedName);
                                anggotaRepository.save(anggota);
                            }
                        });
                    }
                })
        );
    }

    private void seedAnggotaData() {
        anggotaSeq = 1;
        simpananSeq = 1;
        riwayatSeq = 1;

        Faker faker = new Faker(new Locale("id", "ID"));

        // Seed initial PemeriksaanKepatuhan
        PemeriksaanKepatuhan initialPemeriksaan = pemeriksaanKepatuhanRepository.findById("PKP0001")
                .orElseGet(() -> pemeriksaanKepatuhanRepository.save(PemeriksaanKepatuhan.builder()
                        .id("PKP0001")
                        .waktuEksekusi(LocalDateTime.of(2026, 10, 1, 0, 1, 0))
                        .periodeAwal("2026-07")
                        .periodeAkhir("2026-09")
                        .jumlahDiperiksa(10)
                        .jumlahDinonaktifkan(2)
                        .createdAt(LocalDateTime.of(2026, 10, 1, 0, 1, 0))
                        .updatedAt(LocalDateTime.of(2026, 10, 1, 0, 1, 0))
                        .build()));

        // 1. MENUNGGU_VERIFIKASI (2 anggota)
        for (int i = 0; i < 2; i++) {
            LocalDateTime regDate = LocalDateTime.now().minusDays(faker.number().numberBetween(1, 10));
            Anggota a = createBaseAnggota(faker, "MENUNGGU_VERIFIKASI", regDate, null);
            anggotaRepository.save(a);
            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
        }

        // 2. MENUNGGU_SETORAN_POKOK (2 anggota)
        for (int i = 0; i < 2; i++) {
            LocalDateTime regDate = LocalDateTime.now().minusDays(15);
            LocalDateTime verifDate = regDate.plusDays(2);
            Anggota a = createBaseAnggota(faker, "MENUNGGU_SETORAN_POKOK", regDate, null);
            anggotaRepository.save(a);
            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", verifDate, null, "PENGURUS", null);
        }

        // 3. DITOLAK (2 anggota)
        for (int i = 0; i < 2; i++) {
            LocalDateTime regDate = LocalDateTime.now().minusDays(20);
            LocalDateTime tolakDate = regDate.plusDays(1);
            Anggota a = createBaseAnggota(faker, "DITOLAK", regDate, null);
            anggotaRepository.save(a);
            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_VERIFIKASI", "DITOLAK", tolakDate, "Dokumen KTP buram / tidak sesuai data Disdukcapil", "PENGURUS", null);
        }

        // 4. AKTIF - Patuh Simpanan Wajib Lengkap (3 anggota)
        for (int i = 0; i < 3; i++) {
            LocalDateTime regDate = LocalDateTime.of(2026, 5, 20, 10, 0);
            LocalDateTime aktDate = LocalDateTime.of(2026, 6, 1, 9, 30);
            Anggota a = createBaseAnggota(faker, "AKTIF", regDate, aktDate);
            anggotaRepository.save(a);

            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", regDate.plusDays(2), null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_SETORAN_POKOK", "AKTIF", aktDate, null, "PENGURUS", null);

            // Simpanan Pokok
            createSimpanan(a, "POKOK", 100000L, aktDate.toLocalDate(), null);

            // Simpanan Wajib Lengkap: Juni, Juli, Agustus, September, Oktober 2026
            createSimpanan(a, "WAJIB", 20000L, LocalDate.of(2026, 6, 10), "2026-06");
            createSimpanan(a, "WAJIB", 25000L, LocalDate.of(2026, 7, 5), "2026-07");
            createSimpanan(a, "WAJIB", 25000L, LocalDate.of(2026, 8, 8), "2026-08");
            createSimpanan(a, "WAJIB", 30000L, LocalDate.of(2026, 9, 12), "2026-09");
            createSimpanan(a, "WAJIB", 30000L, LocalDate.of(2026, 10, 5), "2026-10");

            // Simpanan Sukarela
            createSimpanan(a, "SUKARELA", 50000L, LocalDate.of(2026, 9, 20), null);
        }

        // 5. AKTIF - Menunggak Simpanan Wajib (3 anggota) -> untuk demo job kepatuhan
        for (int i = 0; i < 3; i++) {
            LocalDateTime regDate = LocalDateTime.of(2026, 5, 25, 11, 0);
            LocalDateTime aktDate = LocalDateTime.of(2026, 6, 1, 10, 0);
            Anggota a = createBaseAnggota(faker, "AKTIF", regDate, aktDate);
            anggotaRepository.save(a);

            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", regDate.plusDays(2), null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_SETORAN_POKOK", "AKTIF", aktDate, null, "PENGURUS", null);

            // Simpanan Pokok
            createSimpanan(a, "POKOK", 150000L, aktDate.toLocalDate(), null);

            // Hanya bayar Juni & Juli, menunggak Agustus & September 2026
            createSimpanan(a, "WAJIB", 20000L, LocalDate.of(2026, 6, 15), "2026-06");
            createSimpanan(a, "WAJIB", 20000L, LocalDate.of(2026, 7, 10), "2026-07");
        }

        // 6. AKTIF - Baru Aktif Bulan Berjalan (2 anggota) -> tanggal aktivasi setelah awal periode evaluasi
        for (int i = 0; i < 2; i++) {
            LocalDateTime regDate = LocalDateTime.of(2026, 10, 5, 8, 0);
            LocalDateTime aktDate = LocalDateTime.of(2026, 10, 8, 14, 0);
            Anggota a = createBaseAnggota(faker, "AKTIF", regDate, aktDate);
            anggotaRepository.save(a);

            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", regDate.plusDays(1), null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_SETORAN_POKOK", "AKTIF", aktDate, null, "PENGURUS", null);

            createSimpanan(a, "POKOK", 100000L, aktDate.toLocalDate(), null);
            createSimpanan(a, "WAJIB", 20000L, LocalDate.of(2026, 10, 10), "2026-10");
        }

        // 7. DIBEKUKAN (2 anggota)
        for (int i = 0; i < 2; i++) {
            LocalDateTime regDate = LocalDateTime.of(2026, 6, 1, 9, 0);
            LocalDateTime aktDate = LocalDateTime.of(2026, 6, 15, 10, 0);
            LocalDateTime freezeDate = LocalDateTime.of(2026, 9, 15, 14, 0);
            Anggota a = createBaseAnggota(faker, "DIBEKUKAN", regDate, aktDate);
            anggotaRepository.save(a);

            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", regDate.plusDays(3), null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_SETORAN_POKOK", "AKTIF", aktDate, null, "PENGURUS", null);
            createRiwayat(a, "AKTIF", "DIBEKUKAN", freezeDate, "Pemeriksaan berkala atas aktivitas akun yang mencurigakan", "PENGURUS", null);

            createSimpanan(a, "POKOK", 100000L, aktDate.toLocalDate(), null);
            createSimpanan(a, "WAJIB", 20000L, LocalDate.of(2026, 6, 20), "2026-06");
            createSimpanan(a, "WAJIB", 20000L, LocalDate.of(2026, 7, 10), "2026-07");
        }

        // 8. NONAKTIF (2 anggota)
        for (int i = 0; i < 2; i++) {
            LocalDateTime regDate = LocalDateTime.of(2026, 5, 10, 8, 0);
            LocalDateTime aktDate = LocalDateTime.of(2026, 5, 20, 11, 0);
            LocalDateTime nonaktifDate = LocalDateTime.of(2026, 10, 1, 0, 1, 0);
            Anggota a = createBaseAnggota(faker, "NONAKTIF", regDate, aktDate);
            anggotaRepository.save(a);

            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", regDate.plusDays(2), null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_SETORAN_POKOK", "AKTIF", aktDate, null, "PENGURUS", null);
            createRiwayat(a, "AKTIF", "NONAKTIF", nonaktifDate, "Menunggak simpanan wajib periode 2026-07, 2026-08", "SISTEM", initialPemeriksaan);

            createSimpanan(a, "POKOK", 100000L, aktDate.toLocalDate(), null);
            createSimpanan(a, "WAJIB", 20000L, LocalDate.of(2026, 5, 25), "2026-05");
            createSimpanan(a, "WAJIB", 20000L, LocalDate.of(2026, 6, 10), "2026-06");
        }

        // 9. KELUAR (2 anggota)
        for (int i = 0; i < 2; i++) {
            LocalDateTime regDate = LocalDateTime.of(2026, 5, 5, 10, 0);
            LocalDateTime aktDate = LocalDateTime.of(2026, 5, 15, 13, 0);
            LocalDateTime keluarDate = LocalDateTime.of(2026, 9, 30, 15, 0);
            Anggota a = createBaseAnggota(faker, "KELUAR", regDate, aktDate);
            anggotaRepository.save(a);

            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", regDate.plusDays(2), null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_SETORAN_POKOK", "AKTIF", aktDate, null, "PENGURUS", null);
            createRiwayat(a, "AKTIF", "KELUAR", keluarDate, "Permohonan pengunduran diri karena pindah domisili ke luar desa", "PENGURUS", null);

            createSimpanan(a, "POKOK", 100000L, aktDate.toLocalDate(), null);
            createSimpanan(a, "WAJIB", 20000L, LocalDate.of(2026, 6, 5), "2026-06");
        }
    }

    private Anggota createBaseAnggota(Faker faker, String status, LocalDateTime regDate, LocalDateTime aktDate) {
        int seq = anggotaSeq++;
        String id = String.format("ANG%04d", seq);
        String nomorAnggota = String.format("KOP-2026-%04d", seq);
        String nik = String.format("%016d", 3171000000000000L + seq);
        String telepon = "08" + faker.number().digits(10);
        String email = "anggota" + seq + "@example.com";
        String nama = FIXED_ANGGOTA_NAMES.getOrDefault(id, faker.name().fullName());
        String alamat = faker.address().fullAddress();

        return Anggota.builder()
                .id(id)
                .nomorAnggota(nomorAnggota)
                .nama(nama)
                .nik(nik)
                .email(email)
                .telepon(telepon)
                .alamat(alamat)
                .tanggalDaftar(regDate)
                .tanggalAktivasi(aktDate)
                .statusKeanggotaan(status)
                .createdAt(regDate)
                .updatedAt(regDate)
                .build();
    }

    private void createRiwayat(
            Anggota anggota,
            String statusSebelumnya,
            String statusBaru,
            LocalDateTime waktu,
            String alasan,
            String diubahOleh,
            PemeriksaanKepatuhan pemeriksaan
    ) {
        String id = String.format("RST%04d", riwayatSeq++);
        RiwayatStatusAnggota r = RiwayatStatusAnggota.builder()
                .id(id)
                .anggota(anggota)
                .pemeriksaan(pemeriksaan)
                .statusSebelumnya(statusSebelumnya)
                .statusBaru(statusBaru)
                .tanggalPerubahan(waktu)
                .alasan(alasan)
                .diubahOleh(diubahOleh)
                .createdAt(waktu)
                .updatedAt(waktu)
                .build();
        riwayatStatusAnggotaRepository.save(r);
    }

    private void createSimpanan(Anggota anggota, String jenis, Long nominal, LocalDate tanggalSetor, String periode) {
        String id = String.format("SMP%04d", simpananSeq++);
        Simpanan s = Simpanan.builder()
                .id(id)
                .anggota(anggota)
                .jenisSimpanan(jenis)
                .nominal(nominal)
                .tanggalSetor(tanggalSetor)
                .periode(periode)
                .createdAt(tanggalSetor.atStartOfDay())
                .updatedAt(tanggalSetor.atStartOfDay())
                .build();
        simpananRepository.save(s);
    }

    private void seedAccounts() {
        akunRepository.save(Akun.builder()
                .id("AKN0001")
                .username("admin")
                .password(passwordEncoder.encode("admin123"))
                .nama("Administrator SIKopDes")
                .role(Role.ADMIN)
                .isAktif(true)
                .build());

        akunRepository.save(Akun.builder()
                .id("AKN0002")
                .username("pengurus")
                .password(passwordEncoder.encode("pengurus123"))
                .nama("Budi Pengurus")
                .role(Role.PENGURUS)
                .isAktif(true)
                .build());

        akunRepository.save(Akun.builder()
                .id("AKN0003")
                .username("kasir1")
                .password(passwordEncoder.encode("kasir123"))
                .nama("Siti Kasir")
                .role(Role.KASIR)
                .geraiId("GRI0001")
                .isAktif(true)
                .build());

        akunRepository.save(Akun.builder()
                .id("AKN0004")
                .username("gudang1")
                .password(passwordEncoder.encode("gudang123"))
                .nama("Joko Gudang")
                .role(Role.PETUGAS_GUDANG)
                .gudangId("GUD0001")
                .isAktif(true)
                .build());

        akunRepository.save(Akun.builder()
                .id("AKN0005")
                .username("anggota1")
                .password(passwordEncoder.encode("anggota123"))
                .nama(resolveNamaAnggota("ANG0001"))
                .role(Role.ANGGOTA)
                .anggotaId("ANG0001")
                .isAktif(true)
                .build());

        akunRepository.save(Akun.builder()
                .id("AKN0006")
                .username("anggota2")
                .password(passwordEncoder.encode("anggota123"))
                .nama(resolveNamaAnggota("ANG0002"))
                .role(Role.ANGGOTA)
                .anggotaId("ANG0002")
                .isAktif(true)
                .build());

        akunRepository.save(Akun.builder()
                .id("AKN0007")
                .username("anggota3")
                .password(passwordEncoder.encode("anggota123"))
                .nama(resolveNamaAnggota("ANG0007"))
                .role(Role.ANGGOTA)
                .anggotaId("ANG0007")
                .isAktif(true)
                .build());
    }

    private String resolveNamaAnggota(String anggotaId) {
        return anggotaRepository.findById(anggotaId)
                .map(Anggota::getNama)
                .orElseGet(() -> FIXED_ANGGOTA_NAMES.getOrDefault(anggotaId, "Anggota " + anggotaId));
    }

    /**
     * Tambahan data historis anggota & simpanan tahun 2023 (idempoten, tidak mengubah data lama)
     * untuk keperluan pengujian Tutup Buku & SHU tahun buku 2023 ke atas.
     */
    private void seedHistorical2023AnggotaData() {
        simpananSeq = getNextSeqFromIds(simpananRepository.findLatestSimpananIds(), "SMP");
        riwayatSeq = getNextSeqFromIds(riwayatStatusAnggotaRepository.findLatestRiwayatIds(), "RST");

        // 1. ANG0201 - AKTIF sejak Jan 2023
        if (!anggotaRepository.existsById("ANG0201")
                && !anggotaRepository.existsByNik("3171202300000001")
                && !anggotaRepository.existsByEmail("anggota2023.1@example.com")) {
            LocalDateTime regDate = LocalDateTime.of(2023, 1, 10, 9, 0);
            LocalDateTime aktDate = LocalDateTime.of(2023, 1, 15, 10, 0);
            Anggota a1 = anggotaRepository.save(Anggota.builder()
                    .id("ANG0201")
                    .nomorAnggota("KOP-2023-0001")
                    .nama("Hendra Anggota 2023")
                    .nik("3171202300000001")
                    .email("anggota2023.1@example.com")
                    .telepon("081220230001")
                    .alamat("Jl. Koperasi Raya No. 1, Desa Makmur")
                    .tanggalDaftar(regDate)
                    .tanggalAktivasi(aktDate)
                    .statusKeanggotaan("AKTIF")
                    .createdAt(regDate)
                    .updatedAt(aktDate)
                    .build());

            createRiwayat(a1, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a1, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", regDate.plusDays(2), null, "PENGURUS", null);
            createRiwayat(a1, "MENUNGGU_SETORAN_POKOK", "AKTIF", aktDate, null, "PENGURUS", null);

            createSimpanan(a1, "POKOK", 100000L, LocalDate.of(2023, 1, 15), null);
            createSimpanan(a1, "WAJIB", 25000L, LocalDate.of(2023, 2, 10), "2023-02");
            createSimpanan(a1, "WAJIB", 25000L, LocalDate.of(2023, 6, 10), "2023-06");
            createSimpanan(a1, "WAJIB", 25000L, LocalDate.of(2023, 12, 10), "2023-12");
            createSimpanan(a1, "SUKARELA", 200000L, LocalDate.of(2023, 8, 15), null);
        }

        // 2. ANG0202 - AKTIF sejak Mar 2023
        if (!anggotaRepository.existsById("ANG0202")
                && !anggotaRepository.existsByNik("3171202300000002")
                && !anggotaRepository.existsByEmail("anggota2023.2@example.com")) {
            LocalDateTime regDate = LocalDateTime.of(2023, 3, 5, 9, 0);
            LocalDateTime aktDate = LocalDateTime.of(2023, 3, 10, 10, 0);
            Anggota a2 = anggotaRepository.save(Anggota.builder()
                    .id("ANG0202")
                    .nomorAnggota("KOP-2023-0002")
                    .nama("Ratna Anggota 2023")
                    .nik("3171202300000002")
                    .email("anggota2023.2@example.com")
                    .telepon("081220230002")
                    .alamat("Jl. Koperasi Raya No. 2, Desa Makmur")
                    .tanggalDaftar(regDate)
                    .tanggalAktivasi(aktDate)
                    .statusKeanggotaan("AKTIF")
                    .createdAt(regDate)
                    .updatedAt(aktDate)
                    .build());

            createRiwayat(a2, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a2, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", regDate.plusDays(2), null, "PENGURUS", null);
            createRiwayat(a2, "MENUNGGU_SETORAN_POKOK", "AKTIF", aktDate, null, "PENGURUS", null);

            createSimpanan(a2, "POKOK", 150000L, LocalDate.of(2023, 3, 10), null);
            createSimpanan(a2, "WAJIB", 30000L, LocalDate.of(2023, 4, 10), "2023-04");
            createSimpanan(a2, "WAJIB", 30000L, LocalDate.of(2023, 7, 10), "2023-07");
            createSimpanan(a2, "WAJIB", 30000L, LocalDate.of(2023, 11, 10), "2023-11");
            createSimpanan(a2, "SUKARELA", 350000L, LocalDate.of(2023, 10, 20), null);
        }

        // 3. ANG0203 - Aktif Feb 2023 lalu KELUAR Jun 2024 (tetap berhak dihitung SHU 2023, tidak dibuatkan simpanan saat bagikan)
        if (!anggotaRepository.existsById("ANG0203")
                && !anggotaRepository.existsByNik("3171202300000003")
                && !anggotaRepository.existsByEmail("anggota2023.3@example.com")) {
            LocalDateTime regDate = LocalDateTime.of(2023, 2, 1, 9, 0);
            LocalDateTime aktDate = LocalDateTime.of(2023, 2, 5, 11, 0);
            LocalDateTime keluarDate = LocalDateTime.of(2024, 6, 1, 14, 0);
            Anggota a3 = anggotaRepository.save(Anggota.builder()
                    .id("ANG0203")
                    .nomorAnggota("KOP-2023-0003")
                    .nama("Darmawan Ex-Anggota 2023")
                    .nik("3171202300000003")
                    .email("anggota2023.3@example.com")
                    .telepon("081220230003")
                    .alamat("Jl. Koperasi Raya No. 3, Desa Makmur")
                    .tanggalDaftar(regDate)
                    .tanggalAktivasi(aktDate)
                    .statusKeanggotaan("KELUAR")
                    .createdAt(regDate)
                    .updatedAt(keluarDate)
                    .build());

            createRiwayat(a3, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a3, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", regDate.plusDays(2), null, "PENGURUS", null);
            createRiwayat(a3, "MENUNGGU_SETORAN_POKOK", "AKTIF", aktDate, null, "PENGURUS", null);
            createRiwayat(a3, "AKTIF", "KELUAR", keluarDate, "Mengundurkan diri setelah tahun buku 2023", "PENGURUS", null);

            createSimpanan(a3, "POKOK", 100000L, LocalDate.of(2023, 2, 5), null);
            createSimpanan(a3, "WAJIB", 20000L, LocalDate.of(2023, 3, 12), "2023-03");
            createSimpanan(a3, "WAJIB", 20000L, LocalDate.of(2023, 5, 12), "2023-05");
        }
    }

    private int getNextSeqFromIds(List<String> ids, String prefix) {
        int maxId = 0;
        if (ids != null) {
            for (String id : ids) {
                if (id != null && id.startsWith(prefix)) {
                    try {
                        int num = Integer.parseInt(id.substring(prefix.length()));
                        if (num > maxId) {
                            maxId = num;
                        }
                    } catch (NumberFormatException ignored) {}
                }
            }
        }
        return maxId + 1;
    }
}

