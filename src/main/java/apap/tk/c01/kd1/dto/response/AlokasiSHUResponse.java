package apap.tk.c01.kd1.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AlokasiSHUResponse {
    private String id;
    private String anggotaId;
    private String nomorAnggota;
    private String namaAnggota;
    private String statusAnggota;
    private Long totalSimpanan;
    private Long totalTransaksi;
    private Long shuJasaModal;
    private Long shuJasaUsaha;
    private Long totalSHU;
    private String simpananId;
}
