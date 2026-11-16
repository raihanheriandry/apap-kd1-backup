package apap.tk.c01.kd1.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrenSimpananDto {
    private String label;
    private long totalPokok;
    private long totalWajib;
    private long totalSukarela;
    private long total;
}

