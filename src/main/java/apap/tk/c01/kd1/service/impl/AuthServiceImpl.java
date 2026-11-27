package apap.tk.c01.kd1.service.impl;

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
import apap.tk.c01.kd1.repository.AkunRepository;
import apap.tk.c01.kd1.service.AuthService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthServiceImpl implements AuthService {

    private final AkunRepository akunRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthServiceImpl(
            AkunRepository akunRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider
    ) {
        this.akunRepository = akunRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Override
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        Akun akun = akunRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new UnauthorizedException("Username atau password salah"));

        if (Boolean.FALSE.equals(akun.getIsAktif())) {
            throw new ForbiddenException("Akun tidak aktif");
        }

        if (!passwordEncoder.matches(request.getPassword(), akun.getPassword())) {
            throw new UnauthorizedException("Username atau password salah");
        }

        String token = jwtTokenProvider.generateToken(akun);

        return LoginResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .expiresIn(JwtTokenProvider.TOKEN_EXPIRATION.toSeconds())
                .user(AkunResponse.fromEntity(akun))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public AkunResponse getProfile(String akunId) {
        Akun akun = akunRepository.findById(akunId)
                .orElseThrow(() -> new ResourceNotFoundException("Akun tidak ditemukan"));
        return AkunResponse.fromEntity(akun);
    }

    @Override
    @Transactional
    public void updatePassword(String akunId, UpdatePasswordRequest request) {
        Akun akun = akunRepository.findById(akunId)
                .orElseThrow(() -> new ResourceNotFoundException("Akun tidak ditemukan"));

        if (!passwordEncoder.matches(request.getPasswordLama(), akun.getPassword())) {
            throw new BadRequestException("Password lama yang Anda masukkan tidak sesuai");
        }

        if (request.getPasswordBaru() == null || request.getPasswordBaru().length() < 8) {
            throw new BadRequestException("Password baru minimal 8 karakter");
        }

        if (request.getPasswordBaru().equals(request.getPasswordLama()) ||
                passwordEncoder.matches(request.getPasswordBaru(), akun.getPassword())) {
            throw new BadRequestException("Password baru harus berbeda dari password lama");
        }

        akun.setPassword(passwordEncoder.encode(request.getPasswordBaru()));
        akunRepository.save(akun);
    }
}
