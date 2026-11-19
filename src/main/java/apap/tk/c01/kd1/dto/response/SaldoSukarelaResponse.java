package apap.tk.c01.kd1.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SaldoSukarelaResponse {
    private String anggotaId;
    private Long totalSukarela;
    private Long totalPenarikan;
    private Long saldo;
}
