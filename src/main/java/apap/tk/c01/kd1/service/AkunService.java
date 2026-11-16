package apap.tk.c01.kd1.service;

import apap.tk.c01.kd1.dto.request.CreateAkunRequest;
import apap.tk.c01.kd1.dto.request.UpdateAkunRequest;
import apap.tk.c01.kd1.dto.response.AkunResponse;
import apap.tk.c01.kd1.model.Role;

import java.util.List;

public interface AkunService {
    List<AkunResponse> getAllAkun(Role role, Boolean isAktif);
    AkunResponse getAkunById(String id);
    AkunResponse createAkun(CreateAkunRequest request);
    AkunResponse updateAkun(String id, UpdateAkunRequest request);
    void deleteAkun(String id);
}
