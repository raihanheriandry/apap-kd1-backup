package apap.tk.c01.kd1.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DebitSukarelaResponse {
    private String penarikanId;
    private Long sisaSaldo;
    private Long nominal;
    private String referensiId;
    private String status;
}
