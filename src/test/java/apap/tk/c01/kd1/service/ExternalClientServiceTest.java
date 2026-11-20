package apap.tk.c01.kd1.service;

import apap.tk.c01.kd1.dto.response.Kd2RingkasanAnggotaResponse;
import apap.tk.c01.kd1.dto.response.Kd5RingkasanAnggotaResponse;
import apap.tk.c01.kd1.exception.BadRequestException;
import apap.tk.c01.kd1.exception.ServiceUnavailableException;
import apap.tk.c01.kd1.service.impl.ExternalClientServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

public class ExternalClientServiceTest {

    private MockRestServiceServer mockServer;
    private ExternalClientServiceImpl externalClientService;
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        mockServer = MockRestServiceServer.bindTo(builder).build();
        RestClient restClient = builder.build();

        externalClientService = new ExternalClientServiceImpl(
                restClient,
                objectMapper,
                "http://localhost:8082",
                "http://localhost:8083",
                "http://localhost:8084",
                "http://localhost:8085",
                "test-api-key"
        );
    }

    @Test
    @DisplayName("Constructors: Default constructor can be instantiated")
    void testDefaultConstructors() {
        assertNotNull(new ExternalClientServiceImpl());
        assertNotNull(new ExternalClientServiceImpl(objectMapper));
    }

    @Test
    @DisplayName("validateGerai: Sukses jika gerai aktif di KD3")
    void testValidateGerai_Success() {
        mockServer.expect(requestTo("http://localhost:8083/api/internal/gerai/GR001"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-API-KEY", "test-api-key"))
                .andRespond(withSuccess("{\"status\":200,\"data\":{\"id\":\"GR001\",\"nama\":\"Gerai Pusat\",\"aktif\":true}}", MediaType.APPLICATION_JSON));

        assertDoesNotThrow(() -> externalClientService.validateGerai("GR001"));
        mockServer.verify();
    }

    @Test
    @DisplayName("validateGerai: Gagal 400 jika gerai 404 atau tidak aktif")
    void testValidateGerai_NotFoundOrInactive() {
        mockServer.expect(requestTo("http://localhost:8083/api/internal/gerai/GR999"))
                .andRespond(withResourceNotFound());

        assertThrows(BadRequestException.class, () -> externalClientService.validateGerai("GR999"));

        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8083/api/internal/gerai/GR002"))
                .andRespond(withSuccess("{\"data\":{\"id\":\"GR002\",\"aktif\":false}}", MediaType.APPLICATION_JSON));

        assertThrows(BadRequestException.class, () -> externalClientService.validateGerai("GR002"));
    }

    @Test
    @DisplayName("validateGerai: Melempar ServiceUnavailableException jika KD3 500")
    void testValidateGerai_ServerError() {
        mockServer.expect(requestTo("http://localhost:8083/api/internal/gerai/GR001"))
                .andRespond(withServerError());

        assertThrows(ServiceUnavailableException.class, () -> externalClientService.validateGerai("GR001"));
    }

    @Test
    @DisplayName("validateGudang: Sukses dan gagal di KD4")
    void testValidateGudang() {
        mockServer.expect(requestTo("http://localhost:8084/api/internal/gudang/GD001"))
                .andRespond(withSuccess("{\"data\":{\"id\":\"GD001\",\"nama\":\"Gudang Utama\"}}", MediaType.APPLICATION_JSON));
        assertDoesNotThrow(() -> externalClientService.validateGudang("GD001"));

        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8084/api/internal/gudang/GD999"))
                .andRespond(withResourceNotFound());
        assertThrows(BadRequestException.class, () -> externalClientService.validateGudang("GD999"));
    }

    @Test
    @DisplayName("getKd2RingkasanAnggota: Sukses dan 404 fallback")
    void testGetKd2RingkasanAnggota() {
        mockServer.expect(requestTo("http://localhost:8082/api/internal/anggota/ANG0001/ringkasan"))
                .andRespond(withSuccess("{\"data\":{\"jumlahPinjamanBerjalan\":1,\"totalSisaPokok\":500000}}", MediaType.APPLICATION_JSON));

        Kd2RingkasanAnggotaResponse res = externalClientService.getKd2RingkasanAnggota("ANG0001");
        assertNotNull(res);
        assertEquals(1L, res.getJumlahPinjamanBerjalan());

        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8082/api/internal/anggota/ANG9999/ringkasan"))
                .andRespond(withResourceNotFound());

        Kd2RingkasanAnggotaResponse fallback = externalClientService.getKd2RingkasanAnggota("ANG9999");
        assertNotNull(fallback);
        assertEquals(0L, fallback.getJumlahPinjamanBerjalan());
    }

    @Test
    @DisplayName("getKd5RingkasanAnggota: Sukses dan error 503")
    void testGetKd5RingkasanAnggota() {
        mockServer.expect(requestTo("http://localhost:8085/api/internal/anggota/ANG0001/ringkasan"))
                .andRespond(withSuccess("{\"data\":{\"jumlahTagihanTerbuka\":2,\"totalSisaTagihan\":150000.0}}", MediaType.APPLICATION_JSON));

        Kd5RingkasanAnggotaResponse res = externalClientService.getKd5RingkasanAnggota("ANG0001");
        assertNotNull(res);
        assertEquals(2L, res.getJumlahTagihanTerbuka());

        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8085/api/internal/anggota/ANG0001/ringkasan"))
                .andRespond(withServerError());

        assertThrows(ServiceUnavailableException.class, () -> externalClientService.getKd5RingkasanAnggota("ANG0001"));
    }

    @Test
    @DisplayName("tutupPlafon & notifyBekukanPlafon: Best effort tidak throw")
    void testTutupDanBekukanPlafon() {
        mockServer.expect(requestTo("http://localhost:8082/api/internal/anggota/ANG0001/tutup-plafon"))
                .andRespond(withSuccess());
        mockServer.expect(requestTo("http://localhost:8085/api/internal/anggota/ANG0001/tutup-plafon"))
                .andRespond(withServerError());

        assertDoesNotThrow(() -> externalClientService.notifyTutupPlafon("ANG0001"));

        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8082/api/internal/anggota/ANG0001/bekukan-plafon"))
                .andRespond(withSuccess());
        mockServer.expect(requestTo("http://localhost:8085/api/internal/anggota/ANG0001/bekukan-plafon"))
                .andRespond(withSuccess());

        assertDoesNotThrow(() -> externalClientService.notifyBekukanPlafon("ANG0001", "Alasan bekukan"));
    }

    @Test
    @DisplayName("getKontribusiTransaksi: KD2, KD3, KD5 kontribusi transaksi gabungan (object format dan array format)")
    void testGetKontribusiTransaksi() {
        // Objek format
        mockServer.expect(requestTo("http://localhost:8082/api/internal/kontribusi"))
                .andRespond(withSuccess("{\"data\":{\"ANG0001\":{\"totalTransaksi\":100000}}}", MediaType.APPLICATION_JSON));
        // Array format
        mockServer.expect(requestTo("http://localhost:8083/api/internal/kontribusi"))
                .andRespond(withSuccess("{\"data\":[{\"anggotaId\":\"ANG0001\",\"total\":250000}]}", MediaType.APPLICATION_JSON));
        // Simple key-value
        mockServer.expect(requestTo("http://localhost:8085/api/internal/kontribusi"))
                .andRespond(withSuccess("{\"data\":{\"ANG0001\":150000}}", MediaType.APPLICATION_JSON));

        Map<String, Long> result = externalClientService.getKontribusiTransaksi(2025, List.of("ANG0001"));
        assertNotNull(result);
        assertEquals(500000L, result.get("ANG0001"));

        // Empty anggotaIds
        Map<String, Long> empty = externalClientService.getKontribusiTransaksi(2025, Collections.emptyList());
        assertTrue(empty.isEmpty());
    }

    @Test
    @DisplayName("getKontribusiTransaksi: Melempar ServiceUnavailableException jika salah satu service mati")
    void testGetKontribusiTransaksi_ServiceDown() {
        mockServer.expect(requestTo("http://localhost:8082/api/internal/kontribusi"))
                .andRespond(withServerError());

        assertThrows(ServiceUnavailableException.class, () ->
                externalClientService.getKontribusiTransaksi(2025, List.of("ANG0001"))
        );
    }
}
