package apap.tk.c01.kd1.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "periode_tutup_buku", indexes = {
        @Index(name = "idx_tutup_buku_tahun", columnList = "tahun", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PeriodeTutupBuku {

    @Id
    @Column(name = "id", length = 32, nullable = false)
    private String id; // TBKxxxx

    @Column(name = "tahun", nullable = false, unique = true)
    private Integer tahun;

    @Column(name = "total_shu", nullable = false)
    private Long totalSHU;

    @Column(name = "persen_jasa_modal", nullable = false)
    private Integer persenJasaModal;

    @Column(name = "persen_jasa_usaha", nullable = false)
    private Integer persenJasaUsaha;

    @Builder.Default
    @Column(name = "status", length = 20, nullable = false)
    private String status = "DRAF"; // DRAF, DIHITUNG, DITETAPKAN, DIBAGIKAN

    @Column(name = "tanggal_ditetapkan")
    private LocalDateTime tanggalDitetapkan;

    @Builder.Default
    @Column(name = "sisa_pembulatan", nullable = false)
    private Long sisaPembulatan = 0L;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
