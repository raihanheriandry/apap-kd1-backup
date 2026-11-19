package apap.tk.c01.kd1.dto.response;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DetailPeriodeResponse {
    private String id;
    private Integer tahun;
    private Long totalSHU;
    private Integer persenJasaModal;
    private Integer persenJasaUsaha;
    private String status;
    private LocalDateTime tanggalDitetapkan;
    private Long sisaPembulatan;
    private Long totalJasaModalDibagikan;
    private Long totalJasaUsahaDibagikan;
    private Long totalSHUDibagikan;
    private Long jumlahPenerima;
    private List<AlokasiSHUResponse> alokasi;
}
