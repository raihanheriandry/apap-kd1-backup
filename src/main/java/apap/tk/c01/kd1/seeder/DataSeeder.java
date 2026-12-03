package apap.tk.c01.kd1.seeder;

import apap.tk.c01.kd1.model.Akun;
import apap.tk.c01.kd1.model.Anggota;
import apap.tk.c01.kd1.model.PemeriksaanKepatuhan;
import apap.tk.c01.kd1.model.PenarikanSimpanan;
import apap.tk.c01.kd1.model.RiwayatStatusAnggota;
import apap.tk.c01.kd1.model.Role;
import apap.tk.c01.kd1.model.Simpanan;
import apap.tk.c01.kd1.repository.AkunRepository;
import apap.tk.c01.kd1.repository.AnggotaRepository;
import apap.tk.c01.kd1.repository.PemeriksaanKepatuhanRepository;
import apap.tk.c01.kd1.repository.PenarikanSimpananRepository;
import apap.tk.c01.kd1.repository.RiwayatStatusAnggotaRepository;
import apap.tk.c01.kd1.repository.SimpananRepository;
import net.datafaker.Faker;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

@Component
public class DataSeeder implements CommandLineRunner {

    private static final Map<String, String> FIXED_ANGGOTA_NAMES = Map.ofEntries(
            Map.entry("ANG0001", "Ahmad Anggota"),
            Map.entry("ANG0002", "Dewi Anggota"),
            Map.entry("ANG0007", "Rian Anggota Aktif"),
            Map.entry("ANG0008", "Siti Rahmawati"),
            Map.entry("ANG0009", "Budi Santoso"),
            Map.entry("ANG0012", "Nadia Kusuma"),
            Map.entry("ANG0013", "Fajar Pratama"),
            Map.entry("ANG0021", "Agus Setiawan"),
            Map.entry("ANG0022", "Putri Wulandari"),
            Map.entry("ANG0023", "Dimas Nugroho")
    );

    private final AnggotaRepository anggotaRepository;
    private final SimpananRepository simpananRepository;
    private final RiwayatStatusAnggotaRepository riwayatStatusAnggotaRepository;
    private final PemeriksaanKepatuhanRepository pemeriksaanKepatuhanRepository;
    private final PenarikanSimpananRepository penarikanSimpananRepository;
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
            PenarikanSimpananRepository penarikanSimpananRepository,
            AkunRepository akunRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.anggotaRepository = anggotaRepository;
        this.simpananRepository = simpananRepository;
        this.riwayatStatusAnggotaRepository = riwayatStatusAnggotaRepository;
        this.pemeriksaanKepatuhanRepository = pemeriksaanKepatuhanRepository;
        this.penarikanSimpananRepository = penarikanSimpananRepository;
        this.akunRepository = akunRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (anggotaRepository.count() == 0) {
            seedAnggotaData();
        }

        seedHistoricalAnggotaData();
        seedAccounts();
        seedPenarikanData();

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

        Faker faker = new Faker(new Locale("id", "ID"), new Random(20261203L));
        YearMonth nowYm = YearMonth.now();
        LocalDateTime now = LocalDateTime.now();

        // Seed 3 riwayat PemeriksaanKepatuhan historis (dinamis mengikuti bulan berjalan)
        PemeriksaanKepatuhan pkp1 = seedPemeriksaan(
                "PKP0001",
                nowYm.minusMonths(2).atDay(1).atTime(0, 1),
                nowYm.minusMonths(5).toString(),
                nowYm.minusMonths(3).toString(),
                24,
                2
        );
        PemeriksaanKepatuhan pkp2 = seedPemeriksaan(
                "PKP0002",
                nowYm.minusMonths(1).atDay(1).atTime(0, 1),
                nowYm.minusMonths(4).toString(),
                nowYm.minusMonths(2).toString(),
                26,
                1
        );
        seedPemeriksaan(
                "PKP0003",
                nowYm.atDay(1).atTime(0, 1),
                nowYm.minusMonths(3).toString(),
                nowYm.minusMonths(1).toString(),
                28,
                0
        );

        // =====================================================================
        // ANG0001 - ANG0020 (Kontrak dasar + 8 anggota aktif utama PATUH)
        // =====================================================================

        // 1. ANG0001 - ANG0002: MENUNGGU_VERIFIKASI (2 anggota)
        for (int i = 0; i < 2; i++) {
            LocalDateTime regDate = now.minusDays(3L + i * 2L);
            Anggota a = createBaseAnggota(faker, "MENUNGGU_VERIFIKASI", regDate, null);
            anggotaRepository.save(a);
            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
        }

        // 2. ANG0003 - ANG0004: MENUNGGU_SETORAN_POKOK (2 anggota)
        for (int i = 0; i < 2; i++) {
            LocalDateTime regDate = now.minusDays(14L + i * 2L);
            LocalDateTime verifDate = regDate.plusDays(2);
            Anggota a = createBaseAnggota(faker, "MENUNGGU_SETORAN_POKOK", regDate, null);
            anggotaRepository.save(a);
            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", verifDate, "Data KTP dan domisili valid", "PENGURUS", null);
        }

