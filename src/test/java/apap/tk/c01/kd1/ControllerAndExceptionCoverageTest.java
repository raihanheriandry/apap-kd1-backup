package apap.tk.c01.kd1;

import apap.tk.c01.kd1.controller.*;
import apap.tk.c01.kd1.dto.request.*;
import apap.tk.c01.kd1.dto.response.*;
import apap.tk.c01.kd1.exception.GlobalExceptionHandler;
import apap.tk.c01.kd1.exception.ServiceUnavailableException;
import apap.tk.c01.kd1.model.*;
import apap.tk.c01.kd1.repository.AnggotaRepository;
import apap.tk.c01.kd1.repository.SimpananRepository;
import apap.tk.c01.kd1.service.*;
import apap.tk.c01.kd1.service.impl.DashboardServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class ControllerAndExceptionCoverageTest {

    private Jwt makeJwt(String sub, String role, String anggotaId, String username) {
        Jwt.Builder builder = Jwt.withTokenValue("tok")
                .header("alg", "HS256")
                .subject(sub)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .claim("role", role);
        if (anggotaId != null) builder.claim("anggotaId", anggotaId);
        if (username != null) builder.claim("username", username);
        return builder.build();
    }

    @Test
    void testSimpananController_AllBranches() {
        SimpananService service = mock(SimpananService.class);
        SimpananController ctrl = new SimpananController(service);

        Anggota ang = Anggota.builder().id("ANG0001").build();
        Simpanan smp = Simpanan.builder().id("SMP0001").anggota(ang).build();
        Simpanan smpNoAng = Simpanan.builder().id("SMP0002").anggota(null).build();

        when(service.getAllSimpanan(any(), any(), any(), any(), any(), any(), any())).thenReturn(List.of(smp));
        Jwt angJwt = makeJwt("AKN001", "ANGGOTA", "ANG0001", "budi");
        Jwt pengJwt = makeJwt("AKN002", "PENGURUS", null, "pengurus");
        Jwt subOnlyJwt = makeJwt("AKN003", "PENGURUS", null, null);

        // getAllSimpanan: null jwt, PENGURUS jwt, ANGGOTA jwt
        assertEquals(HttpStatus.OK, ctrl.getAllSimpanan(null, null, null, null, null, null, null).getStatusCode());
        assertEquals(HttpStatus.OK, ctrl.getAllSimpanan(null, null, null, null, null, null, pengJwt).getStatusCode());
        assertEquals(HttpStatus.OK, ctrl.getAllSimpanan(null, null, null, null, null, null, angJwt).getStatusCode());

        // getSimpananById: null jwt, PENGURUS jwt, ANGGOTA matching, ANGGOTA mismatch, ANGGOTA null anggota
        when(service.getSimpananById("SMP0001")).thenReturn(smp);
        when(service.getSimpananById("SMP0002")).thenReturn(smpNoAng);
        assertEquals(HttpStatus.OK, ctrl.getSimpananById("SMP0001", null).getStatusCode());
        assertEquals(HttpStatus.OK, ctrl.getSimpananById("SMP0001", pengJwt).getStatusCode());
        assertEquals(HttpStatus.OK, ctrl.getSimpananById("SMP0001", angJwt).getStatusCode());
        assertThrows(AccessDeniedException.class, () -> ctrl.getSimpananById("SMP0001", makeJwt("AKN009", "ANGGOTA", "ANG9999", "other")));
        assertThrows(AccessDeniedException.class, () -> ctrl.getSimpananById("SMP0002", angJwt));

        // createSimpananPokok & createSimpanan (non-null and null jenis)
        when(service.createSimpananPokok(any())).thenReturn(smp);
        assertEquals(HttpStatus.CREATED, ctrl.createSimpananPokok(new CreateSimpananPokokRequest()).getStatusCode());

        when(service.createSimpanan(any())).thenReturn(smp);
        CreateSimpananRequest reqWajib = new CreateSimpananRequest();
        reqWajib.setJenisSimpanan("WAJIB");
        assertEquals(HttpStatus.CREATED, ctrl.createSimpanan(reqWajib).getStatusCode());
        assertEquals(HttpStatus.CREATED, ctrl.createSimpanan(new CreateSimpananRequest()).getStatusCode());

        // batalSimpanan: username present, subject fallback, null jwt
        when(service.batalSimpanan(anyString(), any(), anyString())).thenReturn(smp);
        assertEquals(HttpStatus.OK, ctrl.batalSimpanan("SMP0001", new BatalSimpananRequest(), pengJwt).getStatusCode());
        assertEquals(HttpStatus.OK, ctrl.batalSimpanan("SMP0001", new BatalSimpananRequest(), subOnlyJwt).getStatusCode());
        assertEquals(HttpStatus.OK, ctrl.batalSimpanan("SMP0001", new BatalSimpananRequest(), null).getStatusCode());
    }

    @Test
    void testRiwayatStatusController_AllBranches() {
        RiwayatStatusService service = mock(RiwayatStatusService.class);
        RiwayatStatusController ctrl = new RiwayatStatusController(service);

        Anggota ang = Anggota.builder().id("ANG0001").build();
        RiwayatStatusAnggota rst = RiwayatStatusAnggota.builder().id("RST0001").anggota(ang).build();
        RiwayatStatusAnggota rstNoAng = RiwayatStatusAnggota.builder().id("RST0002").anggota(null).build();

        Jwt angJwt = makeJwt("AKN001", "ANGGOTA", "ANG0001", "budi");
        Jwt pengJwt = makeJwt("AKN002", "PENGURUS", null, "pengurus");

        when(service.getAllRiwayat(any(), any(), any(), any(), any())).thenReturn(List.of(rst));
        assertEquals(HttpStatus.OK, ctrl.getAllRiwayat(null, null, null, null, null).getStatusCode());
        assertEquals(HttpStatus.OK, ctrl.getAllRiwayat(null, null, null, null, pengJwt).getStatusCode());
        assertEquals(HttpStatus.OK, ctrl.getAllRiwayat(null, null, null, null, angJwt).getStatusCode());

        when(service.getRiwayatById("RST0001")).thenReturn(rst);
        when(service.getRiwayatById("RST0002")).thenReturn(rstNoAng);
        assertEquals(HttpStatus.OK, ctrl.getRiwayatById("RST0001", null).getStatusCode());
        assertEquals(HttpStatus.OK, ctrl.getRiwayatById("RST0001", pengJwt).getStatusCode());
        assertEquals(HttpStatus.OK, ctrl.getRiwayatById("RST0001", angJwt).getStatusCode());
        assertThrows(AccessDeniedException.class, () -> ctrl.getRiwayatById("RST0001", makeJwt("AKN009", "ANGGOTA", "ANG9999", "other")));
        assertThrows(AccessDeniedException.class, () -> ctrl.getRiwayatById("RST0002", angJwt));
    }

    @Test
    void testPenarikanController_AllBranches() {
        PenarikanService service = mock(PenarikanService.class);
        PenarikanController ctrl = new PenarikanController(service);

        Jwt angJwt = makeJwt("AKN001", "ANGGOTA", "ANG0001", "budi");
        Jwt pengJwt = makeJwt("AKN002", "PENGURUS", null, "pengurus");

        when(service.getAllPenarikan(any(), any(), any(), any(), any(), any())).thenReturn(Collections.emptyList());
        assertEquals(HttpStatus.OK, ctrl.getAllPenarikan(null, null, null, null, null, null, null).getStatusCode());
        assertEquals(HttpStatus.OK, ctrl.getAllPenarikan(null, null, null, null, null, "ANG0001", pengJwt).getStatusCode());
        assertEquals(HttpStatus.OK, ctrl.getAllPenarikan(null, null, null, null, null, null, angJwt).getStatusCode());
        assertEquals(HttpStatus.OK, ctrl.getAllPenarikan(null, null, null, null, null, "  ", angJwt).getStatusCode());
        assertEquals(HttpStatus.OK, ctrl.getAllPenarikan(null, null, null, null, null, "ANG0001", angJwt).getStatusCode());
        assertThrows(AccessDeniedException.class, () -> ctrl.getAllPenarikan(null, null, null, null, null, "ANG9999", angJwt));
    }

    @Test
    void testOtherControllers_AllMethods() {
        // AnggotaController
        AnggotaService anggotaService = mock(AnggotaService.class);
        PenarikanService penarikanService = mock(PenarikanService.class);
        AnggotaController angCtrl = new AnggotaController(anggotaService, penarikanService);
        Anggota ang = Anggota.builder().id("ANG0001").build();
        when(anggotaService.createAnggota(any())).thenReturn(ang);
        when(anggotaService.updateAnggota(anyString(), any())).thenReturn(ang);
        when(anggotaService.verifikasiAnggota(anyString(), any())).thenReturn(ang);
        when(anggotaService.updateStatusKeanggotaan(anyString(), any())).thenReturn(ang);

        assertEquals(HttpStatus.CREATED, angCtrl.createAnggota(new CreateAnggotaRequest()).getStatusCode());
        assertEquals(HttpStatus.OK, angCtrl.updateAnggota("ANG0001", new UpdateAnggotaRequest()).getStatusCode());
        assertEquals(HttpStatus.OK, angCtrl.verifikasiAnggota("ANG0001", null).getStatusCode());

        UpdateStatusAnggotaRequest statusBeku = new UpdateStatusAnggotaRequest();
        statusBeku.setStatus("DIBEKUKAN");
        assertEquals(HttpStatus.OK, angCtrl.updateStatusKeanggotaan("ANG0001", statusBeku).getStatusCode());
        UpdateStatusAnggotaRequest statusAktif = new UpdateStatusAnggotaRequest();
        statusAktif.setStatus("AKTIF");
        assertEquals(HttpStatus.OK, angCtrl.updateStatusKeanggotaan("ANG0001", statusAktif).getStatusCode());

        // AkunController
        AkunService akunService = mock(AkunService.class);
        AuthService authService = mock(AuthService.class);
        AkunController akunCtrl = new AkunController(akunService, authService);
        AkunResponse akunRes = AkunResponse.builder().id("AKN0001").build();
        when(akunService.getAkunById("AKN0001")).thenReturn(akunRes);
        when(akunService.createAkun(any())).thenReturn(akunRes);
        when(akunService.updateAkun(anyString(), any())).thenReturn(akunRes);

        assertEquals(HttpStatus.OK, akunCtrl.getAkunById("AKN0001").getStatusCode());
        assertEquals(HttpStatus.CREATED, akunCtrl.createAkun(new CreateAkunRequest()).getStatusCode());
        assertEquals(HttpStatus.OK, akunCtrl.updateAkun("AKN0001", new UpdateAkunRequest()).getStatusCode());
        assertEquals(HttpStatus.OK, akunCtrl.deleteAkun("AKN0001").getStatusCode());

        // AuthController
        AuthController authCtrl = new AuthController(authService);
        Jwt jwt = makeJwt("AKN0001", "ADMIN", null, "admin");
        assertEquals(HttpStatus.OK, authCtrl.updatePassword(jwt, new UpdatePasswordRequest()).getStatusCode());

        // KepatuhanController
        KepatuhanService kepService = mock(KepatuhanService.class);
        KepatuhanController kepCtrl = new KepatuhanController(kepService);
        when(kepService.getKepatuhanData(any())).thenReturn(KepatuhanResponse.builder().build());
        when(kepService.executeComplianceJob()).thenReturn(PemeriksaanKepatuhan.builder().id("PKP0001").build());
        assertEquals(HttpStatus.OK, kepCtrl.getKepatuhanData("2026-10").getStatusCode());
        assertEquals(HttpStatus.OK, kepCtrl.triggerJobManual().getStatusCode());

        // StatistikController
        StatistikService statService = mock(StatistikService.class);
        StatistikController statCtrl = new StatistikController(statService);
        when(statService.getStatistik(any(), any(), any())).thenReturn(StatistikResponse.builder().build());
        assertEquals(HttpStatus.OK, statCtrl.getStatistik(2026, "ALL", "ALL").getStatusCode());
    }

    @Test
    void testGlobalExceptionHandlerAndDashboardNullSum() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        assertEquals(HttpStatus.UNAUTHORIZED, handler.handleAuthentication(new BadCredentialsException("bad")).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, handler.handleIllegalArgument(new IllegalArgumentException("illegal")).getStatusCode());
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, handler.handleGeneralException(new RuntimeException("boom")).getStatusCode());

        // MethodArgumentNotValidException with empty field errors -> fallback message
        MethodArgumentNotValidException exEmpty = mock(MethodArgumentNotValidException.class);
        BindingResult brEmpty = mock(BindingResult.class);
        when(exEmpty.getBindingResult()).thenReturn(brEmpty);
        when(brEmpty.getFieldErrors()).thenReturn(Collections.emptyList());
        ResponseEntity<BaseResponse<Object>> emptyResp = handler.handleValidationErrors(exEmpty);
        assertEquals(HttpStatus.BAD_REQUEST, emptyResp.getStatusCode());
        assertEquals("Data request tidak valid", emptyResp.getBody().getMessage());

        // MethodArgumentNotValidException with field error
        MethodArgumentNotValidException exWithErr = mock(MethodArgumentNotValidException.class);
        BindingResult brWithErr = mock(BindingResult.class);
        when(exWithErr.getBindingResult()).thenReturn(brWithErr);
        when(brWithErr.getFieldErrors()).thenReturn(List.of(new FieldError("obj", "field", "Field wajib diisi")));
        ResponseEntity<BaseResponse<Object>> errResp = handler.handleValidationErrors(exWithErr);
        assertEquals("Field wajib diisi", errResp.getBody().getMessage());

        // ServiceUnavailableException 2-arg constructor
        ServiceUnavailableException sue = new ServiceUnavailableException("down", new RuntimeException("cause"));
        assertEquals("down", sue.getMessage());

        // DashboardServiceImpl null sum branch
        AnggotaRepository angRepo = mock(AnggotaRepository.class);
        SimpananRepository smpRepo = mock(SimpananRepository.class);
        when(smpRepo.sumNominalByTanggalSetorBetween(any(), any())).thenReturn(null);
        DashboardServiceImpl dash = new DashboardServiceImpl(angRepo, smpRepo);
        assertEquals(0L, dash.getDashboardStats().getTotalCurrentMonthSimpanan());
    }
}
