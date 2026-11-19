package apap.tk.c01.kd1.service.impl;

import apap.tk.c01.kd1.dto.request.BatalSimpananRequest;
import apap.tk.c01.kd1.dto.request.CreateSimpananPokokRequest;
import apap.tk.c01.kd1.dto.request.CreateSimpananRequest;
import apap.tk.c01.kd1.dto.request.UpdateSimpananRequest;
import apap.tk.c01.kd1.dto.response.RingkasanSimpananResponse;
import apap.tk.c01.kd1.exception.BadRequestException;
import apap.tk.c01.kd1.exception.ConflictException;
import apap.tk.c01.kd1.exception.ResourceNotFoundException;
import apap.tk.c01.kd1.model.Anggota;
import apap.tk.c01.kd1.model.RiwayatStatusAnggota;
import apap.tk.c01.kd1.model.Simpanan;
import apap.tk.c01.kd1.repository.AnggotaRepository;
import apap.tk.c01.kd1.repository.PenarikanSimpananRepository;
import apap.tk.c01.kd1.repository.RiwayatStatusAnggotaRepository;
import apap.tk.c01.kd1.repository.SimpananRepository;
import apap.tk.c01.kd1.service.SimpananService;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

@Service
public class SimpananServiceImpl implements SimpananService {

    private final SimpananRepository simpananRepository;
    private final AnggotaRepository anggotaRepository;
    private final RiwayatStatusAnggotaRepository riwayatStatusAnggotaRepository;
    private final PenarikanSimpananRepository penarikanSimpananRepository;

    public SimpananServiceImpl(
            SimpananRepository simpananRepository,
            AnggotaRepository anggotaRepository,
            RiwayatStatusAnggotaRepository riwayatStatusAnggotaRepository,
            PenarikanSimpananRepository penarikanSimpananRepository
    ) {
        this.simpananRepository = simpananRepository;
        this.anggotaRepository = anggotaRepository;
        this.riwayatStatusAnggotaRepository = riwayatStatusAnggotaRepository;
        this.penarikanSimpananRepository = penarikanSimpananRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Simpanan> getAllSimpanan(String search, String jenis, String periode, Long nominalMin, Long nominalMax) {
        return getAllSimpanan(search, jenis, periode, null, nominalMin, nominalMax, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Simpanan> getAllSimpanan(String search, String jenis, String periode, String status, Long nominalMin, Long nominalMax, String anggotaIdFilter) {
        String cleanSearch = (search != null && !search.trim().isEmpty()) ? search.trim().toLowerCase() : null;
        String cleanJenis = (jenis != null && !jenis.trim().isEmpty() && !jenis.equalsIgnoreCase("ALL")) ? jenis.trim() : null;
        String cleanPeriode = (periode != null && !periode.trim().isEmpty() && !periode.equalsIgnoreCase("ALL")) ? periode.trim() : null;
        String cleanStatus = (status != null && !status.trim().isEmpty() && !status.equalsIgnoreCase("ALL")) ? status.trim().toUpperCase() : null;

        Specification<Simpanan> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (anggotaIdFilter != null && !anggotaIdFilter.isBlank()) {
                predicates.add(cb.equal(root.get("anggota").get("id"), anggotaIdFilter.trim()));
            }

            if (cleanStatus != null) {
                predicates.add(cb.equal(root.get("status"), cleanStatus));
            }

            if (cleanJenis != null) {
                predicates.add(cb.equal(root.get("jenisSimpanan"), cleanJenis));
            }

            if (cleanPeriode != null) {
                predicates.add(cb.equal(root.get("periode"), cleanPeriode));
            }

            if (nominalMin != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("nominal"), nominalMin));
            }

            if (nominalMax != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("nominal"), nominalMax));
            }

            if (cleanSearch != null) {
                String pattern = "%" + cleanSearch + "%";
                Join<Simpanan, Anggota> anggotaJoin = root.join("anggota", JoinType.LEFT);
                Predicate searchPredicate = cb.or(
                        cb.like(cb.lower(root.get("id")), pattern),
                        cb.like(cb.lower(anggotaJoin.get("nomorAnggota")), pattern),
                        cb.like(cb.lower(anggotaJoin.get("nama")), pattern)
                );
                predicates.add(searchPredicate);
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Sort sort = Sort.by(Sort.Direction.DESC, "tanggalSetor");
        return simpananRepository.findAll(spec, sort);
    }

