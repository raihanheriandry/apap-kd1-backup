package apap.tk.c01.kd1.service.impl;

import apap.tk.c01.kd1.dto.request.BatalDebitRequest;
import apap.tk.c01.kd1.dto.request.CreatePenarikanRequest;
import apap.tk.c01.kd1.dto.request.DebitSukarelaRequest;
import apap.tk.c01.kd1.dto.response.DebitSukarelaResponse;
import apap.tk.c01.kd1.dto.response.PenarikanResponse;
import apap.tk.c01.kd1.dto.response.SaldoSukarelaResponse;
import apap.tk.c01.kd1.exception.BadRequestException;
import apap.tk.c01.kd1.exception.ConflictException;
import apap.tk.c01.kd1.exception.ResourceNotFoundException;
import apap.tk.c01.kd1.model.Anggota;
import apap.tk.c01.kd1.model.PenarikanSimpanan;
import apap.tk.c01.kd1.repository.AnggotaRepository;
import apap.tk.c01.kd1.repository.PenarikanSimpananRepository;
import apap.tk.c01.kd1.repository.SimpananRepository;
import apap.tk.c01.kd1.service.PenarikanService;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class PenarikanServiceImpl implements PenarikanService {

    private final PenarikanSimpananRepository penarikanSimpananRepository;
    private final SimpananRepository simpananRepository;
    private final AnggotaRepository anggotaRepository;

    public PenarikanServiceImpl(
            PenarikanSimpananRepository penarikanSimpananRepository,
            SimpananRepository simpananRepository,
            AnggotaRepository anggotaRepository
    ) {
        this.penarikanSimpananRepository = penarikanSimpananRepository;
        this.simpananRepository = simpananRepository;
        this.anggotaRepository = anggotaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public SaldoSukarelaResponse getSaldoSukarela(String anggotaId) {
        if (!anggotaRepository.existsById(anggotaId)) {
            throw new ResourceNotFoundException("Anggota dengan ID " + anggotaId + " tidak ditemukan");
        }

        Long totalSukarelaAktif = simpananRepository.sumSimpananByAnggotaIdAndJenis(anggotaId, "SUKARELA");
        Long totalPenarikanBerhasil = penarikanSimpananRepository.sumPenarikanBerhasilByAnggotaId(anggotaId);

        long ts = totalSukarelaAktif != null ? totalSukarelaAktif : 0L;
        long tp = totalPenarikanBerhasil != null ? totalPenarikanBerhasil : 0L;
        long saldo = Math.max(0L, ts - tp);

        return SaldoSukarelaResponse.builder()
                .anggotaId(anggotaId)
                .totalSukarela(ts)
                .totalPenarikan(tp)
                .saldo(saldo)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PenarikanResponse> getAllPenarikan(
            String sumber,
            String status,
            LocalDate tanggalMulai,
            LocalDate tanggalSelesai,
            String search,
            String anggotaIdFilter
    ) {
        String cleanSumber = (sumber != null && !sumber.isBlank() && !sumber.equalsIgnoreCase("ALL")) ? sumber.trim().toUpperCase() : null;
        String cleanStatus = (status != null && !status.isBlank() && !status.equalsIgnoreCase("ALL")) ? status.trim().toUpperCase() : null;
        String cleanSearch = (search != null && !search.isBlank()) ? search.trim().toLowerCase() : null;

        Specification<PenarikanSimpanan> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (anggotaIdFilter != null && !anggotaIdFilter.isBlank()) {
                predicates.add(cb.equal(root.get("anggota").get("id"), anggotaIdFilter.trim()));
            }

            if (cleanSumber != null) {
                predicates.add(cb.equal(cb.upper(root.get("sumber")), cleanSumber));
            }

            if (cleanStatus != null) {
                predicates.add(cb.equal(cb.upper(root.get("status")), cleanStatus));
            }

            if (tanggalMulai != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("tanggal"), tanggalMulai.atStartOfDay()));
            }

            if (tanggalSelesai != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("tanggal"), tanggalSelesai.atTime(LocalTime.MAX)));
            }

            if (cleanSearch != null) {
                String pattern = "%" + cleanSearch + "%";
                Predicate searchPredicate = cb.or(
                        cb.like(cb.lower(root.get("id")), pattern),
                        cb.like(cb.lower(root.get("anggota").get("nama")), pattern),
                        cb.like(cb.lower(root.get("anggota").get("nomorAnggota")), pattern),
                        cb.like(cb.lower(root.get("anggota").get("id")), pattern),
                        cb.like(cb.lower(root.get("referensiId")), pattern)
                );
                predicates.add(searchPredicate);
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Sort sort = Sort.by(Sort.Direction.DESC, "tanggal").and(Sort.by(Sort.Direction.DESC, "createdAt"));
        List<PenarikanSimpanan> list = penarikanSimpananRepository.findAll(spec, sort);

        return list.stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public PenarikanResponse createPenarikanManual(CreatePenarikanRequest request) {
        Anggota anggota = anggotaRepository.findById(request.getAnggotaId())
                .orElseThrow(() -> new ResourceNotFoundException("Anggota dengan ID " + request.getAnggotaId() + " tidak ditemukan"));

        if ("DITOLAK".equalsIgnoreCase(anggota.getStatusKeanggotaan())) {
            throw new BadRequestException("Anggota berstatus DITOLAK tidak dapat melakukan penarikan simpanan");
        }

        if (request.getNominal() == null || request.getNominal() <= 0) {
            throw new BadRequestException("Nominal penarikan harus lebih dari 0");
        }

        LocalDateTime tanggal = request.getTanggal() != null ? request.getTanggal() : LocalDateTime.now();
        if (tanggal.isAfter(LocalDateTime.now())) {
            throw new BadRequestException("Tanggal penarikan tidak boleh di masa depan");
        }

        SaldoSukarelaResponse saldoResponse = getSaldoSukarela(anggota.getId());
        if (request.getNominal() > saldoResponse.getSaldo()) {
            throw new ConflictException("Saldo simpanan sukarela tidak mencukupi (saldo Rp" + saldoResponse.getSaldo() + ")");
        }

        String nextId = generateNextPenarikanId();
        LocalDateTime now = LocalDateTime.now();

        PenarikanSimpanan penarikan = PenarikanSimpanan.builder()
                .id(nextId)
                .anggota(anggota)
                .nominal(request.getNominal())
                .tanggal(tanggal)
                .sumber("MANUAL")
                .referensiId(null)
                .keterangan(request.getKeterangan())
                .status("BERHASIL")
                .alasanBatal(null)
                .createdAt(now)
                .updatedAt(now)
                .build();

        PenarikanSimpanan saved = penarikanSimpananRepository.save(penarikan);
        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public DebitSukarelaResponse debitSukarelaInternal(String anggotaId, DebitSukarelaRequest request) {
        if (request.getReferensiId() != null && !request.getReferensiId().isBlank()) {
            Optional<PenarikanSimpanan> existing = penarikanSimpananRepository.findByReferensiId(request.getReferensiId().trim());
            if (existing.isPresent()) {
                PenarikanSimpanan p = existing.get();
                SaldoSukarelaResponse currentSaldo = getSaldoSukarela(p.getAnggota().getId());
                return DebitSukarelaResponse.builder()
                        .penarikanId(p.getId())
                        .sisaSaldo(currentSaldo.getSaldo())
                        .nominal(p.getNominal())
                        .referensiId(p.getReferensiId())
                        .status(p.getStatus())
                        .build();
            }
        }

        Anggota anggota = anggotaRepository.findById(anggotaId)
                .orElseThrow(() -> new ResourceNotFoundException("Anggota dengan ID " + anggotaId + " tidak ditemukan"));

        if ("KELUAR".equalsIgnoreCase(anggota.getStatusKeanggotaan()) || "DITOLAK".equalsIgnoreCase(anggota.getStatusKeanggotaan())) {
            throw new ConflictException("Simpanan anggota tidak dapat didebit");
        }

        if (request.getNominal() == null || request.getNominal() <= 0) {
            throw new BadRequestException("Nominal debit harus lebih dari 0");
        }

        SaldoSukarelaResponse saldoResponse = getSaldoSukarela(anggota.getId());
        if (request.getNominal() > saldoResponse.getSaldo()) {
            throw new ConflictException("Saldo simpanan sukarela tidak mencukupi (saldo Rp" + saldoResponse.getSaldo() + ")");
        }

        String nextId = generateNextPenarikanId();
        LocalDateTime now = LocalDateTime.now();

        PenarikanSimpanan penarikan = PenarikanSimpanan.builder()
                .id(nextId)
                .anggota(anggota)
                .nominal(request.getNominal())
                .tanggal(now)
                .sumber("LAYANAN")
                .referensiId(request.getReferensiId().trim())
                .keterangan(request.getKeterangan())
                .status("BERHASIL")
                .alasanBatal(null)
                .createdAt(now)
                .updatedAt(now)
                .build();

        PenarikanSimpanan saved = penarikanSimpananRepository.save(penarikan);
        long sisaSaldo = saldoResponse.getSaldo() - request.getNominal();

        return DebitSukarelaResponse.builder()
                .penarikanId(saved.getId())
                .sisaSaldo(sisaSaldo)
                .nominal(saved.getNominal())
                .referensiId(saved.getReferensiId())
                .status(saved.getStatus())
                .build();
    }

    @Override
    @Transactional
    public PenarikanResponse batalDebitInternal(String penarikanId, BatalDebitRequest request) {
        PenarikanSimpanan penarikan = penarikanSimpananRepository.findById(penarikanId)
                .orElseThrow(() -> new ResourceNotFoundException("Penarikan dengan ID " + penarikanId + " tidak ditemukan"));

        if ("DIBATALKAN".equalsIgnoreCase(penarikan.getStatus())) {
            return mapToResponse(penarikan);
        }

        if (!"LAYANAN".equalsIgnoreCase(penarikan.getSumber())) {
            throw new BadRequestException("Hanya penarikan dengan sumber LAYANAN yang dapat dibatalkan via internal reversal");
        }

        String alasan = (request != null && request.getAlasan() != null && !request.getAlasan().isBlank())
                ? request.getAlasan().trim()
                : "Dibatalkan oleh sistem KD5";

        penarikan.setStatus("DIBATALKAN");
        penarikan.setAlasanBatal(alasan);
        penarikan.setUpdatedAt(LocalDateTime.now());

        PenarikanSimpanan saved = penarikanSimpananRepository.save(penarikan);
        return mapToResponse(saved);
    }

    private synchronized String generateNextPenarikanId() {
        List<String> ids = penarikanSimpananRepository.findLatestPenarikanIds();
        int maxId = 0;
        for (String id : ids) {
            if (id != null && id.startsWith("TRK")) {
                try {
                    int num = Integer.parseInt(id.substring(3));
                    if (num > maxId) {
                        maxId = num;
                    }
                } catch (NumberFormatException ignored) {}
            }
        }
        return String.format("TRK%04d", maxId + 1);
    }

    private PenarikanResponse mapToResponse(PenarikanSimpanan p) {
        return PenarikanResponse.builder()
                .id(p.getId())
                .anggotaId(p.getAnggota() != null ? p.getAnggota().getId() : null)
                .nomorAnggota(p.getAnggota() != null ? p.getAnggota().getNomorAnggota() : null)
                .namaAnggota(p.getAnggota() != null ? p.getAnggota().getNama() : null)
                .nominal(p.getNominal())
                .tanggal(p.getTanggal())
                .sumber(p.getSumber())
                .referensiId(p.getReferensiId())
                .keterangan(p.getKeterangan())
                .status(p.getStatus())
                .alasanBatal(p.getAlasanBatal())
                .createdAt(p.getCreatedAt())
                .build();
    }
}
