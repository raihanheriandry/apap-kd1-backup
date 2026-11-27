package apap.tk.c01.kd1.service.impl;

import apap.tk.c01.kd1.dto.request.BatchAnggotaRequest;
import apap.tk.c01.kd1.dto.request.BekukanAnggotaInternalRequest;
import apap.tk.c01.kd1.dto.request.CreateAnggotaRequest;
import apap.tk.c01.kd1.dto.request.KeluarAnggotaRequest;
import apap.tk.c01.kd1.dto.request.TolakAnggotaRequest;
import apap.tk.c01.kd1.dto.request.UpdateAnggotaRequest;
import apap.tk.c01.kd1.dto.request.UpdateStatusAnggotaRequest;
import apap.tk.c01.kd1.dto.request.VerifikasiAnggotaRequest;
import apap.tk.c01.kd1.dto.response.DetailAnggotaResponse;
import apap.tk.c01.kd1.dto.response.InternalAnggotaResponse;
import apap.tk.c01.kd1.dto.response.Kd2RingkasanAnggotaResponse;
import apap.tk.c01.kd1.dto.response.Kd5RingkasanAnggotaResponse;
import apap.tk.c01.kd1.exception.BadRequestException;
import apap.tk.c01.kd1.exception.ConflictException;
import apap.tk.c01.kd1.exception.ResourceNotFoundException;
import apap.tk.c01.kd1.model.Anggota;
import apap.tk.c01.kd1.model.RiwayatStatusAnggota;
import apap.tk.c01.kd1.model.Simpanan;
import apap.tk.c01.kd1.repository.AkunRepository;
import apap.tk.c01.kd1.repository.AnggotaRepository;
import apap.tk.c01.kd1.repository.RiwayatStatusAnggotaRepository;
import apap.tk.c01.kd1.repository.SimpananRepository;
import apap.tk.c01.kd1.service.AnggotaService;
import apap.tk.c01.kd1.service.ExternalClientService;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.criteria.Predicate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

@Service
public class AnggotaServiceImpl implements AnggotaService {

    private final AnggotaRepository anggotaRepository;
    private final SimpananRepository simpananRepository;
    private final RiwayatStatusAnggotaRepository riwayatStatusAnggotaRepository;
    private final AkunRepository akunRepository;
    private final ExternalClientService externalClientService;