        // 3. ANG0005 - ANG0006: DITOLAK (2 anggota)
        for (int i = 0; i < 2; i++) {
            LocalDateTime regDate = now.minusDays(20L + i * 3L);
            LocalDateTime tolakDate = regDate.plusDays(1);
            Anggota a = createBaseAnggota(faker, "DITOLAK", regDate, null);
            anggotaRepository.save(a);
            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_VERIFIKASI", "DITOLAK", tolakDate,
                    i == 0 ? "Dokumen KTP buram / tidak sesuai data Disdukcapil" : "Alamat domisili di luar wilayah kerja koperasi",
                    "PENGURUS", null);
        }

        // 4. ANG0007 - ANG0014: AKTIF - Patuh Simpanan Wajib Lengkap (8 anggota utama untuk demo lintas KD1-KD5)
        // Tanggal aktivasi = nowYm - 4 bulan (agar <= startOfP1 dan tidak bentrok dengan periode test 2026-05 pada ANG0010)
        for (int i = 0; i < 8; i++) {
            YearMonth aktYm = nowYm.minusMonths(4);
            LocalDateTime regDate = aktYm.minusMonths(1).atDay(18 + (i % 8)).atTime(9, 0);
            LocalDateTime aktDate = aktYm.atDay(1).atTime(9, 30);
            Anggota a = createBaseAnggota(faker, "AKTIF", regDate, aktDate);
            anggotaRepository.save(a);

            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", regDate.plusDays(2), "Verifikasi data berhasil", "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_SETORAN_POKOK", "AKTIF", aktDate, "Setoran simpanan pokok diterima", "PENGURUS", null);

            long pokokNominal = 100000L + (i % 4) * 50000L; // 100k - 250k
            createSimpanan(a, "POKOK", pokokNominal, aktDate.toLocalDate(), null, "Setoran simpanan pokok awal");

            // Simpanan Wajib lengkap dari aktYm (nowYm-4) sampai bulan berjalan (nowYm) -> 100% PATUH!
            long wajibNominal = 25000L + (i % 3) * 10000L; // 25k, 35k, 45k
            seedWajibRange(a, aktYm, nowYm, wajibNominal, 5 + (i % 8));

            // Simpanan Sukarela besar di beberapa bulan agar saldo sukarela & plafon pinjaman mencukupi untuk demo KD2 & KD5
            createSimpanan(a, "SUKARELA", 300000L + i * 100000L, safeDate(nowYm.minusMonths(3), 15), null, "Setoran tabungan sukarela rutin");
            createSimpanan(a, "SUKARELA", 250000L + (i % 4) * 150000L, safeDate(nowYm.minusMonths(1), 18), null, "Setoran simpanan sukarela tambahan");
            createSimpanan(a, "SUKARELA", 150000L + (i % 3) * 50000L, safeDate(nowYm, 2), null, "Setoran sukarela bulan berjalan");

            // Tambahkan contoh 1 simpanan DIBATALKAN untuk ANG0007 dan ANG0008
            if (i < 2) {
                createSimpananDibatalkan(
                        a,
                        "SUKARELA",
                        75000L,
                        safeDate(nowYm.minusMonths(2), 20),
                        null,
                        "Salah input nominal setoran oleh petugas",
                        "pengurus"
                );
            }
        }

        // 5. ANG0015 - ANG0016: DIBEKUKAN (2 anggota)
        for (int i = 0; i < 2; i++) {
            YearMonth aktYm = nowYm.minusMonths(6);
            LocalDateTime regDate = aktYm.minusMonths(1).atDay(12).atTime(9, 0);
            LocalDateTime aktDate = aktYm.atDay(10).atTime(10, 0);
            LocalDateTime freezeDate = nowYm.minusMonths(1).atDay(15).atTime(14, 0);
            Anggota a = createBaseAnggota(faker, "DIBEKUKAN", regDate, aktDate);
            anggotaRepository.save(a);

            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", regDate.plusDays(3), null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_SETORAN_POKOK", "AKTIF", aktDate, null, "PENGURUS", null);
            createRiwayat(a, "AKTIF", "DIBEKUKAN", freezeDate,
                    i == 0 ? "Pemeriksaan berkala atas aktivitas akun yang mencurigakan" : "Keterlambatan pembayaran angsuran pinjaman",
                    "PENGURUS", null);

            createSimpanan(a, "POKOK", 100000L, aktDate.toLocalDate(), null, "Simpanan pokok");
            seedWajibRange(a, aktYm, nowYm.minusMonths(2), 25000L, 12);
        }

        // 6. ANG0017 - ANG0018: NONAKTIF (2 anggota, hasil pemeriksaan otomatis PKP0001)
        for (int i = 0; i < 2; i++) {
            YearMonth aktYm = nowYm.minusMonths(6);
            LocalDateTime regDate = aktYm.minusMonths(1).atDay(5).atTime(8, 0);
            LocalDateTime aktDate = aktYm.atDay(1).atTime(11, 0);
            LocalDateTime nonaktifDate = pkp1.getWaktuEksekusi();
            Anggota a = createBaseAnggota(faker, "NONAKTIF", regDate, aktDate);
            anggotaRepository.save(a);

            String tunggak1 = nowYm.minusMonths(4).toString();
            String tunggak2 = nowYm.minusMonths(3).toString();

            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", regDate.plusDays(2), null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_SETORAN_POKOK", "AKTIF", aktDate, null, "PENGURUS", null);
            createRiwayat(a, "AKTIF", "NONAKTIF", nonaktifDate,
                    "Menunggak simpanan wajib periode " + tunggak1 + ", " + tunggak2,
                    "SISTEM", pkp1);

            createSimpanan(a, "POKOK", 100000L, aktDate.toLocalDate(), null, "Simpanan pokok");
            seedWajibRange(a, aktYm, nowYm.minusMonths(5), 20000L, 10);
        }

        // 7. ANG0019 - ANG0020: KELUAR (2 anggota)
        for (int i = 0; i < 2; i++) {
            YearMonth aktYm = nowYm.minusMonths(7);
            LocalDateTime regDate = aktYm.minusMonths(1).atDay(5).atTime(10, 0);
            LocalDateTime aktDate = aktYm.atDay(10).atTime(13, 0);
            LocalDateTime keluarDate = nowYm.minusMonths(2).atDay(20).atTime(15, 0);
            Anggota a = createBaseAnggota(faker, "KELUAR", regDate, aktDate);
            anggotaRepository.save(a);

            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", regDate.plusDays(2), null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_SETORAN_POKOK", "AKTIF", aktDate, null, "PENGURUS", null);
            createRiwayat(a, "AKTIF", "KELUAR", keluarDate, "Permohonan pengunduran diri karena pindah domisili ke luar desa", "PENGURUS", null);

            createSimpanan(a, "POKOK", 100000L, aktDate.toLocalDate(), null, "Simpanan pokok");
            seedWajibRange(a, aktYm, nowYm.minusMonths(4), 20000L, 8);
        }

        // =====================================================================
        // ANG0021 - ANG0050 (30 anggota tambahan agar data demo & grafik kaya)
        // =====================================================================

        // 8. ANG0021 - ANG0035: AKTIF - Patuh Simpanan Wajib Lengkap (15 anggota tambahan!)
        // Tersebar tanggal pendaftarannya 5-11 bulan terakhir agar grafik tren statistik bulanan & kuartalan penuh
        for (int i = 0; i < 15; i++) {
            int monthsBack = 5 + (i % 7); // 5 sampai 11 bulan lalu
            YearMonth aktYm = nowYm.minusMonths(monthsBack);
            LocalDateTime regDate = aktYm.minusMonths(1).atDay(5 + (i % 20)).atTime(9 + (i % 6), 15);
            LocalDateTime aktDate = aktYm.atDay(1).atTime(10, 0);
            Anggota a = createBaseAnggota(faker, "AKTIF", regDate, aktDate);
            anggotaRepository.save(a);

            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", regDate.plusDays(2), "Verifikasi berkas lengkap", "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_SETORAN_POKOK", "AKTIF", aktDate, "Setoran simpanan pokok lunas", "PENGURUS", null);

            long pokokNominal = 100000L + (i % 5) * 50000L; // 100k - 300k
            createSimpanan(a, "POKOK", pokokNominal, aktDate.toLocalDate(), null, "Simpanan pokok anggota");

            // Lunas semua simpanan wajib dari bulan aktivasi sampai bulan berjalan (100% PATUH)
            long wajibNominal = 20000L + (i % 4) * 10000L; // 20k, 30k, 40k, 50k
            seedWajibRange(a, aktYm, nowYm, wajibNominal, 4 + (i % 15));

            // Simpanan sukarela bervariasi di 2-3 bulan berbeda
            createSimpanan(a, "SUKARELA", 200000L + (i % 6) * 150000L, safeDate(nowYm.minusMonths(4), 12 + (i % 10)), null, "Setoran sukarela hasil panen");
            createSimpanan(a, "SUKARELA", 150000L + (i % 5) * 100000L, safeDate(nowYm.minusMonths(2), 10 + (i % 12)), null, "Setoran sukarela bulanan");
            if (i % 2 == 0) {
                createSimpanan(a, "SUKARELA", 100000L + (i % 4) * 75000L, safeDate(nowYm, 1 + (i % 3)), null, "Setoran sukarela awal bulan");
            }
        }

        // 9. ANG0036 - ANG0040: AKTIF - Baru Aktif (5 anggota, BELUM_DIEVALUASI, aman dari job kepatuhan)
        for (int i = 0; i < 5; i++) {
            YearMonth aktYm = (i < 3) ? nowYm.minusMonths(1) : nowYm;
            LocalDate aktLocalDate = safeDate(aktYm, i < 3 ? 10 + i * 3 : 1);
            LocalDateTime aktDate = aktLocalDate.atTime(9, 0);
            if (aktDate.isAfter(now.minusHours(1))) {
                aktDate = now.minusHours(2);
            }
            LocalDateTime regDate = aktDate.minusDays(4);

            Anggota a = createBaseAnggota(faker, "AKTIF", regDate, aktDate);
            anggotaRepository.save(a);

            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", regDate.plusDays(1), "Verifikasi anggota baru", "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_SETORAN_POKOK", "AKTIF", aktDate, "Setoran pokok diterima", "PENGURUS", null);

            createSimpanan(a, "POKOK", 100000L + (i % 2) * 50000L, aktDate.toLocalDate(), null, "Simpanan pokok anggota baru");
            seedWajibRange(a, aktYm, nowYm, 25000L, 12);
            createSimpanan(a, "SUKARELA", 150000L + i * 50000L, safeDate(nowYm, 2), null, "Setoran sukarela perdana");
        }

        // 10. ANG0041 - ANG0043: AKTIF - Menunggak Simpanan Wajib (3 anggota khusus untuk demo job kepatuhan)
        for (int i = 0; i < 3; i++) {
            YearMonth aktYm = nowYm.minusMonths(5);
            LocalDateTime regDate = aktYm.minusMonths(1).atDay(15).atTime(11, 0);
            LocalDateTime aktDate = aktYm.atDay(1).atTime(10, 0);
            Anggota a = createBaseAnggota(faker, "AKTIF", regDate, aktDate);
            anggotaRepository.save(a);

            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", regDate.plusDays(2), null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_SETORAN_POKOK", "AKTIF", aktDate, null, "PENGURUS", null);

            createSimpanan(a, "POKOK", 150000L, aktDate.toLocalDate(), null, "Simpanan pokok");
            // Hanya bayar 2 bulan awal (nowYm-5 & nowYm-4), sengaja menunggak 3 periode evaluasi terakhir
            seedWajibRange(a, aktYm, nowYm.minusMonths(4), 20000L, 10);
        }

        // 11. ANG0044 - ANG0045: MENUNGGU_VERIFIKASI tambahan (2 anggota)
        for (int i = 0; i < 2; i++) {
            LocalDateTime regDate = now.minusDays(1L + i);
            Anggota a = createBaseAnggota(faker, "MENUNGGU_VERIFIKASI", regDate, null);
            anggotaRepository.save(a);
            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
        }

        // 12. ANG0046 - ANG0047: MENUNGGU_SETORAN_POKOK tambahan (2 anggota)
        for (int i = 0; i < 2; i++) {
            LocalDateTime regDate = now.minusDays(7L + i * 2L);
            LocalDateTime verifDate = regDate.plusDays(1);
            Anggota a = createBaseAnggota(faker, "MENUNGGU_SETORAN_POKOK", regDate, null);
            anggotaRepository.save(a);
            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", verifDate, "Lolos verifikasi administrasi", "PENGURUS", null);
        }

        // 13. ANG0048: DIBEKUKAN tambahan (1 anggota)
        {
            YearMonth aktYm = nowYm.minusMonths(5);
            LocalDateTime regDate = aktYm.minusMonths(1).atDay(8).atTime(9, 0);
            LocalDateTime aktDate = aktYm.atDay(5).atTime(10, 0);
            LocalDateTime freezeDate = nowYm.minusMonths(1).atDay(20).atTime(16, 0);
            Anggota a = createBaseAnggota(faker, "DIBEKUKAN", regDate, aktDate);
            anggotaRepository.save(a);

            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", regDate.plusDays(2), null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_SETORAN_POKOK", "AKTIF", aktDate, null, "PENGURUS", null);
            createRiwayat(a, "AKTIF", "DIBEKUKAN", freezeDate, "Menunggu klarifikasi data penjamin pinjaman", "PENGURUS", null);

            createSimpanan(a, "POKOK", 100000L, aktDate.toLocalDate(), null, "Simpanan pokok");
            seedWajibRange(a, aktYm, nowYm.minusMonths(2), 25000L, 14);
        }

        // 14. ANG0049: NONAKTIF tambahan (1 anggota, hasil pemeriksaan otomatis PKP0002)
        {
            YearMonth aktYm = nowYm.minusMonths(5);
            LocalDateTime regDate = aktYm.minusMonths(1).atDay(3).atTime(8, 30);
            LocalDateTime aktDate = aktYm.atDay(1).atTime(11, 0);
            LocalDateTime nonaktifDate = pkp2.getWaktuEksekusi();
            Anggota a = createBaseAnggota(faker, "NONAKTIF", regDate, aktDate);
            anggotaRepository.save(a);

            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", regDate.plusDays(2), null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_SETORAN_POKOK", "AKTIF", aktDate, null, "PENGURUS", null);
            createRiwayat(a, "AKTIF", "NONAKTIF", nonaktifDate,
                    "Menunggak simpanan wajib periode " + nowYm.minusMonths(3) + ", " + nowYm.minusMonths(2),
                    "SISTEM", pkp2);

            createSimpanan(a, "POKOK", 100000L, aktDate.toLocalDate(), null, "Simpanan pokok");
            seedWajibRange(a, aktYm, nowYm.minusMonths(4), 20000L, 9);
        }

        // 15. ANG0050: KELUAR tambahan (1 anggota)
        {
            YearMonth aktYm = nowYm.minusMonths(8);
            LocalDateTime regDate = aktYm.minusMonths(1).atDay(10).atTime(10, 0);
            LocalDateTime aktDate = aktYm.atDay(15).atTime(13, 0);
            LocalDateTime keluarDate = nowYm.minusMonths(1).atDay(10).atTime(14, 30);
            Anggota a = createBaseAnggota(faker, "KELUAR", regDate, aktDate);
            anggotaRepository.save(a);

            createRiwayat(a, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", regDate.plusDays(2), null, "PENGURUS", null);
            createRiwayat(a, "MENUNGGU_SETORAN_POKOK", "AKTIF", aktDate, null, "PENGURUS", null);
            createRiwayat(a, "AKTIF", "KELUAR", keluarDate, "Mengundurkan diri secara sukarela setelah seluruh kewajiban lunas", "PENGURUS", null);

            createSimpanan(a, "POKOK", 100000L, aktDate.toLocalDate(), null, "Simpanan pokok");
            seedWajibRange(a, aktYm, nowYm.minusMonths(3), 25000L, 10);
        }
    }

    private PemeriksaanKepatuhan seedPemeriksaan(
            String id,
            LocalDateTime waktuEksekusi,
            String periodeAwal,
            String periodeAkhir,
            int jumlahDiperiksa,
            int jumlahDinonaktifkan
    ) {
        return pemeriksaanKepatuhanRepository.findById(id)
                .orElseGet(() -> pemeriksaanKepatuhanRepository.save(PemeriksaanKepatuhan.builder()
                        .id(id)
                        .waktuEksekusi(waktuEksekusi)
                        .periodeAwal(periodeAwal)
                        .periodeAkhir(periodeAkhir)
                        .jumlahDiperiksa(jumlahDiperiksa)
                        .jumlahDinonaktifkan(jumlahDinonaktifkan)
                        .createdAt(waktuEksekusi)
                        .updatedAt(waktuEksekusi)
                        .build()));
    }

    private void seedWajibRange(Anggota anggota, YearMonth fromYm, YearMonth toYm, long nominal, int preferredDay) {
        YearMonth cursor = fromYm;
        while (!cursor.isAfter(toYm)) {
            String periode = cursor.toString();
            if (!simpananRepository.existsByAnggota_IdAndJenisSimpananAndPeriodeAndStatus(anggota.getId(), "WAJIB", periode, "AKTIF")) {
                createSimpanan(
                        anggota,
                        "WAJIB",
                        nominal,
                        safeDate(cursor, preferredDay),
                        periode,
                        "Simpanan wajib periode " + periode
                );
            }
            cursor = cursor.plusMonths(1);
        }
    }

    private LocalDate safeDate(YearMonth ym, int preferredDay) {
        LocalDate candidate = ym.atDay(Math.min(preferredDay, ym.lengthOfMonth()));
        LocalDate today = LocalDate.now();
        return candidate.isAfter(today) ? today : candidate;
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
                .updatedAt(aktDate != null ? aktDate : regDate)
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

    private void createSimpanan(Anggota anggota, String jenis, Long nominal, LocalDate tanggalSetor, String periode, String keterangan) {
        String id = String.format("SMP%04d", simpananSeq++);
        Simpanan s = Simpanan.builder()
                .id(id)
                .anggota(anggota)
                .jenisSimpanan(jenis)
                .nominal(nominal)
                .tanggalSetor(tanggalSetor)
                .periode(periode)
                .status("AKTIF")
                .keterangan(keterangan)
                .createdAt(tanggalSetor.atStartOfDay())
                .updatedAt(tanggalSetor.atStartOfDay())
                .build();
        simpananRepository.save(s);
    }

    private void createSimpananDibatalkan(
            Anggota anggota,
            String jenis,
            Long nominal,
            LocalDate tanggalSetor,
            String periode,
            String alasanPembatalan,
            String dibatalkanOleh
    ) {
        String id = String.format("SMP%04d", simpananSeq++);
        LocalDateTime cancelTime = tanggalSetor.atTime(15, 30);
        Simpanan s = Simpanan.builder()
                .id(id)
                .anggota(anggota)
                .jenisSimpanan(jenis)
                .nominal(nominal)
                .tanggalSetor(tanggalSetor)
                .periode(periode)
                .status("DIBATALKAN")
                .keterangan("Setoran dibatalkan")
                .alasanPembatalan(alasanPembatalan)
                .dibatalkanPada(cancelTime)
                .dibatalkanOleh(dibatalkanOleh)
                .createdAt(tanggalSetor.atStartOfDay())
                .updatedAt(cancelTime)
                .build();
        simpananRepository.save(s);
    }

    private void seedAccounts() {
        createAccountIfAbsent("AKN0001", "admin", "admin123", "Administrator SIKopDes", Role.ADMIN, null, null, null);
        createAccountIfAbsent("AKN0002", "pengurus", "pengurus123", "Budi Pengurus", Role.PENGURUS, null, null, null);
        createAccountIfAbsent("AKN0003", "kasir1", "kasir123", "Siti Kasir", Role.KASIR, null, "GRI0001", null);
        createAccountIfAbsent("AKN0004", "gudang1", "gudang123", "Joko Gudang", Role.PETUGAS_GUDANG, null, null, "GUD0001");
        createAccountIfAbsent("AKN0005", "anggota1", "anggota123", resolveNamaAnggota("ANG0001"), Role.ANGGOTA, "ANG0001", null, null);
        createAccountIfAbsent("AKN0006", "anggota2", "anggota123", resolveNamaAnggota("ANG0002"), Role.ANGGOTA, "ANG0002", null, null);
        createAccountIfAbsent("AKN0007", "anggota3", "anggota123", resolveNamaAnggota("ANG0007"), Role.ANGGOTA, "ANG0007", null, null);

        // Akun tambahan untuk demo (pengurus cadangan + 7 akun anggota AKTIF & PATUH)
        createAccountIfAbsent("AKN0008", "pengurus2", "pengurus123", "Rina Pengurus", Role.PENGURUS, null, null, null);
        createAnggotaAccountIfLinkedExists("AKN0009", "anggota4", "ANG0008");
        createAnggotaAccountIfLinkedExists("AKN0010", "anggota5", "ANG0009");
        createAnggotaAccountIfLinkedExists("AKN0011", "anggota6", "ANG0012");
        createAnggotaAccountIfLinkedExists("AKN0012", "anggota7", "ANG0013");
        createAnggotaAccountIfLinkedExists("AKN0013", "anggota8", "ANG0021");
        createAnggotaAccountIfLinkedExists("AKN0014", "anggota9", "ANG0022");
        createAnggotaAccountIfLinkedExists("AKN0015", "anggota10", "ANG0023");
    }

    private void createAnggotaAccountIfLinkedExists(String id, String username, String anggotaId) {
        if (anggotaRepository.existsById(anggotaId) && !akunRepository.existsByAnggotaId(anggotaId)) {
            createAccountIfAbsent(id, username, "anggota123", resolveNamaAnggota(anggotaId), Role.ANGGOTA, anggotaId, null, null);
        }
    }

    private void createAccountIfAbsent(
            String id,
            String username,
            String rawPassword,
            String nama,
            Role role,
            String anggotaId,
            String geraiId,
            String gudangId
    ) {
        if (akunRepository.existsByUsername(username) || akunRepository.existsById(id)) {
            return;
        }
        akunRepository.save(Akun.builder()
                .id(id)
                .username(username)
                .password(passwordEncoder.encode(rawPassword))
                .nama(nama)
                .role(role)
                .anggotaId(anggotaId)
                .geraiId(geraiId)
                .gudangId(gudangId)
                .isAktif(true)
                .build());
    }

    private String resolveNamaAnggota(String anggotaId) {
        return anggotaRepository.findById(anggotaId)
                .map(Anggota::getNama)
                .orElseGet(() -> FIXED_ANGGOTA_NAMES.getOrDefault(anggotaId, "Anggota " + anggotaId));
    }

    /**
     * Data historis anggota & simpanan tahun 2023-2025 (idempoten) untuk pengujian Tutup Buku & SHU,
     * sekaligus dilengkapi simpanan wajib 3 periode terakhir + bulan berjalan agar anggota AKTIF tetap PATUH.
     */
    private void seedHistoricalAnggotaData() {
        simpananSeq = getNextSeqFromIds(simpananRepository.findLatestSimpananIds(), "SMP");
        riwayatSeq = getNextSeqFromIds(riwayatStatusAnggotaRepository.findLatestRiwayatIds(), "RST");
        YearMonth nowYm = YearMonth.now();

        // 1. ANG0201 - AKTIF sejak Jan 2023 (Patuh)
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

            createSimpanan(a1, "POKOK", 100000L, LocalDate.of(2023, 1, 15), null, "Simpanan pokok 2023");
            createSimpanan(a1, "WAJIB", 25000L, LocalDate.of(2023, 2, 10), "2023-02", "Simpanan wajib 2023-02");
            createSimpanan(a1, "WAJIB", 25000L, LocalDate.of(2023, 6, 10), "2023-06", "Simpanan wajib 2023-06");
            createSimpanan(a1, "WAJIB", 25000L, LocalDate.of(2023, 12, 10), "2023-12", "Simpanan wajib 2023-12");
            createSimpanan(a1, "SUKARELA", 200000L, LocalDate.of(2023, 8, 15), null, "Simpanan sukarela 2023");
            createSimpanan(a1, "WAJIB", 25000L, LocalDate.of(2024, 6, 10), "2024-06", "Simpanan wajib 2024-06");
            createSimpanan(a1, "SUKARELA", 300000L, LocalDate.of(2024, 11, 12), null, "Simpanan sukarela 2024");
            createSimpanan(a1, "WAJIB", 30000L, LocalDate.of(2025, 6, 10), "2025-06", "Simpanan wajib 2025-06");
            createSimpanan(a1, "SUKARELA", 250000L, LocalDate.of(2025, 10, 20), null, "Simpanan sukarela 2025");
            seedWajibRange(a1, nowYm.minusMonths(3), nowYm, 30000L, 10);
        }

        // 2. ANG0202 - AKTIF sejak Mar 2023 (Patuh)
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

            createSimpanan(a2, "POKOK", 150000L, LocalDate.of(2023, 3, 10), null, "Simpanan pokok 2023");
            createSimpanan(a2, "WAJIB", 30000L, LocalDate.of(2023, 4, 10), "2023-04", "Simpanan wajib 2023-04");
            createSimpanan(a2, "WAJIB", 30000L, LocalDate.of(2023, 7, 10), "2023-07", "Simpanan wajib 2023-07");
            createSimpanan(a2, "WAJIB", 30000L, LocalDate.of(2023, 11, 10), "2023-11", "Simpanan wajib 2023-11");
            createSimpanan(a2, "SUKARELA", 350000L, LocalDate.of(2023, 10, 20), null, "Simpanan sukarela 2023");
            createSimpanan(a2, "WAJIB", 30000L, LocalDate.of(2024, 5, 10), "2024-05", "Simpanan wajib 2024-05");
            createSimpanan(a2, "SUKARELA", 400000L, LocalDate.of(2024, 9, 15), null, "Simpanan sukarela 2024");
            createSimpanan(a2, "WAJIB", 30000L, LocalDate.of(2025, 7, 10), "2025-07", "Simpanan wajib 2025-07");
            createSimpanan(a2, "SUKARELA", 300000L, LocalDate.of(2025, 11, 5), null, "Simpanan sukarela 2025");
            seedWajibRange(a2, nowYm.minusMonths(3), nowYm, 30000L, 10);
        }

        // 3. ANG0203 - Aktif Feb 2023 lalu KELUAR Jun 2024 (berhak SHU 2023, tidak dibuatkan simpanan saat bagikan)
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

            createSimpanan(a3, "POKOK", 100000L, LocalDate.of(2023, 2, 5), null, "Simpanan pokok 2023");
            createSimpanan(a3, "WAJIB", 20000L, LocalDate.of(2023, 3, 12), "2023-03", "Simpanan wajib 2023-03");
            createSimpanan(a3, "WAJIB", 20000L, LocalDate.of(2023, 5, 12), "2023-05", "Simpanan wajib 2023-05");
        }

        // 4. ANG0204 - AKTIF sejak Feb 2024 (Patuh, untuk demo SHU 2024 & 2025)
        if (!anggotaRepository.existsById("ANG0204")
                && !anggotaRepository.existsByNik("3171202400000004")
                && !anggotaRepository.existsByEmail("anggota2024.4@example.com")) {
            LocalDateTime regDate = LocalDateTime.of(2024, 2, 1, 9, 0);
            LocalDateTime aktDate = LocalDateTime.of(2024, 2, 8, 10, 0);
            Anggota a4 = anggotaRepository.save(Anggota.builder()
                    .id("ANG0204")
                    .nomorAnggota("KOP-2024-0004")
                    .nama("Surya Anggota 2024")
                    .nik("3171202400000004")
                    .email("anggota2024.4@example.com")
                    .telepon("081220240004")
                    .alamat("Jl. Koperasi Raya No. 4, Desa Makmur")
                    .tanggalDaftar(regDate)
                    .tanggalAktivasi(aktDate)
                    .statusKeanggotaan("AKTIF")
                    .createdAt(regDate)
                    .updatedAt(aktDate)
                    .build());

            createRiwayat(a4, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a4, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", regDate.plusDays(2), null, "PENGURUS", null);
            createRiwayat(a4, "MENUNGGU_SETORAN_POKOK", "AKTIF", aktDate, null, "PENGURUS", null);

            createSimpanan(a4, "POKOK", 150000L, LocalDate.of(2024, 2, 8), null, "Simpanan pokok 2024");
            createSimpanan(a4, "WAJIB", 30000L, LocalDate.of(2024, 3, 10), "2024-03", "Simpanan wajib 2024-03");
            createSimpanan(a4, "WAJIB", 30000L, LocalDate.of(2024, 8, 10), "2024-08", "Simpanan wajib 2024-08");
            createSimpanan(a4, "SUKARELA", 500000L, LocalDate.of(2024, 10, 15), null, "Simpanan sukarela 2024");
            createSimpanan(a4, "WAJIB", 35000L, LocalDate.of(2025, 4, 10), "2025-04", "Simpanan wajib 2025-04");
            createSimpanan(a4, "SUKARELA", 450000L, LocalDate.of(2025, 9, 18), null, "Simpanan sukarela 2025");
            seedWajibRange(a4, nowYm.minusMonths(3), nowYm, 35000L, 10);
        }

        // 5. ANG0205 - AKTIF sejak Mei 2024 (Patuh, untuk demo SHU 2024 & 2025)
        if (!anggotaRepository.existsById("ANG0205")
                && !anggotaRepository.existsByNik("3171202400000005")
                && !anggotaRepository.existsByEmail("anggota2024.5@example.com")) {
            LocalDateTime regDate = LocalDateTime.of(2024, 5, 3, 9, 0);
            LocalDateTime aktDate = LocalDateTime.of(2024, 5, 10, 10, 0);
            Anggota a5 = anggotaRepository.save(Anggota.builder()
                    .id("ANG0205")
                    .nomorAnggota("KOP-2024-0005")
                    .nama("Lestari Anggota 2024")
                    .nik("3171202400000005")
                    .email("anggota2024.5@example.com")
                    .telepon("081220240005")
                    .alamat("Jl. Koperasi Raya No. 5, Desa Makmur")
                    .tanggalDaftar(regDate)
                    .tanggalAktivasi(aktDate)
                    .statusKeanggotaan("AKTIF")
                    .createdAt(regDate)
                    .updatedAt(aktDate)
                    .build());

            createRiwayat(a5, null, "MENUNGGU_VERIFIKASI", regDate, null, "PENGURUS", null);
            createRiwayat(a5, "MENUNGGU_VERIFIKASI", "MENUNGGU_SETORAN_POKOK", regDate.plusDays(2), null, "PENGURUS", null);
            createRiwayat(a5, "MENUNGGU_SETORAN_POKOK", "AKTIF", aktDate, null, "PENGURUS", null);

            createSimpanan(a5, "POKOK", 100000L, LocalDate.of(2024, 5, 10), null, "Simpanan pokok 2024");
            createSimpanan(a5, "WAJIB", 25000L, LocalDate.of(2024, 6, 10), "2024-06", "Simpanan wajib 2024-06");
            createSimpanan(a5, "WAJIB", 25000L, LocalDate.of(2024, 12, 10), "2024-12", "Simpanan wajib 2024-12");
            createSimpanan(a5, "SUKARELA", 350000L, LocalDate.of(2024, 11, 20), null, "Simpanan sukarela 2024");
            createSimpanan(a5, "WAJIB", 30000L, LocalDate.of(2025, 5, 10), "2025-05", "Simpanan wajib 2025-05");
            createSimpanan(a5, "SUKARELA", 400000L, LocalDate.of(2025, 10, 12), null, "Simpanan sukarela 2025");
            seedWajibRange(a5, nowYm.minusMonths(3), nowYm, 30000L, 10);
        }
    }

    /**
     * Seed 12 transaksi penarikan simpanan sukarela (10 BERHASIL, 2 DIBATALKAN) secara idempoten.
     * Nominal selalu dijaga jauh di bawah total simpanan sukarela anggota agar saldo tetap positif besar.
     */
    private void seedPenarikanData() {
        if (penarikanSimpananRepository.count() > 0) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        createPenarikanIfAnggotaExists("TRK0001", "ANG0007", 50000L, now.minusDays(25), "MANUAL", null, "Penarikan tunai keperluan keluarga", "BERHASIL", null);
        createPenarikanIfAnggotaExists("TRK0002", "ANG0007", 40000L, now.minusDays(12), "LAYANAN", "TAG-2026-0001", "Pembayaran tagihan koperasi via simpanan sukarela", "BERHASIL", null);
        createPenarikanIfAnggotaExists("TRK0003", "ANG0008", 75000L, now.minusDays(22), "MANUAL", null, "Penarikan sukarela untuk modal usaha kecil", "BERHASIL", null);
        createPenarikanIfAnggotaExists("TRK0004", "ANG0009", 60000L, now.minusDays(18), "MANUAL", null, "Penarikan tunai simpanan sukarela", "BERHASIL", null);
        createPenarikanIfAnggotaExists("TRK0005", "ANG0010", 50000L, now.minusDays(16), "LAYANAN", "TAG-2026-0002", "Pelunasan tagihan listrik desa via KD5", "BERHASIL", null);
        createPenarikanIfAnggotaExists("TRK0006", "ANG0011", 80000L, now.minusDays(14), "MANUAL", null, "Penarikan biaya pendidikan anak", "BERHASIL", null);
        createPenarikanIfAnggotaExists("TRK0007", "ANG0012", 45000L, now.minusDays(11), "MANUAL", null, "Penarikan keperluan harian", "BERHASIL", null);
        createPenarikanIfAnggotaExists("TRK0008", "ANG0021", 100000L, now.minusDays(9), "MANUAL", null, "Penarikan sukarela pembelian pupuk", "BERHASIL", null);
        createPenarikanIfAnggotaExists("TRK0009", "ANG0022", 65000L, now.minusDays(7), "LAYANAN", "TAG-2026-0003", "Pembayaran tagihan iuran air desa", "BERHASIL", null);
        createPenarikanIfAnggotaExists("TRK0010", "ANG0023", 55000L, now.minusDays(4), "MANUAL", null, "Penarikan tunai di loket koperasi", "BERHASIL", null);
        createPenarikanIfAnggotaExists("TRK0011", "ANG0008", 30000L, now.minusDays(15), "LAYANAN", "TAG-2026-0098", "Pembayaran tagihan dibatalkan sistem", "DIBATALKAN", "Kompensasi kegagalan transaksi pembayaran di KD5");
        createPenarikanIfAnggotaExists("TRK0012", "ANG0024", 50000L, now.minusDays(5), "LAYANAN", "TAG-2026-0099", "Reversal debit otomatis", "DIBATALKAN", "Pembatalan tagihan oleh pengurus KD5");
    }

    private void createPenarikanIfAnggotaExists(
            String id,
            String anggotaId,
            Long nominal,
            LocalDateTime tanggal,
            String sumber,
            String referensiId,
            String keterangan,
            String status,
            String alasanBatal
    ) {
        anggotaRepository.findById(anggotaId).ifPresent(anggota -> {
            if (!penarikanSimpananRepository.existsById(id)) {
                penarikanSimpananRepository.save(PenarikanSimpanan.builder()
                        .id(id)
                        .anggota(anggota)
                        .nominal(nominal)
                        .tanggal(tanggal)
                        .sumber(sumber)
                        .referensiId(referensiId)
                        .keterangan(keterangan)
                        .status(status)
                        .alasanBatal(alasanBatal)
                        .createdAt(tanggal)
                        .updatedAt(tanggal)
                        .build());
            }
        });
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
