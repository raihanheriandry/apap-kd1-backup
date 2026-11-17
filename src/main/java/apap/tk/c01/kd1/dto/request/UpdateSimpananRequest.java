package apap.tk.c01.kd1.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateSimpananRequest {

    private Long nominal;
    private LocalDate tanggalSetor;
    private String periode;
    private String keterangan;
}
