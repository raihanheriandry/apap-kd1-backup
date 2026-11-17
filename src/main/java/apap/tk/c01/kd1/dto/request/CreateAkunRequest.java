package apap.tk.c01.kd1.dto.request;

import apap.tk.c01.kd1.model.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateAkunRequest {

    @NotBlank(message = "Username wajib diisi")
    private String username;

    @NotBlank(message = "Password wajib diisi")
    @jakarta.validation.constraints.Size(min = 8, message = "Password minimal 8 karakter")
    private String password;

    @NotBlank(message = "Nama lengkap wajib diisi")
    private String nama;

    @NotNull(message = "Role wajib diisi")
    private Role role;

    private String anggotaId;
    private String geraiId;
    private String gudangId;
}