    @Override
    @Transactional(readOnly = true)
    public Simpanan getSimpananById(String id) {
        return simpananRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Simpanan dengan ID " + id + " tidak ditemukan"));
    }

    @Override
    @Transactional
    public Simpanan createSimpananPokok(CreateSimpananPokokRequest request) {
        Anggota anggota = anggotaRepository.findById(request.getAnggotaId())
                .orElseThrow(() -> new ResourceNotFoundException("Anggota dengan ID " + request.getAnggotaId() + " tidak ditemukan"));

        if (!"MENUNGGU_SETORAN_POKOK".equalsIgnoreCase(anggota.getStatusKeanggotaan())) {
            throw new BadRequestException("Simpanan pokok hanya dapat dicatat untuk anggota berstatus Menunggu Setoran Pokok");
        }

        if (request.getNominal() == null || request.getNominal() < 100000L) {
            throw new BadRequestException("Nominal simpanan pokok minimal Rp100.000");
        }

        if (request.getTanggalSetor() == null || request.getTanggalSetor().isAfter(LocalDate.now())) {
            throw new BadRequestException("Tanggal setor tidak boleh berada di masa depan");
        }

        if (simpananRepository.existsByAnggota_IdAndJenisSimpananAndStatus(anggota.getId(), "POKOK", "AKTIF")) {
            throw new BadRequestException("Anggota ini sudah memiliki simpanan pokok");
        }

        LocalDateTime now = LocalDateTime.now();

        // 1. Simpan transaksi Simpanan POKOK
        String simpananId = generateNextSimpananId();
        Simpanan simpanan = Simpanan.builder()
                .id(simpananId)
                .anggota(anggota)
                .jenisSimpanan("POKOK")
                .nominal(request.getNominal())
                .tanggalSetor(request.getTanggalSetor())
                .periode(null)
                .status("AKTIF")
                .createdAt(now)
                .updatedAt(now)
                .build();
        Simpanan savedSimpanan = simpananRepository.save(simpanan);

        // 2. Ubah status anggota menjadi AKTIF dan isi tanggalAktivasi
        anggota.setStatusKeanggotaan("AKTIF");
        if (anggota.getTanggalAktivasi() == null) {
            anggota.setTanggalAktivasi(now);
        }
        anggota.setUpdatedAt(now);
        anggotaRepository.save(anggota);

        // 3. Tambahkan RiwayatStatusAnggota (MENUNGGU_SETORAN_POKOK -> AKTIF)
        String riwayatId = generateNextRiwayatId();
        RiwayatStatusAnggota riwayat = RiwayatStatusAnggota.builder()
                .id(riwayatId)
                .anggota(anggota)
                .pemeriksaan(null)
                .statusSebelumnya("MENUNGGU_SETORAN_POKOK")
                .statusBaru("AKTIF")
                .tanggalPerubahan(now)
                .alasan("Pembayaran simpanan pokok awal")
                .diubahOleh("PENGURUS")
                .createdAt(now)
                .updatedAt(now)
                .build();
        riwayatStatusAnggotaRepository.save(riwayat);

        return savedSimpanan;
    }

