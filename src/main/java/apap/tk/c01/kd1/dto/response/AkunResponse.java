package apap.tk.c01.kd1.dto.response;

import apap.tk.c01.kd1.model.Akun;
import apap.tk.c01.kd1.model.Role;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AkunResponse {

    private String id;
    private String username;
    private String nama;
    private Role role;
    private String anggotaId;
    private String geraiId;
    private String gudangId;
    private Boolean isAktif;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static AkunResponse fromEntity(Akun akun) {
        if (akun == null) return null;
        return AkunResponse.builder()
                .id(akun.getId())
                .username(akun.getUsername())
                .nama(akun.getNama())
                .role(akun.getRole())
                .anggotaId(akun.getAnggotaId())
                .geraiId(akun.getGeraiId())
                .gudangId(akun.getGudangId())
                .isAktif(akun.getIsAktif())
                .createdAt(akun.getCreatedAt())
                .updatedAt(akun.getUpdatedAt())
                .build();
    }
}
