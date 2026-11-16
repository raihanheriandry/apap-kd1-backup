package apap.tk.c01.kd1.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateAkunRequest {

    private String nama;
    private String password; // optional: jika diisi berarti reset password
    private Boolean isAktif;
    private String geraiId;
    private String gudangId;
}
