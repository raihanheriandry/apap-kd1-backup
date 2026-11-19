package apap.tk.c01.kd1.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DebitSukarelaRequest {

    @NotNull(message = "Nominal debit wajib diisi")
    @Min(value = 1, message = "Nominal debit harus lebih dari 0")
    private Long nominal;

    @NotBlank(message = "Referensi ID wajib diisi")
    private String referensiId;

    private String keterangan;
}
