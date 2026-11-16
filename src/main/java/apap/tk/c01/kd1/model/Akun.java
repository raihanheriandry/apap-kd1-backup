package apap.tk.c01.kd1.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "akun")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Akun {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id; // Format: AKNxxxx

    @Column(name = "username", length = 50, unique = true, nullable = false)
    private String username;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Column(name = "password", nullable = false)
    private String password; // Hash BCrypt

    @Column(name = "nama", nullable = false)
    private String nama;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", length = 30, nullable = false)
    private Role role;

    @Column(name = "anggota_id", length = 36)
    private String anggotaId; // Diisi jika role == ANGGOTA

    @Column(name = "gerai_id", length = 36)
    private String geraiId; // Diisi jika role == KASIR

    @Column(name = "gudang_id", length = 36)
    private String gudangId; // Diisi jika role == PETUGAS_GUDANG

    @Column(name = "is_aktif", nullable = false)
    @Builder.Default
    private Boolean isAktif = true;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