    @Override
    @Transactional
    public Simpanan createSimpanan(CreateSimpananRequest request) {
        String jenis = request.getJenisSimpanan() != null ? request.getJenisSimpanan().trim().toUpperCase() : "";

        if ("POKOK".equals(jenis)) {
            throw new BadRequestException("Pencatatan simpanan pokok harus melalui fitur Simpanan Pokok");
        }

        if (!"WAJIB".equals(jenis) && !"SUKARELA".equals(jenis)) {
            throw new BadRequestException("Jenis simpanan hanya boleh WAJIB atau SUKARELA");
        }

        Anggota anggota = anggotaRepository.findById(request.getAnggotaId())
                .orElseThrow(() -> new ResourceNotFoundException("Anggota dengan ID " + request.getAnggotaId() + " tidak ditemukan"));

        if (request.getTanggalSetor() == null || request.getTanggalSetor().isAfter(LocalDate.now())) {
            throw new BadRequestException("Tanggal setor tidak boleh berada di masa depan");
        }

        LocalDateTime now = LocalDateTime.now();

        if ("WAJIB".equals(jenis)) {
            String status = anggota.getStatusKeanggotaan();
            if (!"AKTIF".equalsIgnoreCase(status) && !"NONAKTIF".equalsIgnoreCase(status)) {
                throw new BadRequestException("Simpanan wajib hanya dapat dicatat untuk anggota berstatus Aktif atau Nonaktif");
            }

            if (request.getNominal() == null || request.getNominal() < 20000L) {
                throw new BadRequestException("Nominal simpanan wajib minimal Rp20.000");
            }

            if (request.getPeriode() == null || !request.getPeriode().matches("^\\d{4}-(0[1-9]|1[0-2])$")) {
                throw new BadRequestException("Periode simpanan wajib harus dalam format YYYY-MM (misal: 2026-09)");
            }

            YearMonth periodeYm;
            try {
                periodeYm = YearMonth.parse(request.getPeriode());
            } catch (DateTimeParseException e) {
                throw new BadRequestException("Format periode simpanan wajib tidak valid");
            }

            YearMonth currentYm = YearMonth.now();
            if (periodeYm.isAfter(currentYm)) {
                throw new BadRequestException("Periode simpanan wajib tidak boleh melebihi bulan berjalan (" + currentYm + ")");
            }

            if (anggota.getTanggalAktivasi() != null) {
                YearMonth aktivasiYm = YearMonth.from(anggota.getTanggalAktivasi());
                if (periodeYm.isBefore(aktivasiYm)) {
                    throw new BadRequestException("Periode simpanan wajib tidak boleh lebih awal dari bulan tanggal aktivasi (" + aktivasiYm + ")");
                }
            }

            if (simpananRepository.existsByAnggota_IdAndJenisSimpananAndPeriodeAndStatus(anggota.getId(), "WAJIB", request.getPeriode(), "AKTIF")) {
                throw new BadRequestException("Simpanan wajib untuk periode " + request.getPeriode() + " sudah pernah tercatat untuk anggota ini");
            }

            String simpananId = generateNextSimpananId();
            Simpanan simpanan = Simpanan.builder()
                    .id(simpananId)
                    .anggota(anggota)
                    .jenisSimpanan("WAJIB")
                    .nominal(request.getNominal())
                    .tanggalSetor(request.getTanggalSetor())
                    .periode(request.getPeriode())
                    .status("AKTIF")
                    .createdAt(now)
                    .updatedAt(now)
                    .build();

            return simpananRepository.save(simpanan);

        } else {
            // SUKARELA
            if (!"AKTIF".equalsIgnoreCase(anggota.getStatusKeanggotaan())) {
                throw new BadRequestException("Simpanan sukarela hanya dapat dicatat untuk anggota berstatus Aktif");
            }

            if (request.getNominal() == null || request.getNominal() <= 0L) {
                throw new BadRequestException("Nominal simpanan sukarela harus lebih dari Rp0");
            }

            if (request.getPeriode() != null && !request.getPeriode().trim().isEmpty()) {
                throw new BadRequestException("Simpanan sukarela tidak boleh memiliki periode");
            }

            String simpananId = generateNextSimpananId();
            Simpanan simpanan = Simpanan.builder()
                    .id(simpananId)
                    .anggota(anggota)
                    .jenisSimpanan("SUKARELA")
                    .nominal(request.getNominal())
                    .tanggalSetor(request.getTanggalSetor())
                    .periode(null)
                    .status("AKTIF")
                    .createdAt(now)
                    .updatedAt(now)
                    .build();

            return simpananRepository.save(simpanan);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public long getSaldoSukarela(String anggotaId) {
        Long totalSukarelaAktif = simpananRepository.sumSimpananByAnggotaIdAndJenis(anggotaId, "SUKARELA");
        Long totalPenarikanBerhasil = penarikanSimpananRepository.sumPenarikanBerhasilByAnggotaId(anggotaId);
        long ts = totalSukarelaAktif != null ? totalSukarelaAktif : 0L;
        long tp = totalPenarikanBerhasil != null ? totalPenarikanBerhasil : 0L;
        return Math.max(0L, ts - tp);
    }

    @Override
    @Transactional(readOnly = true)
    public RingkasanSimpananResponse getRingkasanSimpananByAnggotaId(String anggotaId) {
        Anggota anggota = anggotaRepository.findById(anggotaId)
                .orElseThrow(() -> new ResourceNotFoundException("Anggota dengan ID " + anggotaId + " tidak ditemukan"));

        Long pokok = simpananRepository.sumSimpananByAnggotaIdAndJenis(anggotaId, "POKOK");
        Long wajib = simpananRepository.sumSimpananByAnggotaIdAndJenis(anggotaId, "WAJIB");
        Long sukarela = simpananRepository.sumSimpananByAnggotaIdAndJenis(anggotaId, "SUKARELA");

        long p = pokok != null ? pokok : 0L;
        long w = wajib != null ? wajib : 0L;
        long s = sukarela != null ? sukarela : 0L;

        return RingkasanSimpananResponse.builder()
                .totalPokok(p)
                .totalWajib(w)
                .totalSukarela(s)
                .total(p + w + s)
                .build();
    }

    @Override
    @Transactional
    public Simpanan updateSimpanan(String id, UpdateSimpananRequest request) {
        Simpanan simpanan = getSimpananById(id);

        if (!"AKTIF".equalsIgnoreCase(simpanan.getStatus())) {
            throw new BadRequestException("Hanya simpanan berstatus AKTIF yang dapat dikoreksi");
        }

        if ("POKOK".equalsIgnoreCase(simpanan.getJenisSimpanan())) {
            throw new ConflictException("Simpanan Pokok tidak dapat dikoreksi");
        }

        if (simpanan.getKeterangan() != null && simpanan.getKeterangan().toUpperCase().contains("SHU")) {
            throw new ConflictException("Simpanan hasil pembagian SHU tidak dapat dikoreksi");
        }

        LocalDateTime now = LocalDateTime.now();

        if ("WAJIB".equalsIgnoreCase(simpanan.getJenisSimpanan())) {
            if (request.getNominal() != null) {
                if (request.getNominal() < 20000L) {
                    throw new BadRequestException("Nominal simpanan wajib minimal Rp20.000");
                }
                simpanan.setNominal(request.getNominal());
            }

            if (request.getTanggalSetor() != null) {
                if (request.getTanggalSetor().isAfter(LocalDate.now())) {
                    throw new BadRequestException("Tanggal setor tidak boleh berada di masa depan");
                }
                simpanan.setTanggalSetor(request.getTanggalSetor());
            }

            if (request.getPeriode() != null && !request.getPeriode().isBlank()) {
                String newPeriode = request.getPeriode().trim();
                if (!newPeriode.matches("^\\d{4}-(0[1-9]|1[0-2])$")) {
                    throw new BadRequestException("Periode simpanan wajib harus dalam format YYYY-MM (misal: 2026-09)");
                }

                YearMonth periodeYm = YearMonth.parse(newPeriode);
                YearMonth currentYm = YearMonth.now();
                if (periodeYm.isAfter(currentYm)) {
                    throw new BadRequestException("Periode simpanan wajib tidak boleh melebihi bulan berjalan (" + currentYm + ")");
                }

                if (simpanan.getAnggota().getTanggalAktivasi() != null) {
                    YearMonth aktivasiYm = YearMonth.from(simpanan.getAnggota().getTanggalAktivasi());
                    if (periodeYm.isBefore(aktivasiYm)) {
                        throw new BadRequestException("Periode simpanan wajib tidak boleh lebih awal dari bulan tanggal aktivasi (" + aktivasiYm + ")");
                    }
                }

                if (!newPeriode.equals(simpanan.getPeriode()) &&
                        simpananRepository.existsByAnggota_IdAndJenisSimpananAndPeriodeAndStatus(simpanan.getAnggota().getId(), "WAJIB", newPeriode, "AKTIF")) {
                    throw new ConflictException("Simpanan wajib untuk periode " + newPeriode + " sudah pernah tercatat untuk anggota ini");
                }

                simpanan.setPeriode(newPeriode);
            }

            if (request.getKeterangan() != null) {
                simpanan.setKeterangan(request.getKeterangan().trim());
            }

        } else if ("SUKARELA".equalsIgnoreCase(simpanan.getJenisSimpanan())) {
            if (request.getPeriode() != null && !request.getPeriode().trim().isEmpty()) {
                throw new BadRequestException("Simpanan sukarela tidak boleh memiliki periode");
            }

            if (request.getTanggalSetor() != null) {
                if (request.getTanggalSetor().isAfter(LocalDate.now())) {
                    throw new BadRequestException("Tanggal setor tidak boleh berada di masa depan");
                }
                simpanan.setTanggalSetor(request.getTanggalSetor());
            }

            if (request.getNominal() != null) {
                if (request.getNominal() <= 0L) {
                    throw new BadRequestException("Nominal simpanan sukarela harus lebih dari Rp0");
                }
                long currentSaldo = getSaldoSukarela(simpanan.getAnggota().getId());
                long newSaldo = currentSaldo - simpanan.getNominal() + request.getNominal();
                if (newSaldo < 0) {
                    throw new ConflictException("Perubahan nominal simpanan sukarela ditolak karena membuat saldo sukarela menjadi negatif (saldo saat ini: Rp" + currentSaldo + ")");
                }
                simpanan.setNominal(request.getNominal());
            }

            if (request.getKeterangan() != null) {
                simpanan.setKeterangan(request.getKeterangan().trim());
            }
        }

        simpanan.setUpdatedAt(now);
        return simpananRepository.save(simpanan);
    }

    @Override
    @Transactional
    public Simpanan batalSimpanan(String id, BatalSimpananRequest request, String username) {
        Simpanan simpanan = getSimpananById(id);

        if (!"AKTIF".equalsIgnoreCase(simpanan.getStatus())) {
            throw new BadRequestException("Hanya simpanan berstatus AKTIF yang dapat dibatalkan");
        }

        if ("POKOK".equalsIgnoreCase(simpanan.getJenisSimpanan())) {
            throw new ConflictException("Simpanan Pokok tidak dapat dibatalkan");
        }

        if (simpanan.getKeterangan() != null && simpanan.getKeterangan().toUpperCase().contains("SHU")) {
            throw new ConflictException("Simpanan hasil pembagian SHU tidak dapat dibatalkan");
        }

        String alasan = (request != null) ? request.getEffectiveAlasan() : null;
        if (alasan == null || alasan.isBlank()) {
            throw new BadRequestException("Alasan pembatalan wajib diisi");
        }

        if ("SUKARELA".equalsIgnoreCase(simpanan.getJenisSimpanan())) {
            long currentSaldo = getSaldoSukarela(simpanan.getAnggota().getId());
            long newSaldo = currentSaldo - simpanan.getNominal();
            if (newSaldo < 0) {
                throw new ConflictException("Pembatalan simpanan sukarela ditolak karena membuat saldo sukarela menjadi negatif (saldo saat ini: Rp" + currentSaldo + ")");
            }
        }

        LocalDateTime now = LocalDateTime.now();
        simpanan.setStatus("DIBATALKAN");
        simpanan.setKeterangan(alasan);
        simpanan.setAlasanPembatalan(alasan);
        simpanan.setDibatalkanPada(now);
        simpanan.setDibatalkanOleh(username != null ? username : "PENGURUS");
        simpanan.setUpdatedAt(now);

        return simpananRepository.save(simpanan);
    }

    private String generateNextSimpananId() {
        List<String> ids = simpananRepository.findLatestSimpananIds();
        int maxId = 0;
        for (String id : ids) {
            if (id != null && id.startsWith("SMP")) {
                try {
                    int num = Integer.parseInt(id.substring(3));
                    if (num > maxId) {
                        maxId = num;
                    }
                } catch (NumberFormatException ignored) {}
            }
        }
        return String.format("SMP%04d", maxId + 1);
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

