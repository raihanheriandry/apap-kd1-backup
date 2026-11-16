package apap.tk.c01.kd1.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdatePasswordRequest {

    @NotBlank(message = "Password lama wajib diisi")
    private String passwordLama;

    @NotBlank(message = "Password baru wajib diisi")
    private String passwordBaru;
}
