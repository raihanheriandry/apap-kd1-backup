package apap.tk.c01.kd1.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class Kd5RingkasanAnggotaResponse {

    private Object plafon;
    private Long jumlahTagihanTerbuka;
    private Double totalSisaTagihan;
    private Long jumlahTagihanJatuhTempo;
    private Double totalKlaimBelumDitagih;
}
