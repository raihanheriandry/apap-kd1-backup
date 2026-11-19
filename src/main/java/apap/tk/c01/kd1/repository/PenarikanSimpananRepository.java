package apap.tk.c01.kd1.repository;

import apap.tk.c01.kd1.model.PenarikanSimpanan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PenarikanSimpananRepository extends JpaRepository<PenarikanSimpanan, String>, JpaSpecificationExecutor<PenarikanSimpanan> {

    Optional<PenarikanSimpanan> findByReferensiId(String referensiId);

    @Query("SELECT p.id FROM PenarikanSimpanan p WHERE p.id LIKE 'TRK%' ORDER BY p.id DESC")
    List<String> findLatestPenarikanIds();

    @Query("SELECT COALESCE(SUM(p.nominal), 0) FROM PenarikanSimpanan p WHERE p.anggota.id = :anggotaId AND p.status = 'BERHASIL'")
    Long sumPenarikanBerhasilByAnggotaId(@Param("anggotaId") String anggotaId);

    @Query("SELECT COALESCE(SUM(p.nominal), 0) FROM PenarikanSimpanan p WHERE p.anggota.id = :anggotaId AND p.status = 'BERHASIL' AND p.tanggal <= :cutoff")
    Long sumPenarikanBerhasilByAnggotaIdUntilCutoff(@Param("anggotaId") String anggotaId, @Param("cutoff") LocalDateTime cutoff);

    List<PenarikanSimpanan> findByAnggota_IdOrderByTanggalDesc(String anggotaId);
}
