package apap.tk.c01.kd1.dto.response;

import apap.tk.c01.kd1.model.Anggota;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InternalAnggotaResponse {

    private String id;
    private String nomorAnggota;
    private String nama;
    private String email;
    private String telepon;
    private String statusKeanggotaan;
    private Boolean aktif;

    public static InternalAnggotaResponse fromEntity(Anggota a) {
        if (a == null) {
            return null;
        }
        return InternalAnggotaResponse.builder()
                .id(a.getId())
                .nomorAnggota(a.getNomorAnggota())
                .nama(a.getNama())
                .email(a.getEmail())
                .telepon(a.getTelepon())
                .statusKeanggotaan(a.getStatusKeanggotaan())
                .aktif("AKTIF".equalsIgnoreCase(a.getStatusKeanggotaan()))
                .build();
    }
}
