package apap.tk.c01.kd1.service.impl;

import apap.tk.c01.kd1.dto.request.CreatePeriodeTutupBukuRequest;
import apap.tk.c01.kd1.dto.response.AlokasiSHUResponse;
import apap.tk.c01.kd1.dto.response.DetailPeriodeResponse;
import apap.tk.c01.kd1.dto.response.PeriodeTutupBukuResponse;
import apap.tk.c01.kd1.dto.response.RiwayatSHUAnggotaResponse;
import apap.tk.c01.kd1.exception.BadRequestException;
import apap.tk.c01.kd1.exception.ConflictException;
import apap.tk.c01.kd1.exception.ResourceNotFoundException;
import apap.tk.c01.kd1.model.AlokasiSHU;
import apap.tk.c01.kd1.model.Anggota;
import apap.tk.c01.kd1.model.PeriodeTutupBuku;
import apap.tk.c01.kd1.model.Simpanan;
import apap.tk.c01.kd1.repository.AlokasiSHURepository;
import apap.tk.c01.kd1.repository.AnggotaRepository;
import apap.tk.c01.kd1.repository.PenarikanSimpananRepository;
import apap.tk.c01.kd1.repository.PeriodeTutupBukuRepository;
import apap.tk.c01.kd1.repository.SimpananRepository;
import apap.tk.c01.kd1.service.ExternalClientService;
import apap.tk.c01.kd1.service.TutupBukuService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigInteger;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class TutupBukuServiceImpl implements TutupBukuService {

    private final PeriodeTutupBukuRepository periodeTutupBukuRepository;
    private final AlokasiSHURepository alokasiSHURepository;
    private final AnggotaRepository anggotaRepository;
    private final SimpananRepository simpananRepository;
    private final PenarikanSimpananRepository penarikanSimpananRepository;
    private final ExternalClientService externalClientService;

    public TutupBukuServiceImpl(
            PeriodeTutupBukuRepository periodeTutupBukuRepository,
            AlokasiSHURepository alokasiSHURepository,
            AnggotaRepository anggotaRepository,
            SimpananRepository simpananRepository,
            PenarikanSimpananRepository penarikanSimpananRepository,
            ExternalClientService externalClientService
    ) {
        this.periodeTutupBukuRepository = periodeTutupBukuRepository;
        this.alokasiSHURepository = alokasiSHURepository;
        this.anggotaRepository = anggotaRepository;
        this.simpananRepository = simpananRepository;
        this.penarikanSimpananRepository = penarikanSimpananRepository;
        this.externalClientService = externalClientService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PeriodeTutupBukuResponse> getAllPeriode() {
        List<PeriodeTutupBuku> list = periodeTutupBukuRepository.findAllByOrderByTahunDesc();
        return list.stream().map(this::mapToPeriodeResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public PeriodeTutupBukuResponse createPeriode(CreatePeriodeTutupBukuRequest request) {
        if (request.getTahun() == null) {
            throw new BadRequestException("Tahun buku wajib diisi");
        }

        int currentYear = LocalDate.now().getYear();
        if (request.getTahun() >= currentYear) {
            throw new BadRequestException("Tahun buku harus sudah berakhir (lebih kecil dari tahun berjalan)");
        }

        if (periodeTutupBukuRepository.findByTahun(request.getTahun()).isPresent()) {
            throw new ConflictException("Periode tutup buku untuk tahun " + request.getTahun() + " sudah ada");
        }

        if (request.getTotalSHU() == null || request.getTotalSHU() <= 0) {
            throw new BadRequestException("Total SHU harus lebih dari 0");
        }

        if (request.getPersenJasaModal() == null || request.getPersenJasaUsaha() == null) {
            throw new BadRequestException("Persen jasa modal dan persen jasa usaha wajib diisi");
        }

        if (request.getPersenJasaModal() < 0 || request.getPersenJasaModal() > 100
                || request.getPersenJasaUsaha() < 0 || request.getPersenJasaUsaha() > 100
                || (request.getPersenJasaModal() + request.getPersenJasaUsaha() != 100)) {
            throw new BadRequestException("Jumlah persen jasa modal dan persen jasa usaha harus tepat 100");
        }

        String nextId = generateNextPeriodeId();
        LocalDateTime now = LocalDateTime.now();

        PeriodeTutupBuku periode = PeriodeTutupBuku.builder()
                .id(nextId)
                .tahun(request.getTahun())
                .totalSHU(request.getTotalSHU())
                .persenJasaModal(request.getPersenJasaModal())
                .persenJasaUsaha(request.getPersenJasaUsaha())
                .status("DRAF")
                .tanggalDitetapkan(null)
                .sisaPembulatan(0L)
                .createdAt(now)
                .updatedAt(now)
                .build();

        PeriodeTutupBuku saved = periodeTutupBukuRepository.save(periode);
        return mapToPeriodeResponse(saved);
    }

    @Override
    @Transactional
    public void deletePeriode(String id) {
        PeriodeTutupBuku periode = periodeTutupBukuRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Periode tutup buku dengan ID " + id + " tidak ditemukan"));

        if ("DITETAPKAN".equalsIgnoreCase(periode.getStatus()) || "DIBAGIKAN".equalsIgnoreCase(periode.getStatus())) {
            throw new ConflictException("Periode tutup buku yang sudah ditetapkan atau dibagikan tidak dapat dihapus");
        }

        alokasiSHURepository.deleteByPeriode_Id(id);
        periodeTutupBukuRepository.delete(periode);
    }

    @Override
    @Transactional
    public DetailPeriodeResponse hitungSHU(String id) {
        PeriodeTutupBuku periode = periodeTutupBukuRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Periode tutup buku dengan ID " + id + " tidak ditemukan"));

        if ("DITETAPKAN".equalsIgnoreCase(periode.getStatus()) || "DIBAGIKAN".equalsIgnoreCase(periode.getStatus())) {
            throw new ConflictException("Periode tutup buku sudah ditetapkan/dibagikan dan tidak dapat dihitung ulang");
        }

        int tahunBuku = periode.getTahun();
        LocalDate cutoffDate = LocalDate.of(tahunBuku, 12, 31);
        LocalDateTime cutoffDateTime = LocalDateTime.of(tahunBuku, 12, 31, 23, 59, 59);

        // Anggota berhak: tanggalAktivasi <= 31 Des tahun buku dan status != DITOLAK
        List<Anggota> allAnggota = anggotaRepository.findAll();
        List<Anggota> eligibleAnggota = allAnggota.stream()
                .filter(a -> a.getTanggalAktivasi() != null && !a.getTanggalAktivasi().toLocalDate().isAfter(cutoffDate))
                .filter(a -> !"DITOLAK".equalsIgnoreCase(a.getStatusKeanggotaan()))
                .collect(Collectors.toList());

        // Hapus alokasi lama jika sedang hitung ulang
        alokasiSHURepository.deleteByPeriode_Id(periode.getId());

        if (eligibleAnggota.isEmpty()) {
            periode.setStatus("DIHITUNG");
            periode.setSisaPembulatan(periode.getTotalSHU());
            periode.setUpdatedAt(LocalDateTime.now());
            periodeTutupBukuRepository.save(periode);
            return getDetailPeriode(periode.getId(), null, null, null);
        }

        // Hitung totalSimpanan anggota per 31 Desember
        Map<String, Long> simpananMap = new HashMap<>();
        long grandTotalSimpanan = 0L;
        for (Anggota a : eligibleAnggota) {
            Long simpananAktif = simpananRepository.sumSimpananAktifByAnggotaIdUntilCutoff(a.getId(), cutoffDate);
            Long penarikanBerhasil = penarikanSimpananRepository.sumPenarikanBerhasilByAnggotaIdUntilCutoff(a.getId(), cutoffDateTime);
            long sa = simpananAktif != null ? simpananAktif : 0L;
            long pb = penarikanBerhasil != null ? penarikanBerhasil : 0L;
            long netSimpanan = Math.max(0L, sa - pb);
            simpananMap.put(a.getId(), netSimpanan);
            grandTotalSimpanan += netSimpanan;
        }

        // Ambil kontribusi transaksi dari KD2, KD3, KD5
        List<String> anggotaIds = eligibleAnggota.stream().map(Anggota::getId).collect(Collectors.toList());
        Map<String, Long> transaksiMap = externalClientService.getKontribusiTransaksi(tahunBuku, anggotaIds);

        long grandTotalTransaksi = 0L;
        for (Anggota a : eligibleAnggota) {
            long t = transaksiMap.getOrDefault(a.getId(), 0L);
            grandTotalTransaksi += t;
        }

        long totalJasaModalDibagikan = 0L;
        long totalJasaUsahaDibagikan = 0L;
        long totalSHU = periode.getTotalSHU();
        int persenModal = periode.getPersenJasaModal();
        int persenUsaha = periode.getPersenJasaUsaha();

        List<AlokasiSHU> alokasiList = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        int alokasiSeq = getInitialAlokasiSeq();

        for (Anggota a : eligibleAnggota) {
            long simpananAnggota = simpananMap.getOrDefault(a.getId(), 0L);
            long transaksiAnggota = transaksiMap.getOrDefault(a.getId(), 0L);

            long shuJasaModal = 0L;
            if (grandTotalSimpanan > 0 && simpananAnggota > 0 && persenModal > 0) {
                // floor( totalSHU * persenModal/100 * simpananAnggota / grandTotalSimpanan )
                BigInteger num = BigInteger.valueOf(totalSHU)
                        .multiply(BigInteger.valueOf(persenModal))
                        .multiply(BigInteger.valueOf(simpananAnggota));
                BigInteger den = BigInteger.valueOf(100L).multiply(BigInteger.valueOf(grandTotalSimpanan));
                shuJasaModal = num.divide(den).longValue();
            }

            long shuJasaUsaha = 0L;
            if (grandTotalTransaksi > 0 && transaksiAnggota > 0 && persenUsaha > 0) {
                // floor( totalSHU * persenUsaha/100 * transaksiAnggota / grandTotalTransaksi )
                BigInteger num = BigInteger.valueOf(totalSHU)
                        .multiply(BigInteger.valueOf(persenUsaha))
                        .multiply(BigInteger.valueOf(transaksiAnggota));
                BigInteger den = BigInteger.valueOf(100L).multiply(BigInteger.valueOf(grandTotalTransaksi));
                shuJasaUsaha = num.divide(den).longValue();
            }

            long shuAnggota = shuJasaModal + shuJasaUsaha;
            totalJasaModalDibagikan += shuJasaModal;
            totalJasaUsahaDibagikan += shuJasaUsaha;

            AlokasiSHU alokasi = AlokasiSHU.builder()
                    .id(String.format("SHU%04d", alokasiSeq++))
                    .periode(periode)
                    .anggota(a)
                    .totalSimpanan(simpananAnggota)
                    .totalTransaksi(transaksiAnggota)
                    .shuJasaModal(shuJasaModal)
                    .shuJasaUsaha(shuJasaUsaha)
                    .totalSHU(shuAnggota)
                    .simpanan(null)
                    .createdAt(now)
                    .updatedAt(now)
                    .build();

            alokasiList.add(alokasi);
        }

        alokasiSHURepository.saveAll(alokasiList);

        long sisaPembulatan = totalSHU - (totalJasaModalDibagikan + totalJasaUsahaDibagikan);
        periode.setStatus("DIHITUNG");
        periode.setSisaPembulatan(sisaPembulatan);
        periode.setUpdatedAt(now);
        periodeTutupBukuRepository.save(periode);

        return getDetailPeriode(periode.getId(), null, null, null);
    }

    @Override
    @Transactional(readOnly = true)
    public DetailPeriodeResponse getDetailPeriode(String id, String search, String sortBy, String sortDir) {
        PeriodeTutupBuku periode = periodeTutupBukuRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Periode tutup buku dengan ID " + id + " tidak ditemukan"));

        List<AlokasiSHU> alokasiList = alokasiSHURepository.findByPeriode_Id(id);

        long totalJasaModal = 0L;
        long totalJasaUsaha = 0L;
        long totalSHUDibagikan = 0L;
        long penerimaCount = 0L;

        for (AlokasiSHU a : alokasiList) {
            totalJasaModal += a.getShuJasaModal();
            totalJasaUsaha += a.getShuJasaUsaha();
            totalSHUDibagikan += a.getTotalSHU();
            if (a.getTotalSHU() > 0) {
                penerimaCount++;
            }
        }

        // Filtering
        List<AlokasiSHU> filtered = alokasiList;
        if (search != null && !search.isBlank()) {
            String q = search.trim().toLowerCase();
            filtered = alokasiList.stream()
                    .filter(a -> (a.getAnggota().getNama() != null && a.getAnggota().getNama().toLowerCase().contains(q))
                            || (a.getAnggota().getNomorAnggota() != null && a.getAnggota().getNomorAnggota().toLowerCase().contains(q))
                            || (a.getAnggota().getId() != null && a.getAnggota().getId().toLowerCase().contains(q)))
                    .collect(Collectors.toList());
        }

        // Sorting
        Comparator<AlokasiSHU> comparator = Comparator.comparing(AlokasiSHU::getTotalSHU);
        if ("nama".equalsIgnoreCase(sortBy)) {
            comparator = Comparator.comparing(a -> a.getAnggota().getNama() != null ? a.getAnggota().getNama() : "");
        } else if ("simpanan".equalsIgnoreCase(sortBy)) {
            comparator = Comparator.comparing(AlokasiSHU::getTotalSimpanan);
        } else if ("transaksi".equalsIgnoreCase(sortBy)) {
            comparator = Comparator.comparing(AlokasiSHU::getTotalTransaksi);
        }

        if (!"asc".equalsIgnoreCase(sortDir)) {
            comparator = comparator.reversed();
        }

        List<AlokasiSHUResponse> responseList = filtered.stream()
                .sorted(comparator)
                .map(this::mapToAlokasiResponse)
                .collect(Collectors.toList());

        return DetailPeriodeResponse.builder()
                .id(periode.getId())
                .tahun(periode.getTahun())
                .totalSHU(periode.getTotalSHU())
                .persenJasaModal(periode.getPersenJasaModal())
                .persenJasaUsaha(periode.getPersenJasaUsaha())
                .status(periode.getStatus())
                .tanggalDitetapkan(periode.getTanggalDitetapkan())
                .sisaPembulatan(periode.getSisaPembulatan())
                .totalJasaModalDibagikan(totalJasaModal)
                .totalJasaUsahaDibagikan(totalJasaUsaha)
                .totalSHUDibagikan(totalSHUDibagikan)
                .jumlahPenerima(penerimaCount)
                .alokasi(responseList)
                .build();
    }

    @Override
    @Transactional
    public PeriodeTutupBukuResponse tetapkanSHU(String id) {
        PeriodeTutupBuku periode = periodeTutupBukuRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Periode tutup buku dengan ID " + id + " tidak ditemukan"));

        if ("DRAF".equalsIgnoreCase(periode.getStatus())) {
            throw new BadRequestException("Periode belum dihitung");
        }

        if ("DITETAPKAN".equalsIgnoreCase(periode.getStatus()) || "DIBAGIKAN".equalsIgnoreCase(periode.getStatus())) {
            throw new ConflictException("Periode sudah ditetapkan atau dibagikan");
        }

        periode.setStatus("DITETAPKAN");
        periode.setTanggalDitetapkan(LocalDateTime.now());
        periode.setUpdatedAt(LocalDateTime.now());

        PeriodeTutupBuku saved = periodeTutupBukuRepository.save(periode);
        return mapToPeriodeResponse(saved);
    }

    @Override
    @Transactional
    public PeriodeTutupBukuResponse bagikanSHU(String id) {
        PeriodeTutupBuku periode = periodeTutupBukuRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Periode tutup buku dengan ID " + id + " tidak ditemukan"));

        if ("DIBAGIKAN".equalsIgnoreCase(periode.getStatus())) {
            return mapToPeriodeResponse(periode);
        }

        if (!"DITETAPKAN".equalsIgnoreCase(periode.getStatus())) {
            throw new BadRequestException("Hanya periode berstatus DITETAPKAN yang dapat dibagikan");
        }

        List<AlokasiSHU> alokasiList = alokasiSHURepository.findByPeriode_Id(id);
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        int simpananSeq = getInitialSimpananSeq();

        for (AlokasiSHU alokasi : alokasiList) {
            Anggota anggota = alokasi.getAnggota();
            boolean isKeluar = anggota != null && "KELUAR".equalsIgnoreCase(anggota.getStatusKeanggotaan());

            // Anggota KELUAR tetap tercatat di alokasi tetapi tidak dibuatkan simpanan
            if (!isKeluar && alokasi.getTotalSHU() > 0 && alokasi.getSimpanan() == null) {
                String simpananId = String.format("SMP%04d", simpananSeq++);
                Simpanan simpanan = Simpanan.builder()
                        .id(simpananId)
                        .anggota(anggota)
                        .jenisSimpanan("SUKARELA")
                        .nominal(alokasi.getTotalSHU())
                        .tanggalSetor(today)
                        .periode(null)
                        .status("AKTIF")
                        .keterangan("Pembagian SHU Tahun Buku " + periode.getTahun())
                        .alasanPembatalan(null)
                        .dibatalkanPada(null)
                        .dibatalkanOleh(null)
                        .createdAt(now)
                        .updatedAt(now)
                        .build();

                Simpanan savedSimpanan = simpananRepository.save(simpanan);
                alokasi.setSimpanan(savedSimpanan);
                alokasi.setUpdatedAt(now);
                alokasiSHURepository.save(alokasi);
            }
        }

        periode.setStatus("DIBAGIKAN");
        periode.setUpdatedAt(now);
        PeriodeTutupBuku saved = periodeTutupBukuRepository.save(periode);

        return mapToPeriodeResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RiwayatSHUAnggotaResponse> getRiwayatSHUAnggota(String anggotaId) {
        if (!anggotaRepository.existsById(anggotaId)) {
            throw new ResourceNotFoundException("Anggota dengan ID " + anggotaId + " tidak ditemukan");
        }

        List<AlokasiSHU> list = alokasiSHURepository.findByAnggotaIdAndPeriodeStatusIn(
                anggotaId, List.of("DITETAPKAN", "DIBAGIKAN")
        );

        return list.stream().map(a -> RiwayatSHUAnggotaResponse.builder()
                .id(a.getId())
                .periodeId(a.getPeriode().getId())
                .tahun(a.getPeriode().getTahun())
                .totalSimpanan(a.getTotalSimpanan())
                .totalTransaksi(a.getTotalTransaksi())
                .shuJasaModal(a.getShuJasaModal())
                .shuJasaUsaha(a.getShuJasaUsaha())
                .totalSHU(a.getTotalSHU())
                .statusPeriode(a.getPeriode().getStatus())
                .simpananId(a.getSimpanan() != null ? a.getSimpanan().getId() : null)
                .build()
        ).collect(Collectors.toList());
    }

    private synchronized String generateNextPeriodeId() {
        List<String> ids = periodeTutupBukuRepository.findLatestPeriodeIds();
        int maxId = 0;
        for (String id : ids) {
            if (id != null && id.startsWith("TBK")) {
                try {
                    int num = Integer.parseInt(id.substring(3));
                    if (num > maxId) maxId = num;
                } catch (NumberFormatException ignored) {}
            }
        }
        return String.format("TBK%04d", maxId + 1);
    }

    private synchronized int getInitialAlokasiSeq() {
        List<String> ids = alokasiSHURepository.findLatestAlokasiIds();
        int maxId = 0;
        for (String id : ids) {
            if (id != null && id.startsWith("SHU")) {
                try {
                    int num = Integer.parseInt(id.substring(3));
                    if (num > maxId) maxId = num;
                } catch (NumberFormatException ignored) {}
            }
        }
        return maxId + 1;
    }

    private synchronized int getInitialSimpananSeq() {
        List<String> ids = simpananRepository.findLatestSimpananIds();
        int maxId = 0;
        for (String id : ids) {
            if (id != null && id.startsWith("SMP")) {
                try {
                    int num = Integer.parseInt(id.substring(3));
                    if (num > maxId) maxId = num;
                } catch (NumberFormatException ignored) {}
            }
        }
        return maxId + 1;
    }

    private PeriodeTutupBukuResponse mapToPeriodeResponse(PeriodeTutupBuku p) {
        long penerima = alokasiSHURepository.countByPeriode_IdAndTotalSHUGreaterThan(p.getId(), 0L);
        return PeriodeTutupBukuResponse.builder()
                .id(p.getId())
                .tahun(p.getTahun())
                .totalSHU(p.getTotalSHU())
                .persenJasaModal(p.getPersenJasaModal())
                .persenJasaUsaha(p.getPersenJasaUsaha())
                .status(p.getStatus())
                .tanggalDitetapkan(p.getTanggalDitetapkan())
                .sisaPembulatan(p.getSisaPembulatan())
                .jumlahAnggotaPenerima(penerima)
                .createdAt(p.getCreatedAt())
                .build();
    }

    private AlokasiSHUResponse mapToAlokasiResponse(AlokasiSHU a) {
        return AlokasiSHUResponse.builder()
                .id(a.getId())
                .anggotaId(a.getAnggota() != null ? a.getAnggota().getId() : null)
                .nomorAnggota(a.getAnggota() != null ? a.getAnggota().getNomorAnggota() : null)
                .namaAnggota(a.getAnggota() != null ? a.getAnggota().getNama() : null)
                .statusAnggota(a.getAnggota() != null ? a.getAnggota().getStatusKeanggotaan() : null)
                .totalSimpanan(a.getTotalSimpanan())
                .totalTransaksi(a.getTotalTransaksi())
                .shuJasaModal(a.getShuJasaModal())
                .shuJasaUsaha(a.getShuJasaUsaha())
                .totalSHU(a.getTotalSHU())
                .simpananId(a.getSimpanan() != null ? a.getSimpanan().getId() : null)
                .build();
    }
}
