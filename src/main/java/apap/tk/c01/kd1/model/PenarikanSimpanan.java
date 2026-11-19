package apap.tk.c01.kd1.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "penarikan_simpanan", indexes = {
        @Index(name = "idx_penarikan_anggota", columnList = "anggota_id"),
        @Index(name = "idx_penarikan_referensi", columnList = "referensi_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PenarikanSimpanan {

    @Id
    @Column(name = "id", length = 32, nullable = false)
    private String id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "anggota_id", nullable = false)
    private Anggota anggota;

    @Column(name = "nominal", nullable = false)
    private Long nominal;

    @Column(name = "tanggal", nullable = false)
    private LocalDateTime tanggal;

    @Column(name = "sumber", length = 20, nullable = false)
    private String sumber; // MANUAL, LAYANAN

    @Column(name = "referensi_id", length = 100)
    private String referensiId;

    @Column(name = "keterangan", columnDefinition = "TEXT")
    private String keterangan;

    @Builder.Default
    @Column(name = "status", length = 20, nullable = false)
    private String status = "BERHASIL"; // BERHASIL, DIBATALKAN

    @Column(name = "alasan_batal", columnDefinition = "TEXT")
    private String alasanBatal;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
