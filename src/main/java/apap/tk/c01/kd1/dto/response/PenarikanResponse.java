package apap.tk.c01.kd1.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PenarikanResponse {
    private String id;
    private String anggotaId;
    private String nomorAnggota;
    private String namaAnggota;
    private Long nominal;
    private LocalDateTime tanggal;
    private String sumber;
    private String referensiId;
    private String keterangan;
    private String status;
    private String alasanBatal;
    private LocalDateTime createdAt;
}
