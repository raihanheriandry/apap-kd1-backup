package apap.tk.c01.kd1.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreatePeriodeTutupBukuRequest {

    @NotNull(message = "Tahun buku wajib diisi")
    private Integer tahun;

    @NotNull(message = "Total SHU wajib diisi")
    @Min(value = 1, message = "Total SHU harus lebih dari 0")
    private Long totalSHU;

    @NotNull(message = "Persen jasa modal wajib diisi")
    @Min(value = 0, message = "Persen jasa modal minimal 0")
    @Max(value = 100, message = "Persen jasa modal maksimal 100")
    private Integer persenJasaModal;

    @NotNull(message = "Persen jasa usaha wajib diisi")
    @Min(value = 0, message = "Persen jasa usaha minimal 0")
    @Max(value = 100, message = "Persen jasa usaha maksimal 100")
    private Integer persenJasaUsaha;
}
