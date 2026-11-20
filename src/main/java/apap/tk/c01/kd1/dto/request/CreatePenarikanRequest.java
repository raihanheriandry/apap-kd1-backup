package apap.tk.c01.kd1.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreatePenarikanRequest {

    @NotBlank(message = "Anggota ID wajib diisi")
    private String anggotaId;

    @NotNull(message = "Nominal penarikan wajib diisi")
    @Min(value = 1, message = "Nominal penarikan harus lebih dari 0")
    private Long nominal;

    @JsonFormat(pattern = "yyyy-MM-dd['T'][ ]HH:mm[:ss]")
    private LocalDateTime tanggal;

    private String keterangan;
}
