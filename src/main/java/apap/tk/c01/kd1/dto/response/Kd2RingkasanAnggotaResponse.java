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
public class Kd2RingkasanAnggotaResponse {

    private Object plafon;
    private Long jumlahPinjamanBerjalan;
    private Long totalSisaPokok;
    private Long jumlahPengajuanDiajukan;
    private Long jumlahAngsuranJatuhTempo;
}
