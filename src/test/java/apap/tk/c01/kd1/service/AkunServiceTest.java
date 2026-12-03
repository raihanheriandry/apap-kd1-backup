package apap.tk.c01.kd1.service;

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
import apap.tk.c01.kd1.service.impl.AkunServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class AkunServiceTest {

    @Mock
    private AkunRepository akunRepository;

    @Mock
    private AnggotaRepository anggotaRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private ExternalClientService externalClientService;

    @InjectMocks
    private AkunServiceImpl akunService;

    private Akun akunAdmin;
    private Akun akunAnggota;
    private Anggota anggota;

    @BeforeEach
    void setUp() {
        akunAdmin = Akun.builder()
                .id("AKN0001")
                .username("admin")
                .nama("Administrator")
                .role(Role.ADMIN)
                .isAktif(true)
                .build();

        akunAnggota = Akun.builder()
                .id("AKN0002")
                .username("budi")
                .nama("Budi Santoso")
                .role(Role.ANGGOTA)
                .anggotaId("ANG0001")
                .isAktif(true)
                .build();

        anggota = Anggota.builder()
                .id("ANG0001")
                .nomorAnggota("AGT001")
                .nama("Budi Santoso")
                .statusKeanggotaan("AKTIF")
                .build();
    }

    @Test
    @DisplayName("getAllAkun & getAkunById")
    void testGetAkun() {
        when(akunRepository.findFiltered(Role.ADMIN, true)).thenReturn(List.of(akunAdmin));
        List<AkunResponse> list = akunService.getAllAkun(Role.ADMIN, true);
        assertEquals(1, list.size());

        when(akunRepository.findById("AKN0001")).thenReturn(Optional.of(akunAdmin));
        AkunResponse found = akunService.getAkunById("AKN0001");
        assertEquals("AKN0001", found.getId());

        when(akunRepository.findById("AKN9999")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> akunService.getAkunById("AKN9999"));
    }

    @Test
    @DisplayName("createAkun: Ditolak jika membuat role ADMIN via API")
    void testCreateAkun_AdminRejected() {
        CreateAkunRequest req = new CreateAkunRequest();
        req.setUsername("superadmin");
        req.setPassword("password123");
        req.setNama("Admin Barusan");
        req.setRole(Role.ADMIN);

        assertThrows(BadRequestException.class, () -> akunService.createAkun(req));
    }

    @Test
    @DisplayName("createAkun: Validasi username blank atau sudah terdaftar")
    void testCreateAkun_UsernameValidation() {
        CreateAkunRequest req = new CreateAkunRequest();
        req.setUsername("");
        req.setPassword("password123");
        req.setRole(Role.PENGURUS);
        assertThrows(BadRequestException.class, () -> akunService.createAkun(req));

        req.setUsername("admin");
        when(akunRepository.existsByUsername("admin")).thenReturn(true);
        assertThrows(BadRequestException.class, () -> akunService.createAkun(req));
    }

    @Test
    @DisplayName("createAkun: Role ANGGOTA validasi sukses dan gagal")
    void testCreateAkun_RoleAnggota() {
        CreateAkunRequest req = new CreateAkunRequest();
        req.setUsername("budi.anggota");
        req.setPassword("password123");
        req.setNama("Budi Santoso");
        req.setRole(Role.ANGGOTA);
        req.setAnggotaId("ANG0001");

        when(akunRepository.existsByUsername("budi.anggota")).thenReturn(false);
        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(anggota));
        when(akunRepository.existsByAnggotaId("ANG0001")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("hashedPass");
        when(akunRepository.findMaxIdNumber()).thenReturn(5);
        when(akunRepository.save(any(Akun.class))).thenAnswer(i -> i.getArgument(0));

        AkunResponse created = akunService.createAkun(req);
        assertNotNull(created);
        assertEquals("AKN0006", created.getId());
        assertEquals("budi.anggota", created.getUsername());
    }

    @Test
    @DisplayName("createAkun: Role KASIR dan PETUGAS_GUDANG memvalidasi gerai/gudang ke KD3/KD4")
    void testCreateAkun_KasirAndGudang() {
        // KASIR
        CreateAkunRequest reqKasir = new CreateAkunRequest();
        reqKasir.setUsername("kasir1");
        reqKasir.setPassword("password123");
        reqKasir.setNama("Kasir Gerai");
        reqKasir.setRole(Role.KASIR);
        reqKasir.setGeraiId("GR001");

        when(akunRepository.existsByUsername("kasir1")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("hashedPass");
        when(akunRepository.findMaxIdNumber()).thenReturn(10);
        when(akunRepository.save(any(Akun.class))).thenAnswer(i -> i.getArgument(0));

        AkunResponse createdKasir = akunService.createAkun(reqKasir);
        assertNotNull(createdKasir);
        verify(externalClientService, times(1)).validateGerai("GR001");

        // PETUGAS_GUDANG
        CreateAkunRequest reqGudang = new CreateAkunRequest();
        reqGudang.setUsername("gudang1");
        reqGudang.setPassword("password123");
        reqGudang.setNama("Petugas Gudang");
        reqGudang.setRole(Role.PETUGAS_GUDANG);
        reqGudang.setGudangId("GD001");

        when(akunRepository.existsByUsername("gudang1")).thenReturn(false);
        AkunResponse createdGudang = akunService.createAkun(reqGudang);
        assertNotNull(createdGudang);
        verify(externalClientService, times(1)).validateGudang("GD001");

        // Validasi KASIR tanpa geraiId
        reqKasir.setGeraiId(null);
        assertThrows(BadRequestException.class, () -> akunService.createAkun(reqKasir));

        // Validasi PETUGAS_GUDANG tanpa gudangId
        reqGudang.setGudangId(null);
        assertThrows(BadRequestException.class, () -> akunService.createAkun(reqGudang));
    }

    @Test
    @DisplayName("updateAkun & deleteAkun: Validasi role untuk geraiId/gudangId dan status KELUAR")
    void testUpdateAndDeleteAkun() {
        when(akunRepository.findById("AKN0002")).thenReturn(Optional.of(akunAnggota));
        when(akunRepository.save(any(Akun.class))).thenAnswer(i -> i.getArgument(0));
        when(passwordEncoder.encode("newpass123")).thenReturn("hashedNewPass");

        // Update nama & password untuk ANGGOTA -> sukses
        UpdateAkunRequest updateAnggotaReq = new UpdateAkunRequest();
        updateAnggotaReq.setNama("Budi Santoso S.Kom");
        updateAnggotaReq.setPassword("newpass123");
        AkunResponse updated = akunService.updateAkun("AKN0002", updateAnggotaReq);
        assertEquals("Budi Santoso S.Kom", updated.getNama());

        // Role ANGGOTA tidak boleh mengisi geraiId atau gudangId -> BadRequestException
        UpdateAkunRequest invalidGeraiReq = new UpdateAkunRequest();
        invalidGeraiReq.setGeraiId("GRI0002");
        assertThrows(BadRequestException.class, () -> akunService.updateAkun("AKN0002", invalidGeraiReq));

        UpdateAkunRequest invalidGudangReq = new UpdateAkunRequest();
        invalidGudangReq.setGudangId("GUD0002");
        assertThrows(BadRequestException.class, () -> akunService.updateAkun("AKN0002", invalidGudangReq));

        // Update geraiId khusus KASIR -> memvalidasi ke KD3
        Akun akunKasir = Akun.builder().id("AKN0003").username("kasir1").nama("Kasir 1").role(Role.KASIR).geraiId("GRI0001").isAktif(true).build();
        when(akunRepository.findById("AKN0003")).thenReturn(Optional.of(akunKasir));
        UpdateAkunRequest kasirReq = new UpdateAkunRequest();
        kasirReq.setGeraiId("GRI0002");
        akunService.updateAkun("AKN0003", kasirReq);
        verify(externalClientService, times(1)).validateGerai("GRI0002");

        // Update gudangId khusus PETUGAS_GUDANG -> memvalidasi ke KD4
        Akun akunGudang = Akun.builder().id("AKN0004").username("gudang1").nama("Gudang 1").role(Role.PETUGAS_GUDANG).gudangId("GUD0001").isAktif(true).build();
        when(akunRepository.findById("AKN0004")).thenReturn(Optional.of(akunGudang));
        UpdateAkunRequest gudangReq = new UpdateAkunRequest();
        gudangReq.setGudangId("GUD0002");
        akunService.updateAkun("AKN0004", gudangReq);
        verify(externalClientService, times(1)).validateGudang("GUD0002");

        // Aktivasi akun anggota yang KELUAR -> BadRequestException
        Anggota keluar = Anggota.builder().id("ANG0001").statusKeanggotaan("KELUAR").build();
        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(keluar));
        UpdateAkunRequest reaktifReq = new UpdateAkunRequest();
        reaktifReq.setIsAktif(true);
        assertThrows(BadRequestException.class, () -> akunService.updateAkun("AKN0002", reaktifReq));

        akunService.deleteAkun("AKN0002");
        assertFalse(akunAnggota.getIsAktif());
    }

    @Test
    @DisplayName("createAkun & updateAkun & deleteAkun: Remaining branch coverage")
    void testAkunRemainingBranches() {
        // createAkun: username null, password null, password < 8
        CreateAkunRequest req = new CreateAkunRequest();
        req.setRole(Role.PENGURUS);
        req.setUsername(null);
        assertThrows(BadRequestException.class, () -> akunService.createAkun(req));

        req.setUsername("pengurus1");
        when(akunRepository.existsByUsername("pengurus1")).thenReturn(false);
        req.setPassword(null);
        assertThrows(BadRequestException.class, () -> akunService.createAkun(req));
        req.setPassword("short");
        assertThrows(BadRequestException.class, () -> akunService.createAkun(req));

        // PENGURUS with anggotaId, geraiId, gudangId -> 400; blank ones -> ok
        req.setPassword("password123");
        req.setNama("Pengurus 1");
        req.setAnggotaId("ANG0001");
        assertThrows(BadRequestException.class, () -> akunService.createAkun(req));
        req.setAnggotaId("   ");
        req.setGeraiId("GR001");
        assertThrows(BadRequestException.class, () -> akunService.createAkun(req));
        req.setGeraiId("   ");
        req.setGudangId("GD001");
        assertThrows(BadRequestException.class, () -> akunService.createAkun(req));

        // PENGURUS success with blank optional IDs and null maxId
        req.setGudangId("   ");
        when(akunRepository.findMaxIdNumber()).thenReturn(null);
        when(passwordEncoder.encode("password123")).thenReturn("hash");
        when(akunRepository.save(any(Akun.class))).thenAnswer(i -> i.getArgument(0));
        AkunResponse pengRes = akunService.createAkun(req);
        assertEquals("AKN0001", pengRes.getId());

        // ANGGOTA: null/blank anggotaId, not found, DITOLAK, KELUAR, duplicate anggotaId
        CreateAkunRequest angReq = new CreateAkunRequest();
        angReq.setRole(Role.ANGGOTA);
        angReq.setUsername("ang1");
        angReq.setPassword("password123");
        angReq.setNama("Ang");
        when(akunRepository.existsByUsername("ang1")).thenReturn(false);
        angReq.setAnggotaId(null);
        assertThrows(BadRequestException.class, () -> akunService.createAkun(angReq));
        angReq.setAnggotaId("  ");
        assertThrows(BadRequestException.class, () -> akunService.createAkun(angReq));

        angReq.setAnggotaId("MISSING");
        when(anggotaRepository.findById("MISSING")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> akunService.createAkun(angReq));

        Anggota ditolak = Anggota.builder().id("ANG_D").statusKeanggotaan("DITOLAK").build();
        when(anggotaRepository.findById("ANG_D")).thenReturn(Optional.of(ditolak));
        angReq.setAnggotaId("ANG_D");
        assertThrows(BadRequestException.class, () -> akunService.createAkun(angReq));

        Anggota keluar = Anggota.builder().id("ANG_K").statusKeanggotaan("KELUAR").build();
        when(anggotaRepository.findById("ANG_K")).thenReturn(Optional.of(keluar));
        angReq.setAnggotaId("ANG_K");
        assertThrows(BadRequestException.class, () -> akunService.createAkun(angReq));

        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(anggota));
        when(akunRepository.existsByAnggotaId("ANG0001")).thenReturn(true);
        angReq.setAnggotaId("ANG0001");
        assertThrows(BadRequestException.class, () -> akunService.createAkun(angReq));

        // KASIR / PETUGAS_GUDANG with blank IDs
        CreateAkunRequest kasirBlank = new CreateAkunRequest();
        kasirBlank.setRole(Role.KASIR);
        kasirBlank.setUsername("k2");
        kasirBlank.setPassword("password123");
        kasirBlank.setGeraiId("   ");
        when(akunRepository.existsByUsername("k2")).thenReturn(false);
        assertThrows(BadRequestException.class, () -> akunService.createAkun(kasirBlank));

        CreateAkunRequest gudangBlank = new CreateAkunRequest();
        gudangBlank.setRole(Role.PETUGAS_GUDANG);
        gudangBlank.setUsername("g2");
        gudangBlank.setPassword("password123");
        gudangBlank.setGudangId("   ");
        when(akunRepository.existsByUsername("g2")).thenReturn(false);
        assertThrows(BadRequestException.class, () -> akunService.createAkun(gudangBlank));

        // updateAkun: not found, blank fields, isAktif=false, isAktif=true on ADMIN / ANGGOTA-no-id / ANGGOTA-missing / ANGGOTA-AKTIF / ANGGOTA-DITOLAK
        when(akunRepository.findById("MISSING")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> akunService.updateAkun("MISSING", new UpdateAkunRequest()));
        assertThrows(ResourceNotFoundException.class, () -> akunService.deleteAkun("MISSING"));

        when(akunRepository.findById("AKN0002")).thenReturn(Optional.of(akunAnggota));
        UpdateAkunRequest blankUpd = new UpdateAkunRequest();
        blankUpd.setNama("  ");
        blankUpd.setPassword("  ");
        blankUpd.setGeraiId("  ");
        blankUpd.setGudangId("  ");
        blankUpd.setIsAktif(false);
        assertFalse(akunService.updateAkun("AKN0002", blankUpd).getIsAktif());

        // Re-activate ANGGOTA with status AKTIF
        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(anggota));
        UpdateAkunRequest actReq = new UpdateAkunRequest();
        actReq.setIsAktif(true);
        assertTrue(akunService.updateAkun("AKN0002", actReq).getIsAktif());

        // Re-activate ANGGOTA with status DITOLAK -> 400
        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.of(ditolak));
        assertThrows(BadRequestException.class, () -> akunService.updateAkun("AKN0002", actReq));

        // Re-activate ANGGOTA when anggota entity missing
        when(anggotaRepository.findById("ANG0001")).thenReturn(Optional.empty());
        assertTrue(akunService.updateAkun("AKN0002", actReq).getIsAktif());

        // Re-activate ANGGOTA with null anggotaId and ADMIN role
        Akun angNoId = Akun.builder().id("AKN0090").role(Role.ANGGOTA).anggotaId(null).isAktif(false).build();
        when(akunRepository.findById("AKN0090")).thenReturn(Optional.of(angNoId));
        assertTrue(akunService.updateAkun("AKN0090", actReq).getIsAktif());

        when(akunRepository.findById("AKN0001")).thenReturn(Optional.of(akunAdmin));
        assertTrue(akunService.updateAkun("AKN0001", actReq).getIsAktif());
    }
}
