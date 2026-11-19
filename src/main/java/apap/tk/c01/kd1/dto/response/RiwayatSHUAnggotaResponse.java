package apap.tk.c01.kd1.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RiwayatSHUAnggotaResponse {
    private String id;
    private String periodeId;
    private Integer tahun;
    private Long totalSimpanan;
    private Long totalTransaksi;
    private Long shuJasaModal;
    private Long shuJasaUsaha;
    private Long totalSHU;
    private String statusPeriode;
    private String simpananId;
}
