package apap.tk.c01.kd1.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "alokasi_shu",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_periode_anggota", columnNames = {"periode_id", "anggota_id"})
        },
        indexes = {
                @Index(name = "idx_alokasi_periode", columnList = "periode_id"),
                @Index(name = "idx_alokasi_anggota", columnList = "anggota_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AlokasiSHU {

    @Id
    @Column(name = "id", length = 32, nullable = false)
    private String id; // SHUxxxx

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "periode_id", nullable = false)
    private PeriodeTutupBuku periode;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "anggota_id", nullable = false)
    private Anggota anggota;

    @Builder.Default
    @Column(name = "total_simpanan", nullable = false)
    private Long totalSimpanan = 0L;

    @Builder.Default
    @Column(name = "total_transaksi", nullable = false)
    private Long totalTransaksi = 0L;

    @Builder.Default
    @Column(name = "shu_jasa_modal", nullable = false)
    private Long shuJasaModal = 0L;

    @Builder.Default
    @Column(name = "shu_jasa_usaha", nullable = false)
    private Long shuJasaUsaha = 0L;

    @Builder.Default
    @Column(name = "total_shu", nullable = false)
    private Long totalSHU = 0L;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "simpanan_id")
    private Simpanan simpanan;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
