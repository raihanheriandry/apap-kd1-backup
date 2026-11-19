package apap.tk.c01.kd1.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PeriodeTutupBukuResponse {
    private String id;
    private Integer tahun;
    private Long totalSHU;
    private Integer persenJasaModal;
    private Integer persenJasaUsaha;
    private String status;
    private LocalDateTime tanggalDitetapkan;
    private Long sisaPembulatan;
    private Long jumlahAnggotaPenerima;
    private LocalDateTime createdAt;
}
