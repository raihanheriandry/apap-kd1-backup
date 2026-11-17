package apap.tk.c01.kd1.service.impl;

import apap.tk.c01.kd1.dto.request.CreateAkunRequest;
import apap.tk.c01.kd1.dto.request.UpdateAkunRequest;
import apap.tk.c01.kd1.dto.response.AkunResponse;
import apap.tk.c01.kd1.exception.BadRequestException;
import apap.tk.c01.kd1.exception.ResourceNotFoundException;
import apap.tk.c01.kd1.model.Akun;
import apap.tk.c01.kd1.model.Anggota;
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
            throw new BadRequestException("Role ADMIN hanya dapat dibuat oleh sistem");
        }

        if (request.getUsername() == null || request.getUsername().isBlank()) {
            throw new BadRequestException("Username wajib diisi");
        }

        if (akunRepository.existsByUsername(request.getUsername().trim())) {
            throw new BadRequestException("Username '" + request.getUsername().trim() + "' sudah terdaftar");
        }

        if (request.getPassword() == null || request.getPassword().length() < 8) {
            throw new BadRequestException("Password minimal 8 karakter");
        }

        if (request.getRole() == Role.ADMIN || request.getRole() == Role.PENGURUS) {
            if ((request.getAnggotaId() != null && !request.getAnggotaId().isBlank())
                    || (request.getGeraiId() != null && !request.getGeraiId().isBlank())
                    || (request.getGudangId() != null && !request.getGudangId().isBlank())) {
                throw new BadRequestException("Role " + request.getRole() + " tidak boleh mengisi anggotaId, geraiId, maupun gudangId");
            }
        }

        if (request.getRole() == Role.ANGGOTA) {
            if (request.getAnggotaId() == null || request.getAnggotaId().isBlank()) {
                throw new BadRequestException("Akun dengan role ANGGOTA wajib menyertakan anggotaId");
            }
            Anggota anggota = anggotaRepository.findById(request.getAnggotaId().trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Anggota dengan ID " + request.getAnggotaId() + " tidak ditemukan"));

            if ("DITOLAK".equalsIgnoreCase(anggota.getStatusKeanggotaan()) || "KELUAR".equalsIgnoreCase(anggota.getStatusKeanggotaan())) {
                throw new BadRequestException("Anggota berstatus " + anggota.getStatusKeanggotaan() + " tidak dapat dibuatkan akun");
            }

            if (akunRepository.existsByAnggotaId(request.getAnggotaId().trim())) {
                throw new BadRequestException("Anggota ini sudah memiliki akun terdaftar");
            }
        }

        if (request.getRole() == Role.KASIR) {
            if (request.getGeraiId() == null || request.getGeraiId().isBlank()) {
                throw new BadRequestException("Akun dengan role KASIR wajib menyertakan geraiId");
            }
        }

        if (request.getRole() == Role.PETUGAS_GUDANG) {
            if (request.getGudangId() == null || request.getGudangId().isBlank()) {
                throw new BadRequestException("Akun dengan role PETUGAS_GUDANG wajib menyertakan gudangId");
            }
        }

        Integer maxId = akunRepository.findMaxIdNumber();
        int nextId = (maxId != null ? maxId : 0) + 1;
        String id = String.format("AKN%04d", nextId);

        Akun akun = Akun.builder()
                .id(id)
                .username(request.getUsername().trim())
                .password(passwordEncoder.encode(request.getPassword()))
                .nama(request.getNama().trim())
                .role(request.getRole())
                .anggotaId(request.getRole() == Role.ANGGOTA ? request.getAnggotaId().trim() : null)
                .geraiId(request.getRole() == Role.KASIR ? request.getGeraiId().trim() : null)
                .gudangId(request.getRole() == Role.PETUGAS_GUDANG ? request.getGudangId().trim() : null)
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
