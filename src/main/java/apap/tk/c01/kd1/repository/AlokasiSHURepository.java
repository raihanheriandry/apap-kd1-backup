package apap.tk.c01.kd1.repository;

import apap.tk.c01.kd1.model.AlokasiSHU;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AlokasiSHURepository extends JpaRepository<AlokasiSHU, String> {

    List<AlokasiSHU> findByPeriode_Id(String periodeId);

    Optional<AlokasiSHU> findByPeriode_IdAndAnggota_Id(String periodeId, String anggotaId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM AlokasiSHU a WHERE a.periode.id = :periodeId")
    void deleteByPeriode_Id(@Param("periodeId") String periodeId);

    long countByPeriode_IdAndTotalSHUGreaterThan(String periodeId, Long threshold);

    @Query("SELECT a.id FROM AlokasiSHU a WHERE a.id LIKE 'SHU%' ORDER BY a.id DESC")
    List<String> findLatestAlokasiIds();

    @Query("SELECT a FROM AlokasiSHU a WHERE a.anggota.id = :anggotaId AND a.periode.status IN :statuses ORDER BY a.periode.tahun DESC")
    List<AlokasiSHU> findByAnggotaIdAndPeriodeStatusIn(
            @Param("anggotaId") String anggotaId,
            @Param("statuses") List<String> statuses
    );
}
