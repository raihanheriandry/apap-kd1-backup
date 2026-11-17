package apap.tk.c01.kd1.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatalSimpananRequest {

    private String alasanPembatalan;
    private String alasan;

    public String getEffectiveAlasan() {
        if (alasanPembatalan != null && !alasanPembatalan.isBlank()) {
            return alasanPembatalan.trim();
        }
        if (alasan != null && !alasan.isBlank()) {
            return alasan.trim();
        }
        return null;
    }
}
