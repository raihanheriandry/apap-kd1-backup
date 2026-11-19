package apap.tk.c01.kd1.repository;

import apap.tk.c01.kd1.model.PeriodeTutupBuku;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PeriodeTutupBukuRepository extends JpaRepository<PeriodeTutupBuku, String> {

    Optional<PeriodeTutupBuku> findByTahun(Integer tahun);

    List<PeriodeTutupBuku> findAllByOrderByTahunDesc();

    @Query("SELECT p.id FROM PeriodeTutupBuku p WHERE p.id LIKE 'TBK%' ORDER BY p.id DESC")
    List<String> findLatestPeriodeIds();
}