    public AnggotaServiceImpl(
            AnggotaRepository anggotaRepository,
            SimpananRepository simpananRepository,
            RiwayatStatusAnggotaRepository riwayatStatusAnggotaRepository,
            AkunRepository akunRepository,
            ExternalClientService externalClientService
    ) {
        this.anggotaRepository = anggotaRepository;
        this.simpananRepository = simpananRepository;
        this.riwayatStatusAnggotaRepository = riwayatStatusAnggotaRepository;
        this.akunRepository = akunRepository;
        this.externalClientService = externalClientService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Anggota> getAllAnggota(String search, String status) {
        String cleanSearch = (search != null && !search.trim().isEmpty()) ? search.trim().toLowerCase() : null;
        String cleanStatus = (status != null && !status.trim().isEmpty() && !status.equalsIgnoreCase("ALL")) ? status.trim() : null;

        Specification<Anggota> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (cleanStatus != null) {
                predicates.add(cb.equal(root.get("statusKeanggotaan"), cleanStatus));
            }

            if (cleanSearch != null) {
                String pattern = "%" + cleanSearch + "%";
                Predicate searchPredicate = cb.or(
                        cb.like(cb.lower(root.get("nomorAnggota")), pattern),
                        cb.like(cb.lower(root.get("nama")), pattern),
                        cb.like(cb.lower(root.get("nik")), pattern),
                        cb.like(cb.lower(root.get("email")), pattern)
                );
                predicates.add(searchPredicate);
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Sort sort = Sort.by(Sort.Direction.ASC, "id");
        return anggotaRepository.findAll(spec, sort);
    }

    @Override
    @Transactional(readOnly = true)
    public DetailAnggotaResponse getAnggotaById(String id) {
        Anggota anggota = getAnggotaEntityById(id);

        List<Simpanan> listSimpanan = simpananRepository.findByAnggota_IdOrderByTanggalSetorDesc(id);
        List<RiwayatStatusAnggota> listRiwayat = riwayatStatusAnggotaRepository.findByAnggota_IdOrderByTanggalPerubahanDesc(id);

        Long totalPokok = simpananRepository.sumSimpananByAnggotaIdAndJenis(id, "POKOK");
        Long totalWajib = simpananRepository.sumSimpananByAnggotaIdAndJenis(id, "WAJIB");
        Long totalSukarela = simpananRepository.sumSimpananByAnggotaIdAndJenis(id, "SUKARELA");
        Long totalSemua = simpananRepository.sumTotalSimpananByAnggotaId(id);

        return DetailAnggotaResponse.builder()
                .id(anggota.getId())
                .nomorAnggota(anggota.getNomorAnggota())
                .nama(anggota.getNama())
                .nik(anggota.getNik())
                .email(anggota.getEmail())
                .telepon(anggota.getTelepon())
                .alamat(anggota.getAlamat())
                .tanggalDaftar(anggota.getTanggalDaftar())
                .tanggalAktivasi(anggota.getTanggalAktivasi())
                .statusKeanggotaan(anggota.getStatusKeanggotaan())
                .createdAt(anggota.getCreatedAt())
                .updatedAt(anggota.getUpdatedAt())
                .totalSimpananPokok(totalPokok)
                .totalSimpananWajib(totalWajib)
                .totalSimpananSukarela(totalSukarela)
                .totalSimpanan(totalSemua)
                .listSimpanan(listSimpanan)
                .listRiwayatStatus(listRiwayat)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Anggota getAnggotaEntityById(String id) {
        return anggotaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Anggota dengan ID " + id + " tidak ditemukan"));
    }

    @Override
    @Transactional
    public Anggota createAnggota(CreateAnggotaRequest request) {
        // NIK validation
        if (request.getNik() == null || !request.getNik().matches("^\\d{16}$")) {
            throw new BadRequestException("NIK harus terdiri dari tepat 16 digit angka");
        }
        if (anggotaRepository.existsByNikAndStatusKeanggotaanNot(request.getNik(), "DITOLAK")) {
            throw new ConflictException("NIK " + request.getNik() + " sudah terdaftar pada anggota lain yang tidak berstatus Ditolak");
        }

        // Email validation
        if (anggotaRepository.existsByEmailAndStatusKeanggotaanNot(request.getEmail(), "DITOLAK")) {
            throw new ConflictException("Email " + request.getEmail() + " sudah terdaftar pada anggota lain yang tidak berstatus Ditolak");
        }

        // Phone validation
        if (request.getTelepon() == null || !request.getTelepon().matches("^\\d{10,15}$")) {
            throw new BadRequestException("Nomor telepon harus terdiri dari 10 sampai 15 digit angka");
        }

        // Generate ID
        String nextId = generateNextAnggotaId();

        // Generate Nomor Anggota
        int currentYear = LocalDate.now().getYear();
        String nextNomorAnggota = generateNextNomorAnggota(currentYear);

        LocalDateTime now = LocalDateTime.now();

        Anggota anggota = Anggota.builder()
                .id(nextId)
                .nomorAnggota(nextNomorAnggota)
                .nama(request.getNama().trim())
                .nik(request.getNik().trim())
                .email(request.getEmail().trim())
                .telepon(request.getTelepon().trim())
                .alamat(request.getAlamat().trim())
                .tanggalDaftar(now)
                .tanggalAktivasi(null)
                .statusKeanggotaan("MENUNGGU_VERIFIKASI")
                .createdAt(now)
                .updatedAt(now)
                .build();

        Anggota savedAnggota = anggotaRepository.save(anggota);

        // Initial RiwayatStatusAnggota
        String riwayatId = generateNextRiwayatId();
        RiwayatStatusAnggota initialRiwayat = RiwayatStatusAnggota.builder()
                .id(riwayatId)
                .anggota(savedAnggota)
                .pemeriksaan(null)
                .statusSebelumnya(null)
                .statusBaru("MENUNGGU_VERIFIKASI")
                .tanggalPerubahan(now)
                .alasan("Pendaftaran anggota baru")
                .diubahOleh("PENGURUS")
                .createdAt(now)
                .updatedAt(now)
                .build();
        riwayatStatusAnggotaRepository.save(initialRiwayat);

        return savedAnggota;
    }

    @Override
    @Transactional
    public Anggota updateAnggota(String id, UpdateAnggotaRequest request) {
        Anggota anggota = getAnggotaEntityById(id);

        if ("DITOLAK".equalsIgnoreCase(anggota.getStatusKeanggotaan()) || "KELUAR".equalsIgnoreCase(anggota.getStatusKeanggotaan())) {
            throw new ConflictException("Data anggota berstatus Ditolak atau Keluar tidak dapat diubah");
        }

        // Email validation for update (exclude current id)
        if (anggotaRepository.existsByEmailAndStatusKeanggotaanNotAndIdNot(request.getEmail(), "DITOLAK", id)) {
            throw new ConflictException("Email " + request.getEmail() + " sudah digunakan oleh anggota lain");
        }

        if (request.getTelepon() == null || !request.getTelepon().matches("^\\d{10,15}$")) {
            throw new BadRequestException("Nomor telepon harus terdiri dari 10 sampai 15 digit angka");
        }

        anggota.setNama(request.getNama().trim());
        anggota.setEmail(request.getEmail().trim());
        anggota.setTelepon(request.getTelepon().trim());
        anggota.setAlamat(request.getAlamat().trim());
        anggota.setUpdatedAt(LocalDateTime.now());

        return anggotaRepository.save(anggota);
    }

    @Override
    @Transactional
    public Anggota verifikasiAnggota(String id, VerifikasiAnggotaRequest request) {
        Anggota anggota = getAnggotaEntityById(id);

        if (!"MENUNGGU_VERIFIKASI".equalsIgnoreCase(anggota.getStatusKeanggotaan())) {
            throw new ConflictException("Hanya anggota berstatus Menunggu Verifikasi yang dapat diverifikasi");
        }

        String action = (request != null && request.getAction() != null) ? request.getAction().trim().toUpperCase() : "VERIFIKASI";
        if ("TOLAK".equals(action)) {
            TolakAnggotaRequest tolakReq = TolakAnggotaRequest.builder()
                    .alasan(request != null ? request.getAlasan() : null)
                    .build();
            return tolakAnggota(id, tolakReq);
        }

        LocalDateTime now = LocalDateTime.now();
        anggota.setStatusKeanggotaan("MENUNGGU_SETORAN_POKOK");
        anggota.setUpdatedAt(now);
        Anggota updated = anggotaRepository.save(anggota);

        RiwayatStatusAnggota riwayat = RiwayatStatusAnggota.builder()
                .id(generateNextRiwayatId())
                .anggota(updated)
                .pemeriksaan(null)
                .statusSebelumnya("MENUNGGU_VERIFIKASI")
                .statusBaru("MENUNGGU_SETORAN_POKOK")
                .tanggalPerubahan(now)
                .alasan(request != null && request.getAlasan() != null && !request.getAlasan().isBlank() ? request.getAlasan().trim() : "Verifikasi data berhasil")
                .diubahOleh("PENGURUS")
                .createdAt(now)
                .updatedAt(now)
                .build();
        riwayatStatusAnggotaRepository.save(riwayat);

        return updated;
    }

    @Override
    @Transactional
    public Anggota tolakAnggota(String id, TolakAnggotaRequest request) {
        Anggota anggota = getAnggotaEntityById(id);

        if (!"MENUNGGU_VERIFIKASI".equalsIgnoreCase(anggota.getStatusKeanggotaan())) {
            throw new ConflictException("Hanya anggota berstatus Menunggu Verifikasi yang dapat ditolak");
        }

        if (request == null || request.getAlasan() == null || request.getAlasan().trim().isEmpty()) {
            throw new BadRequestException("Alasan penolakan wajib diisi");
        }

        LocalDateTime now = LocalDateTime.now();
        anggota.setStatusKeanggotaan("DITOLAK");
        anggota.setUpdatedAt(now);
        Anggota updated = anggotaRepository.save(anggota);

        RiwayatStatusAnggota riwayat = RiwayatStatusAnggota.builder()
                .id(generateNextRiwayatId())
                .anggota(updated)
                .pemeriksaan(null)
                .statusSebelumnya("MENUNGGU_VERIFIKASI")
                .statusBaru("DITOLAK")
                .tanggalPerubahan(now)
                .alasan(request.getAlasan().trim())
                .diubahOleh("PENGURUS")
                .createdAt(now)
                .updatedAt(now)
                .build();
        riwayatStatusAnggotaRepository.save(riwayat);

        // Nonaktifkan akun ANGGOTA terkait bila ada
        akunRepository.findByAnggotaId(id).ifPresent(akun -> {
            akun.setIsAktif(false);
            akunRepository.save(akun);
        });

        return updated;
    }

    @Override
    @Transactional
    public Anggota keluarAnggota(String id, KeluarAnggotaRequest request) {
        Anggota anggota = getAnggotaEntityById(id);

        String currentStatus = anggota.getStatusKeanggotaan();
        if (!"AKTIF".equalsIgnoreCase(currentStatus) &&
            !"DIBEKUKAN".equalsIgnoreCase(currentStatus) &&
            !"NONAKTIF".equalsIgnoreCase(currentStatus)) {
            throw new ConflictException("Hanya anggota berstatus Aktif, Dibekukan, atau Nonaktif yang dapat dikeluarkan");
        }

        if (request.getAlasan() == null || request.getAlasan().trim().isEmpty()) {
            throw new BadRequestException("Alasan keluar wajib diisi");
        }

        // I-3: Cek bebas kewajiban ke KD2 dan KD5
        Kd2RingkasanAnggotaResponse kd2 = externalClientService.getKd2RingkasanAnggota(id);
        Kd5RingkasanAnggotaResponse kd5 = externalClientService.getKd5RingkasanAnggota(id);

        List<String> kewajiban = new ArrayList<>();
        if (kd2 != null) {
            long pinjamanBerjalan = kd2.getJumlahPinjamanBerjalan() != null ? kd2.getJumlahPinjamanBerjalan() : 0L;
            long pengajuanDiajukan = kd2.getJumlahPengajuanDiajukan() != null ? kd2.getJumlahPengajuanDiajukan() : 0L;
            if (pinjamanBerjalan > 0) {
                kewajiban.add(pinjamanBerjalan + " pinjaman berjalan di KD2");
            }
            if (pengajuanDiajukan > 0) {
                kewajiban.add(pengajuanDiajukan + " pengajuan pinjaman diajukan di KD2");
            }
        }

        if (kd5 != null) {
            long tagihanTerbuka = kd5.getJumlahTagihanTerbuka() != null ? kd5.getJumlahTagihanTerbuka() : 0L;
            double sisaTagihan = kd5.getTotalSisaTagihan() != null ? kd5.getTotalSisaTagihan() : 0.0;
            long tagihanJatuhTempo = kd5.getJumlahTagihanJatuhTempo() != null ? kd5.getJumlahTagihanJatuhTempo() : 0L;
            double klaimBelumDitagih = kd5.getTotalKlaimBelumDitagih() != null ? kd5.getTotalKlaimBelumDitagih() : 0.0;

            if (tagihanTerbuka > 0 || sisaTagihan > 0 || tagihanJatuhTempo > 0) {
                kewajiban.add(tagihanTerbuka + " tagihan terbuka (sisa Rp" + Math.round(sisaTagihan) + ") di KD5");
            }
            if (klaimBelumDitagih > 0) {
                kewajiban.add("klaim belum ditagih sebesar Rp" + Math.round(klaimBelumDitagih) + " di KD5");
            }
        }

        if (!kewajiban.isEmpty()) {
            throw new ConflictException("Anggota tidak dapat dikeluarkan karena masih memiliki kewajiban: " + String.join(", ", kewajiban));
        }

        LocalDateTime now = LocalDateTime.now();
        anggota.setStatusKeanggotaan("KELUAR");
        anggota.setUpdatedAt(now);
        Anggota updated = anggotaRepository.save(anggota);

        RiwayatStatusAnggota riwayat = RiwayatStatusAnggota.builder()
                .id(generateNextRiwayatId())
                .anggota(updated)
                .pemeriksaan(null)
                .statusSebelumnya(currentStatus)
                .statusBaru("KELUAR")
                .tanggalPerubahan(now)
                .alasan(request.getAlasan().trim())
                .diubahOleh("PENGURUS")
                .createdAt(now)
                .updatedAt(now)
                .build();
        riwayatStatusAnggotaRepository.save(riwayat);

        // Nonaktifkan akun ANGGOTA terkait bila ada
        akunRepository.findByAnggotaId(id).ifPresent(akun -> {
            akun.setIsAktif(false);
            akunRepository.save(akun);
        });

        // Panggil tutup-plafon di KD2 dan KD5
        externalClientService.notifyTutupPlafon(id);

        return updated;
    }

    @Override
    @Transactional
    public Anggota updateStatusKeanggotaan(String id, UpdateStatusAnggotaRequest request) {
        Anggota anggota = getAnggotaEntityById(id);
        String currentStatus = anggota.getStatusKeanggotaan();
        String effectiveStatus = request.getEffectiveStatus();
        String targetStatus = effectiveStatus != null ? effectiveStatus.toUpperCase() : "";
        LocalDateTime now = LocalDateTime.now();

        if ("DIBEKUKAN".equals(targetStatus)) {
            if (!"AKTIF".equalsIgnoreCase(currentStatus)) {
                throw new ConflictException("Hanya anggota berstatus Aktif yang dapat dibekukan");
            }
            if (request.getAlasan() == null || request.getAlasan().trim().isEmpty()) {
                throw new BadRequestException("Alasan pembekuan wajib diisi");
            }

            anggota.setStatusKeanggotaan("DIBEKUKAN");
            anggota.setUpdatedAt(now);
            Anggota updated = anggotaRepository.save(anggota);

            RiwayatStatusAnggota riwayat = RiwayatStatusAnggota.builder()
                    .id(generateNextRiwayatId())
                    .anggota(updated)
                    .pemeriksaan(null)
                    .statusSebelumnya("AKTIF")
                    .statusBaru("DIBEKUKAN")
                    .tanggalPerubahan(now)
                    .alasan(request.getAlasan().trim())
                    .diubahOleh("PENGURUS")
                    .createdAt(now)
                    .updatedAt(now)
                    .build();
            riwayatStatusAnggotaRepository.save(riwayat);

            // I-2: Notifikasi bekukan plafon ke KD2 dan KD5 (best-effort)
            externalClientService.notifyBekukanPlafon(id, request.getAlasan());

            return updated;

        } else if ("AKTIF".equals(targetStatus)) {
            if ("DIBEKUKAN".equalsIgnoreCase(currentStatus)) {
                // Aktifkan kembali dari status Dibekukan (tanpa periksa tunggakan)
                anggota.setStatusKeanggotaan("AKTIF");
                anggota.setUpdatedAt(now);
                Anggota updated = anggotaRepository.save(anggota);

                String alasan = (request.getAlasan() != null && !request.getAlasan().trim().isEmpty())
                        ? request.getAlasan().trim() : "Diaktifkan kembali oleh pengurus";

                RiwayatStatusAnggota riwayat = RiwayatStatusAnggota.builder()
                        .id(generateNextRiwayatId())
                        .anggota(updated)
                        .pemeriksaan(null)
                        .statusSebelumnya("DIBEKUKAN")
                        .statusBaru("AKTIF")
                        .tanggalPerubahan(now)
                        .alasan(alasan)
                        .diubahOleh("PENGURUS")
                        .createdAt(now)
                        .updatedAt(now)
                        .build();
                riwayatStatusAnggotaRepository.save(riwayat);

                return updated;

            } else if ("NONAKTIF".equalsIgnoreCase(currentStatus)) {
                // Aktifkan kembali dari status Nonaktif (harus periksa 3 periode kalender selesai terakhir)
                YearMonth currentYm = YearMonth.now();
                List<String> threeCompletedPeriods = List.of(
                        currentYm.minusMonths(3).toString(),
                        currentYm.minusMonths(2).toString(),
                        currentYm.minusMonths(1).toString()
                );

                List<String> unpaidPeriods = new ArrayList<>();
                for (String p : threeCompletedPeriods) {
                    boolean paid = simpananRepository.existsByAnggota_IdAndJenisSimpananAndPeriodeAndStatus(id, "WAJIB", p, "AKTIF");
                    if (!paid) {
                        unpaidPeriods.add(p);
                    }
                }

                if (!unpaidPeriods.isEmpty()) {
                    throw new ConflictException("Gagal mengaktifkan kembali anggota. Masih menunggak simpanan wajib periode: " + String.join(", ", unpaidPeriods));
                }

                anggota.setStatusKeanggotaan("AKTIF");
                anggota.setUpdatedAt(now);
                Anggota updated = anggotaRepository.save(anggota);

                String alasan = (request.getAlasan() != null && !request.getAlasan().trim().isEmpty())
                        ? request.getAlasan().trim() : "Diaktifkan kembali setelah melunasi simpanan wajib";

                RiwayatStatusAnggota riwayat = RiwayatStatusAnggota.builder()
                        .id(generateNextRiwayatId())
                        .anggota(updated)
                        .pemeriksaan(null)
                        .statusSebelumnya("NONAKTIF")
                        .statusBaru("AKTIF")
                        .tanggalPerubahan(now)
                        .alasan(alasan)
                        .diubahOleh("PENGURUS")
                        .createdAt(now)
                        .updatedAt(now)
                        .build();
                riwayatStatusAnggotaRepository.save(riwayat);

                return updated;
            } else {
                throw new ConflictException("Hanya anggota berstatus Dibekukan atau Nonaktif yang dapat diaktifkan kembali");
            }
        } else {
            throw new BadRequestException("Status target tidak valid: " + effectiveStatus + ". Hanya DIBEKUKAN atau AKTIF yang diperbolehkan");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<InternalAnggotaResponse> getInternalAnggota(Boolean aktif, String search) {
        String cleanSearch = (search != null && !search.trim().isEmpty()) ? search.trim().toLowerCase() : null;

        Specification<Anggota> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (aktif != null) {
                if (aktif) {
                    predicates.add(cb.equal(root.get("statusKeanggotaan"), "AKTIF"));
                } else {
                    predicates.add(cb.notEqual(root.get("statusKeanggotaan"), "AKTIF"));
                }
            }

            if (cleanSearch != null) {
                String pattern = "%" + cleanSearch + "%";
                Predicate searchPredicate = cb.or(
                        cb.like(cb.lower(root.get("nomorAnggota")), pattern),
                        cb.like(cb.lower(root.get("nama")), pattern)
                );
                predicates.add(searchPredicate);
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Sort sort = Sort.by(Sort.Direction.ASC, "id");
        return anggotaRepository.findAll(spec, sort).stream()
                .map(InternalAnggotaResponse::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public InternalAnggotaResponse getInternalAnggotaById(String id) {
        Anggota anggota = anggotaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Anggota dengan ID " + id + " tidak ditemukan"));
        return InternalAnggotaResponse.fromEntity(anggota);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InternalAnggotaResponse> getInternalAnggotaBatch(BatchAnggotaRequest request) {
        if (request == null || request.getIds() == null || request.getIds().isEmpty()) {
            return List.of();
        }

        return anggotaRepository.findAllById(request.getIds()).stream()
                .map(InternalAnggotaResponse::fromEntity)
                .toList();
    }

    @Override
    @Transactional
    public Anggota bekukanAnggotaInternal(String id, BekukanAnggotaInternalRequest request) {
        Anggota anggota = anggotaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Anggota dengan ID " + id + " tidak ditemukan"));

        if ("AKTIF".equalsIgnoreCase(anggota.getStatusKeanggotaan())) {
            LocalDateTime now = LocalDateTime.now();
            anggota.setStatusKeanggotaan("DIBEKUKAN");
            anggota.setUpdatedAt(now);
            Anggota updated = anggotaRepository.save(anggota);

            String sumber = (request != null && request.getSumber() != null && !request.getSumber().isBlank())
                    ? request.getSumber().trim() : "KD2";
            String alasan = (request != null && request.getAlasan() != null && !request.getAlasan().isBlank())
                    ? request.getAlasan().trim() : "Keterlambatan angsuran melewati batas";

            RiwayatStatusAnggota riwayat = RiwayatStatusAnggota.builder()
                    .id(generateNextRiwayatId())
                    .anggota(updated)
                    .pemeriksaan(null)
                    .statusSebelumnya("AKTIF")
                    .statusBaru("DIBEKUKAN")
                    .tanggalPerubahan(now)
                    .alasan(alasan)
                    .diubahOleh("SISTEM-" + sumber)
                    .createdAt(now)
                    .updatedAt(now)
                    .build();
            riwayatStatusAnggotaRepository.save(riwayat);

            // I-2: Notifikasi bekukan plafon ke KD2 dan KD5
            externalClientService.notifyBekukanPlafon(id, alasan);

            return updated;
        }

        // Idempotent: status selain AKTIF dikembalikan tanpa perubahan
        return anggota;
    }

    private String generateNextAnggotaId() {
        List<String> ids = anggotaRepository.findLatestAnggotaIds();
        int maxId = 0;
        for (String id : ids) {
            if (id != null && id.startsWith("ANG")) {
                try {
                    int num = Integer.parseInt(id.substring(3));
                    if (num > maxId) {
                        maxId = num;
                    }
                } catch (NumberFormatException ignored) {}
            }
        }
        return String.format("ANG%04d", maxId + 1);
    }

    private String generateNextNomorAnggota(int tahun) {
        List<String> listNomor = anggotaRepository.findNomorAnggotaByTahun(tahun);
        int maxNomor = 0;
        for (String no : listNomor) {
            if (no != null) {
                String[] parts = no.split("-");
                if (parts.length == 3) {
                    try {
                        int num = Integer.parseInt(parts[2]);
                        if (num > maxNomor) {
                            maxNomor = num;
                        }
                    } catch (NumberFormatException ignored) {}
                }
            }
        }
        return String.format("KOP-%d-%04d", tahun, maxNomor + 1);
    }

    private String generateNextRiwayatId() {
        List<String> ids = riwayatStatusAnggotaRepository.findLatestRiwayatIds();
        int maxId = 0;
        for (String id : ids) {
            if (id != null && id.startsWith("RST")) {
                try {
                    int num = Integer.parseInt(id.substring(3));
                    if (num > maxId) {
                        maxId = num;
                    }
                } catch (NumberFormatException ignored) {}
            }
        }
        return String.format("RST%04d", maxId + 1);
    }
}

