package apap.tk.c01.kd1.repository;

import apap.tk.c01.kd1.model.Akun;
import apap.tk.c01.kd1.model.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AkunRepository extends JpaRepository<Akun, String> {

    Optional<Akun> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByAnggotaId(String anggotaId);

    Optional<Akun> findByAnggotaId(String anggotaId);

    @Query("SELECT a FROM Akun a WHERE " +
           "(:role IS NULL OR a.role = :role) AND " +
           "(:isAktif IS NULL OR a.isAktif = :isAktif) " +
           "ORDER BY a.createdAt DESC")
    List<Akun> findFiltered(@Param("role") Role role, @Param("isAktif") Boolean isAktif);

    @Query("SELECT MAX(CAST(SUBSTRING(a.id, 4) AS integer)) FROM Akun a WHERE a.id LIKE 'AKN%'")
    Integer findMaxIdNumber();
}
