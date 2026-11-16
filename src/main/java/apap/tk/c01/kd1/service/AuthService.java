package apap.tk.c01.kd1.service;

import apap.tk.c01.kd1.dto.request.LoginRequest;
import apap.tk.c01.kd1.dto.request.UpdatePasswordRequest;
import apap.tk.c01.kd1.dto.response.AkunResponse;
import apap.tk.c01.kd1.dto.response.LoginResponse;

public interface AuthService {
    LoginResponse login(LoginRequest request);
    AkunResponse getProfile(String akunId);
    void updatePassword(String akunId, UpdatePasswordRequest request);
}
