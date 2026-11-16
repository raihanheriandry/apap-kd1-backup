package apap.tk.c01.kd1.controller;

import apap.tk.c01.kd1.dto.request.LoginRequest;
import apap.tk.c01.kd1.dto.request.UpdatePasswordRequest;
import apap.tk.c01.kd1.dto.response.AkunResponse;
import apap.tk.c01.kd1.dto.response.BaseResponse;
import apap.tk.c01.kd1.dto.response.LoginResponse;
import apap.tk.c01.kd1.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ResponseEntity<BaseResponse<LoginResponse>> login(@Valid @RequestBody LoginRequest request) {
        LoginResponse response = authService.login(request);
        return ResponseEntity.ok(BaseResponse.success(response, "Login berhasil"));
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<AkunResponse>> getProfile(@AuthenticationPrincipal Jwt jwt) {
        AkunResponse profile = authService.getProfile(jwt.getSubject());
        return ResponseEntity.ok(BaseResponse.success(profile, "Berhasil mengambil profil pengguna"));
    }

    @PutMapping("/password")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<Object>> updatePassword(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdatePasswordRequest request
    ) {
        authService.updatePassword(jwt.getSubject(), request);
        return ResponseEntity.ok(BaseResponse.success(null, "Password berhasil diperbarui"));
    }
}
