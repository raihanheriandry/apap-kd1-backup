package apap.tk.c01.kd1.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateStatusAnggotaRequest {

    /**
     * Target status (sesuai backlog revisi): "DIBEKUKAN" or "AKTIF"
     */
    private String statusBaru;

    /**
     * Alias backward-compatible untuk statusBaru
     */
    private String status;

    /**
     * Wajib jika status baru adalah DIBEKUKAN, opsional untuk perubahan lainnya.
     */
    private String alasan;

    public String getEffectiveStatus() {
        if (statusBaru != null && !statusBaru.isBlank()) {
            return statusBaru.trim();
        }
        if (status != null && !status.isBlank()) {
            return status.trim();
        }
        return null;
    }
}

