package apap.tk.c01.kd1.service;

import apap.tk.c01.kd1.config.security.JwtTokenProvider;
import apap.tk.c01.kd1.dto.request.LoginRequest;
import apap.tk.c01.kd1.dto.request.UpdatePasswordRequest;
import apap.tk.c01.kd1.dto.response.AkunResponse;
import apap.tk.c01.kd1.dto.response.LoginResponse;
import apap.tk.c01.kd1.exception.BadRequestException;
import apap.tk.c01.kd1.exception.ForbiddenException;
import apap.tk.c01.kd1.exception.ResourceNotFoundException;
import apap.tk.c01.kd1.exception.UnauthorizedException;
import apap.tk.c01.kd1.model.Akun;
import apap.tk.c01.kd1.model.Role;
import apap.tk.c01.kd1.repository.AkunRepository;
import apap.tk.c01.kd1.service.impl.AuthServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class AuthServiceTest {

    @Mock
    private AkunRepository akunRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @InjectMocks
    private AuthServiceImpl authService;

    private Akun akun;

    @BeforeEach
    void setUp() {
        akun = Akun.builder()
                .id("AKN0001")
                .username("admin")
                .password("encodedOld")
                .nama("Admin")
                .role(Role.ADMIN)
                .isAktif(true)
                .build();
    }

    @Test
    void testLogin_AllBranches() {
        LoginRequest req = new LoginRequest();
        req.setUsername("missing");
        req.setPassword("pass");
        when(akunRepository.findByUsername("missing")).thenReturn(Optional.empty());
        assertThrows(UnauthorizedException.class, () -> authService.login(req));

        req.setUsername("admin");
        akun.setIsAktif(false);
        when(akunRepository.findByUsername("admin")).thenReturn(Optional.of(akun));
        assertThrows(ForbiddenException.class, () -> authService.login(req));

        akun.setIsAktif(true);
        when(passwordEncoder.matches("pass", "encodedOld")).thenReturn(false);
        assertThrows(UnauthorizedException.class, () -> authService.login(req));

        when(passwordEncoder.matches("pass", "encodedOld")).thenReturn(true);
        when(jwtTokenProvider.generateToken(akun)).thenReturn("jwt-token");
        LoginResponse res = authService.login(req);
        assertEquals("jwt-token", res.getToken());
        assertEquals("Bearer", res.getTokenType());
    }

    @Test
    void testGetProfile_AllBranches() {
        when(akunRepository.findById("MISSING")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> authService.getProfile("MISSING"));

        when(akunRepository.findById("AKN0001")).thenReturn(Optional.of(akun));
        AkunResponse profile = authService.getProfile("AKN0001");
        assertEquals("AKN0001", profile.getId());
    }

    @Test
    void testUpdatePassword_AllBranches() {
        when(akunRepository.findById("MISSING")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> authService.updatePassword("MISSING", new UpdatePasswordRequest()));

        when(akunRepository.findById("AKN0001")).thenReturn(Optional.of(akun));
        UpdatePasswordRequest req = new UpdatePasswordRequest();
        req.setPasswordLama("wrongOld");
        req.setPasswordBaru("newPassword123");
        when(passwordEncoder.matches("wrongOld", "encodedOld")).thenReturn(false);
        assertThrows(BadRequestException.class, () -> authService.updatePassword("AKN0001", req));

        // Null and short new password
        req.setPasswordLama("oldPass123");
        when(passwordEncoder.matches("oldPass123", "encodedOld")).thenReturn(true);
        req.setPasswordBaru(null);
        assertThrows(BadRequestException.class, () -> authService.updatePassword("AKN0001", req));
        req.setPasswordBaru("short");
        assertThrows(BadRequestException.class, () -> authService.updatePassword("AKN0001", req));

        // Same as old plain
        req.setPasswordBaru("oldPass123");
        assertThrows(BadRequestException.class, () -> authService.updatePassword("AKN0001", req));

        // Different string but matches encoded old
        req.setPasswordBaru("differentSameHash");
        when(passwordEncoder.matches("differentSameHash", "encodedOld")).thenReturn(true);
        assertThrows(BadRequestException.class, () -> authService.updatePassword("AKN0001", req));

        // Success
        req.setPasswordBaru("brandNewPass123");
        when(passwordEncoder.matches("brandNewPass123", "encodedOld")).thenReturn(false);
        when(passwordEncoder.encode("brandNewPass123")).thenReturn("encodedNew");
        authService.updatePassword("AKN0001", req);
        verify(akunRepository).save(akun);
        assertEquals("encodedNew", akun.getPassword());
    }
}
