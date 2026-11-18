package apap.tk.c01.kd1.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RingkasanSimpananResponse {

    private Long totalPokok;
    private Long totalWajib;
    private Long totalSukarela;
    private Long total;
}
