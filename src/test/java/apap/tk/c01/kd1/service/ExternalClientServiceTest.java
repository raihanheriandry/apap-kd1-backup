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
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.io.IOException;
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

    @Test
    @DisplayName("Constructors: Null objectMapper fallback")
    void testNullObjectMapperConstructor() {
        assertNotNull(new ExternalClientServiceImpl(null));
    }

    @Test
    @DisplayName("validateGerai: All edge cases and error branches")
    void testValidateGerai_EdgeCases() {
        // Blank response body
        mockServer.expect(requestTo("http://localhost:8083/api/internal/gerai/GR001"))
                .andRespond(withSuccess("   ", MediaType.APPLICATION_JSON));
        assertThrows(BadRequestException.class, () -> externalClientService.validateGerai("GR001"));

        // Null body
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8083/api/internal/gerai/GR001"))
                .andRespond(withSuccess());
        assertThrows(BadRequestException.class, () -> externalClientService.validateGerai("GR001"));

        // data is null
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8083/api/internal/gerai/GR001"))
                .andRespond(withSuccess("{\"data\":null}", MediaType.APPLICATION_JSON));
        assertThrows(BadRequestException.class, () -> externalClientService.validateGerai("GR001"));

        // Direct JSON without "data", statusAktif false
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8083/api/internal/gerai/GR001"))
                .andRespond(withSuccess("{\"id\":\"GR001\",\"statusAktif\":false}", MediaType.APPLICATION_JSON));
        assertThrows(BadRequestException.class, () -> externalClientService.validateGerai("GR001"));

        // statusAktif true and no aktif field
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8083/api/internal/gerai/GR001"))
                .andRespond(withSuccess("{\"id\":\"GR001\",\"statusAktif\":true}", MediaType.APPLICATION_JSON));
        assertDoesNotThrow(() -> externalClientService.validateGerai("GR001"));

        // 400 Bad Request -> 503
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8083/api/internal/gerai/GR001"))
                .andRespond(withBadRequest());
        assertThrows(ServiceUnavailableException.class, () -> externalClientService.validateGerai("GR001"));

        // ResourceAccessException -> 503
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8083/api/internal/gerai/GR001"))
                .andRespond(req -> { throw new ResourceAccessException("Connection refused"); });
        assertThrows(ServiceUnavailableException.class, () -> externalClientService.validateGerai("GR001"));

        // Invalid JSON -> 503
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8083/api/internal/gerai/GR001"))
                .andRespond(withSuccess("{invalid-json", MediaType.APPLICATION_JSON));
        assertThrows(ServiceUnavailableException.class, () -> externalClientService.validateGerai("GR001"));
    }

    @Test
    @DisplayName("validateGudang: All edge cases and error branches")
    void testValidateGudang_EdgeCases() {
        // Blank body
        mockServer.expect(requestTo("http://localhost:8084/api/internal/gudang/GD001"))
                .andRespond(withSuccess(" ", MediaType.APPLICATION_JSON));
        assertThrows(BadRequestException.class, () -> externalClientService.validateGudang("GD001"));

        // Null body
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8084/api/internal/gudang/GD001"))
                .andRespond(withSuccess());
        assertThrows(BadRequestException.class, () -> externalClientService.validateGudang("GD001"));

        // data is null
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8084/api/internal/gudang/GD001"))
                .andRespond(withSuccess("{\"data\":null}", MediaType.APPLICATION_JSON));
        assertThrows(BadRequestException.class, () -> externalClientService.validateGudang("GD001"));

        // Direct JSON without "data"
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8084/api/internal/gudang/GD001"))
                .andRespond(withSuccess("{\"id\":\"GD001\"}", MediaType.APPLICATION_JSON));
        assertDoesNotThrow(() -> externalClientService.validateGudang("GD001"));

        // 400 Bad Request -> 503
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8084/api/internal/gudang/GD001"))
                .andRespond(withBadRequest());
        assertThrows(ServiceUnavailableException.class, () -> externalClientService.validateGudang("GD001"));

        // 500 -> 503
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8084/api/internal/gudang/GD001"))
                .andRespond(withServerError());
        assertThrows(ServiceUnavailableException.class, () -> externalClientService.validateGudang("GD001"));

        // ResourceAccessException -> 503
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8084/api/internal/gudang/GD001"))
                .andRespond(req -> { throw new ResourceAccessException("Timeout"); });
        assertThrows(ServiceUnavailableException.class, () -> externalClientService.validateGudang("GD001"));

        // Invalid JSON -> 503
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8084/api/internal/gudang/GD001"))
                .andRespond(withSuccess("not-json", MediaType.APPLICATION_JSON));
        assertThrows(ServiceUnavailableException.class, () -> externalClientService.validateGudang("GD001"));
    }

    @Test
    @DisplayName("getKd2RingkasanAnggota: Edge cases and error branches")
    void testGetKd2RingkasanAnggota_EdgeCases() {
        // Blank body
        mockServer.expect(requestTo("http://localhost:8082/api/internal/anggota/ANG0001/ringkasan"))
                .andRespond(withSuccess("  ", MediaType.APPLICATION_JSON));
        assertEquals(0L, externalClientService.getKd2RingkasanAnggota("ANG0001").getJumlahPinjamanBerjalan());

        // Null body
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8082/api/internal/anggota/ANG0001/ringkasan"))
                .andRespond(withSuccess());
        assertEquals(0L, externalClientService.getKd2RingkasanAnggota("ANG0001").getJumlahPinjamanBerjalan());

        // data is null
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8082/api/internal/anggota/ANG0001/ringkasan"))
                .andRespond(withSuccess("{\"data\":null}", MediaType.APPLICATION_JSON));
        assertEquals(0L, externalClientService.getKd2RingkasanAnggota("ANG0001").getJumlahPinjamanBerjalan());

        // Direct JSON without "data"
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8082/api/internal/anggota/ANG0001/ringkasan"))
                .andRespond(withSuccess("{\"jumlahPinjamanBerjalan\":3,\"totalSisaPokok\":1000}", MediaType.APPLICATION_JSON));
        assertEquals(3L, externalClientService.getKd2RingkasanAnggota("ANG0001").getJumlahPinjamanBerjalan());

        // 500 -> 503
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8082/api/internal/anggota/ANG0001/ringkasan"))
                .andRespond(withServerError());
        assertThrows(ServiceUnavailableException.class, () -> externalClientService.getKd2RingkasanAnggota("ANG0001"));

        // ResourceAccessException -> 503
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8082/api/internal/anggota/ANG0001/ringkasan"))
                .andRespond(req -> { throw new ResourceAccessException("Down"); });
        assertThrows(ServiceUnavailableException.class, () -> externalClientService.getKd2RingkasanAnggota("ANG0001"));

        // Invalid JSON -> 503
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8082/api/internal/anggota/ANG0001/ringkasan"))
                .andRespond(withSuccess("{bad", MediaType.APPLICATION_JSON));
        assertThrows(ServiceUnavailableException.class, () -> externalClientService.getKd2RingkasanAnggota("ANG0001"));
    }

    @Test
    @DisplayName("getKd5RingkasanAnggota: Edge cases and error branches")
    void testGetKd5RingkasanAnggota_EdgeCases() {
        // Blank body
        mockServer.expect(requestTo("http://localhost:8085/api/internal/anggota/ANG0001/ringkasan"))
                .andRespond(withSuccess(" ", MediaType.APPLICATION_JSON));
        assertEquals(0L, externalClientService.getKd5RingkasanAnggota("ANG0001").getJumlahTagihanTerbuka());

        // Null body
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8085/api/internal/anggota/ANG0001/ringkasan"))
                .andRespond(withSuccess());
        assertEquals(0L, externalClientService.getKd5RingkasanAnggota("ANG0001").getJumlahTagihanTerbuka());

        // data is null
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8085/api/internal/anggota/ANG0001/ringkasan"))
                .andRespond(withSuccess("{\"data\":null}", MediaType.APPLICATION_JSON));
        assertEquals(0L, externalClientService.getKd5RingkasanAnggota("ANG0001").getJumlahTagihanTerbuka());

        // Direct JSON without "data"
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8085/api/internal/anggota/ANG0001/ringkasan"))
                .andRespond(withSuccess("{\"jumlahTagihanTerbuka\":4,\"totalSisaTagihan\":500.0}", MediaType.APPLICATION_JSON));
        assertEquals(4L, externalClientService.getKd5RingkasanAnggota("ANG0001").getJumlahTagihanTerbuka());

        // 404 -> fallback 0
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8085/api/internal/anggota/ANG0001/ringkasan"))
                .andRespond(withResourceNotFound());
        assertEquals(0L, externalClientService.getKd5RingkasanAnggota("ANG0001").getJumlahTagihanTerbuka());

        // ResourceAccessException -> 503
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8085/api/internal/anggota/ANG0001/ringkasan"))
                .andRespond(req -> { throw new ResourceAccessException("Down"); });
        assertThrows(ServiceUnavailableException.class, () -> externalClientService.getKd5RingkasanAnggota("ANG0001"));

        // Invalid JSON -> 503
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8085/api/internal/anggota/ANG0001/ringkasan"))
                .andRespond(withSuccess("{bad", MediaType.APPLICATION_JSON));
        assertThrows(ServiceUnavailableException.class, () -> externalClientService.getKd5RingkasanAnggota("ANG0001"));
    }

    @Test
    @DisplayName("notifyBekukanPlafon & notifyTutupPlafon: Blank/null alasan and failure catches")
    void testNotifyPlafon_FailuresAndNullAlasan() {
        mockServer.expect(requestTo("http://localhost:8082/api/internal/anggota/ANG0001/bekukan-plafon"))
                .andRespond(withServerError());
        mockServer.expect(requestTo("http://localhost:8085/api/internal/anggota/ANG0001/bekukan-plafon"))
                .andRespond(withServerError());
        assertDoesNotThrow(() -> externalClientService.notifyBekukanPlafon("ANG0001", null));

        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8082/api/internal/anggota/ANG0001/bekukan-plafon"))
                .andRespond(withSuccess());
        mockServer.expect(requestTo("http://localhost:8085/api/internal/anggota/ANG0001/bekukan-plafon"))
                .andRespond(withSuccess());
        assertDoesNotThrow(() -> externalClientService.notifyBekukanPlafon("ANG0001", "   "));

        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8082/api/internal/anggota/ANG0001/tutup-plafon"))
                .andRespond(withServerError());
        mockServer.expect(requestTo("http://localhost:8085/api/internal/anggota/ANG0001/tutup-plafon"))
                .andRespond(withSuccess());
        assertDoesNotThrow(() -> externalClientService.notifyTutupPlafon("ANG0001"));
    }

    @Test
    @DisplayName("getKontribusiTransaksi: All JSON shapes and error branches")
    void testGetKontribusiTransaksi_AllFormatsAndErrors() {
        // null anggotaIds
        assertTrue(externalClientService.getKontribusiTransaksi(2025, null).isEmpty());

        // Blank, direct object (nominal, total, kontribusi, unknown, non-number), direct array (id, nominal, totalTransaksi, kontribusi, none, missing id)
        mockServer.expect(requestTo("http://localhost:8082/api/internal/kontribusi"))
                .andRespond(withSuccess("{\"ANG0001\":{\"nominal\":10},\"ANG0002\":{\"total\":20},\"ANG0003\":{\"kontribusi\":30},\"ANG0004\":{\"other\":40},\"ANG0005\":\"str\"}", MediaType.APPLICATION_JSON));
        mockServer.expect(requestTo("http://localhost:8083/api/internal/kontribusi"))
                .andRespond(withSuccess("[{\"id\":\"ANG0001\",\"nominal\":1},{\"anggotaId\":\"ANG0002\",\"totalTransaksi\":2},{\"id\":\"ANG0003\",\"kontribusi\":3},{\"id\":\"ANG0004\",\"none\":4},{\"noId\":5}]", MediaType.APPLICATION_JSON));
        mockServer.expect(requestTo("http://localhost:8085/api/internal/kontribusi"))
                .andRespond(withSuccess("   ", MediaType.APPLICATION_JSON));

        Map<String, Long> res = externalClientService.getKontribusiTransaksi(
                2025, List.of("ANG0001", "ANG0002", "ANG0003", "ANG0004", "ANG0005")
        );
        assertEquals(11L, res.get("ANG0001"));
        assertEquals(22L, res.get("ANG0002"));
        assertEquals(33L, res.get("ANG0003"));
        assertEquals(0L, res.get("ANG0004"));
        assertEquals(0L, res.get("ANG0005"));

        // Null body, data=null, data=string
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8082/api/internal/kontribusi"))
                .andRespond(withSuccess());
        mockServer.expect(requestTo("http://localhost:8083/api/internal/kontribusi"))
                .andRespond(withSuccess("{\"data\":null}", MediaType.APPLICATION_JSON));
        mockServer.expect(requestTo("http://localhost:8085/api/internal/kontribusi"))
                .andRespond(withSuccess("{\"data\":\"primitive\"}", MediaType.APPLICATION_JSON));
        Map<String, Long> resEmpty = externalClientService.getKontribusiTransaksi(2025, List.of("ANG0001"));
        assertEquals(0L, resEmpty.get("ANG0001"));

        // 400 Bad Request -> 503
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8082/api/internal/kontribusi"))
                .andRespond(withBadRequest());
        assertThrows(ServiceUnavailableException.class, () ->
                externalClientService.getKontribusiTransaksi(2025, List.of("ANG0001")));

        // ResourceAccessException -> 503
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8082/api/internal/kontribusi"))
                .andRespond(req -> { throw new ResourceAccessException("Timeout"); });
        assertThrows(ServiceUnavailableException.class, () ->
                externalClientService.getKontribusiTransaksi(2025, List.of("ANG0001")));

        // Invalid JSON -> 503
        mockServer.reset();
        mockServer.expect(requestTo("http://localhost:8082/api/internal/kontribusi"))
                .andRespond(withSuccess("{invalid", MediaType.APPLICATION_JSON));
        assertThrows(ServiceUnavailableException.class, () ->
                externalClientService.getKontribusiTransaksi(2025, List.of("ANG0001")));
    }
}
