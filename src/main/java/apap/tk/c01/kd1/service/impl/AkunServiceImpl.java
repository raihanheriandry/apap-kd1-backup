package apap.tk.c01.kd1.service.impl;

import apap.tk.c01.kd1.dto.request.CreateAkunRequest;
import apap.tk.c01.kd1.dto.request.UpdateAkunRequest;
import apap.tk.c01.kd1.dto.response.AkunResponse;
import apap.tk.c01.kd1.exception.BadRequestException;
import apap.tk.c01.kd1.exception.ResourceNotFoundException;
import apap.tk.c01.kd1.model.Akun;
import apap.tk.c01.kd1.model.Role;
import apap.tk.c01.kd1.repository.AkunRepository;
import apap.tk.c01.kd1.repository.AnggotaRepository;
import apap.tk.c01.kd1.service.AkunService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class AkunServiceImpl implements AkunService {

    private final AkunRepository akunRepository;
    private final AnggotaRepository anggotaRepository;
    private final PasswordEncoder passwordEncoder;

    public AkunServiceImpl(
            AkunRepository akunRepository,
            AnggotaRepository anggotaRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.akunRepository = akunRepository;
        this.anggotaRepository = anggotaRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AkunResponse> getAllAkun(Role role, Boolean isAktif) {
        return akunRepository.findFiltered(role, isAktif).stream()
                .map(AkunResponse::fromEntity)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public AkunResponse getAkunById(String id) {
        Akun akun = akunRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Akun dengan ID " + id + " tidak ditemukan"));
        return AkunResponse.fromEntity(akun);
    }

    @Override
    @Transactional
    public AkunResponse createAkun(CreateAkunRequest request) {
        if (request.getRole() == Role.ADMIN) {
            throw new BadRequestException("Pembuatan akun dengan role ADMIN tidak diizinkan melalui endpoint ini");
        }

        if (akunRepository.existsByUsername(request.getUsername())) {
            throw new BadRequestException("Username '" + request.getUsername() + "' sudah terdaftar");
        }

        if (request.getRole() == Role.ANGGOTA) {
            if (request.getAnggotaId() == null || request.getAnggotaId().isBlank()) {
                throw new BadRequestException("Akun dengan role ANGGOTA wajib menyertakan anggotaId");
            }
            if (!anggotaRepository.existsById(request.getAnggotaId())) {
                throw new ResourceNotFoundException("Anggota dengan ID " + request.getAnggotaId() + " tidak ditemukan");
            }
        }

        Integer maxId = akunRepository.findMaxIdNumber();
        int nextId = (maxId != null ? maxId : 0) + 1;
        String id = String.format("AKN%04d", nextId);

        Akun akun = Akun.builder()
                .id(id)
                .username(request.getUsername())
                .password(passwordEncoder.encode(request.getPassword()))
                .nama(request.getNama())
                .role(request.getRole())
                .anggotaId(request.getRole() == Role.ANGGOTA ? request.getAnggotaId() : null)
                .geraiId(request.getRole() == Role.KASIR ? request.getGeraiId() : null)
                .gudangId(request.getRole() == Role.PETUGAS_GUDANG ? request.getGudangId() : null)
                .isAktif(true)
                .build();

        Akun saved = akunRepository.save(akun);
        return AkunResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public AkunResponse updateAkun(String id, UpdateAkunRequest request) {
        Akun akun = akunRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Akun dengan ID " + id + " tidak ditemukan"));

        if (request.getNama() != null && !request.getNama().isBlank()) {
            akun.setNama(request.getNama());
        }

        if (request.getPassword() != null && !request.getPassword().isBlank()) {
            akun.setPassword(passwordEncoder.encode(request.getPassword()));
        }

        if (request.getIsAktif() != null) {
            akun.setIsAktif(request.getIsAktif());
        }

        if (request.getGeraiId() != null) {
            akun.setGeraiId(request.getGeraiId());
        }

        if (request.getGudangId() != null) {
            akun.setGudangId(request.getGudangId());
        }

        Akun updated = akunRepository.save(akun);
        return AkunResponse.fromEntity(updated);
    }

    @Override
    @Transactional
    public void deleteAkun(String id) {
        Akun akun = akunRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Akun dengan ID " + id + " tidak ditemukan"));

        akun.setIsAktif(false);
        akunRepository.save(akun);
    }
}
