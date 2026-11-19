package apap.tk.c01.kd1.service.impl;

import apap.tk.c01.kd1.dto.response.Kd2RingkasanAnggotaResponse;
import apap.tk.c01.kd1.dto.response.Kd5RingkasanAnggotaResponse;
import apap.tk.c01.kd1.exception.BadRequestException;
import apap.tk.c01.kd1.exception.ServiceUnavailableException;
import apap.tk.c01.kd1.service.ExternalClientService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

@Service
public class ExternalClientServiceImpl implements ExternalClientService {

    private static final Logger log = LoggerFactory.getLogger(ExternalClientServiceImpl.class);

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    @Value("${external.kd2.url:http://localhost:8082}")
    private String kd2BaseUrl;

    @Value("${external.kd3.url:http://localhost:8083}")
    private String kd3BaseUrl;

    @Value("${external.kd4.url:http://localhost:8084}")
    private String kd4BaseUrl;

    @Value("${external.kd5.url:http://localhost:8085}")
    private String kd5BaseUrl;

    @Value("${api.internal.key:sikopdes-internal-api-key-c01}")
    private String internalApiKey;

    public ExternalClientServiceImpl() {
        this.objectMapper = new ObjectMapper().findAndRegisterModules();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(5000);
        this.restClient = RestClient.builder()
                .requestFactory(factory)
                .build();
    }

    public ExternalClientServiceImpl(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper().findAndRegisterModules();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(5000);
        this.restClient = RestClient.builder()
                .requestFactory(factory)
                .build();
    }

    // For testing injection
    public ExternalClientServiceImpl(
            RestClient restClient,
            ObjectMapper objectMapper,
            String kd2BaseUrl,
            String kd3BaseUrl,
            String kd4BaseUrl,
            String kd5BaseUrl,
            String internalApiKey
    ) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.kd2BaseUrl = kd2BaseUrl;
        this.kd3BaseUrl = kd3BaseUrl;
        this.kd4BaseUrl = kd4BaseUrl;
        this.kd5BaseUrl = kd5BaseUrl;
        this.internalApiKey = internalApiKey;
    }

    @Override
    public void validateGerai(String geraiId) {
        String url = kd3BaseUrl + "/api/internal/gerai/" + geraiId;
        try {
            String responseBody = restClient.get()
                    .uri(url)
                    .header("X-API-KEY", internalApiKey)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(String.class);

            if (responseBody == null || responseBody.isBlank()) {
                throw new BadRequestException("Gerai dengan ID " + geraiId + " tidak ditemukan");
            }

            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode data = root.has("data") ? root.get("data") : root;

            if (data == null || data.isNull()) {
                throw new BadRequestException("Gerai dengan ID " + geraiId + " tidak ditemukan");
            }

            if (data.has("statusAktif") && !data.get("statusAktif").asBoolean(true)) {
                throw new BadRequestException("Gerai dengan ID " + geraiId + " tidak aktif");
            }
            if (data.has("aktif") && !data.get("aktif").asBoolean(true)) {
                throw new BadRequestException("Gerai dengan ID " + geraiId + " tidak aktif");
            }

        } catch (HttpClientErrorException.NotFound e) {
            throw new BadRequestException("Gerai dengan ID " + geraiId + " tidak ditemukan");
        } catch (HttpClientErrorException | HttpServerErrorException e) {
            if (e.getStatusCode().value() == 404) {
                throw new BadRequestException("Gerai dengan ID " + geraiId + " tidak ditemukan");
            }
            log.error("Gagal menghubungi KD3: HTTP {}", e.getStatusCode(), e);
            throw new ServiceUnavailableException("Layanan Gerai (KD3) tidak dapat dihubungi saat memvalidasi gerai");
        } catch (ResourceAccessException e) {
            log.error("Timeout/Koneksi gagal menghubungi KD3: {}", e.getMessage());
            throw new ServiceUnavailableException("Layanan Gerai (KD3) tidak dapat dihubungi saat memvalidasi gerai");
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error tidak terduga saat memvalidasi gerai di KD3: {}", e.getMessage(), e);
            throw new ServiceUnavailableException("Layanan Gerai (KD3) tidak dapat dihubungi saat memvalidasi gerai");
        }
    }

    @Override
    public void validateGudang(String gudangId) {
        String url = kd4BaseUrl + "/api/internal/gudang/" + gudangId;
        try {
            String responseBody = restClient.get()
                    .uri(url)
                    .header("X-API-KEY", internalApiKey)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(String.class);

            if (responseBody == null || responseBody.isBlank()) {
                throw new BadRequestException("Gudang dengan ID " + gudangId + " tidak ditemukan");
            }

            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode data = root.has("data") ? root.get("data") : root;

            if (data == null || data.isNull()) {
                throw new BadRequestException("Gudang dengan ID " + gudangId + " tidak ditemukan");
            }

        } catch (HttpClientErrorException.NotFound e) {
            throw new BadRequestException("Gudang dengan ID " + gudangId + " tidak ditemukan");
        } catch (HttpClientErrorException | HttpServerErrorException e) {
            if (e.getStatusCode().value() == 404) {
                throw new BadRequestException("Gudang dengan ID " + gudangId + " tidak ditemukan");
            }
            log.error("Gagal menghubungi KD4: HTTP {}", e.getStatusCode(), e);
            throw new ServiceUnavailableException("Layanan Gudang (KD4) tidak dapat dihubungi saat memvalidasi gudang");
        } catch (ResourceAccessException e) {
            log.error("Timeout/Koneksi gagal menghubungi KD4: {}", e.getMessage());
            throw new ServiceUnavailableException("Layanan Gudang (KD4) tidak dapat dihubungi saat memvalidasi gudang");
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error tidak terduga saat memvalidasi gudang di KD4: {}", e.getMessage(), e);
            throw new ServiceUnavailableException("Layanan Gudang (KD4) tidak dapat dihubungi saat memvalidasi gudang");
        }
    }

    @Override
    public Kd2RingkasanAnggotaResponse getKd2RingkasanAnggota(String anggotaId) {
        String url = kd2BaseUrl + "/api/internal/anggota/" + anggotaId + "/ringkasan";
        try {
            String responseBody = restClient.get()
                    .uri(url)
                    .header("X-API-KEY", internalApiKey)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(String.class);

            if (responseBody == null || responseBody.isBlank()) {
                return Kd2RingkasanAnggotaResponse.builder()
                        .jumlahPinjamanBerjalan(0L)
                        .totalSisaPokok(0L)
                        .jumlahPengajuanDiajukan(0L)
                        .jumlahAngsuranJatuhTempo(0L)
                        .build();
            }

            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode data = root.has("data") ? root.get("data") : root;

            if (data == null || data.isNull()) {
                return Kd2RingkasanAnggotaResponse.builder()
                        .jumlahPinjamanBerjalan(0L)
                        .totalSisaPokok(0L)
                        .jumlahPengajuanDiajukan(0L)
                        .jumlahAngsuranJatuhTempo(0L)
                        .build();
            }

            return objectMapper.treeToValue(data, Kd2RingkasanAnggotaResponse.class);

        } catch (HttpClientErrorException.NotFound e) {
            // Anggota tanpa data di KD2 tetap dianggap tidak punya kewajiban
            return Kd2RingkasanAnggotaResponse.builder()
                    .jumlahPinjamanBerjalan(0L)
                    .totalSisaPokok(0L)
                    .jumlahPengajuanDiajukan(0L)
                    .jumlahAngsuranJatuhTempo(0L)
                    .build();
        } catch (ResourceAccessException | HttpServerErrorException e) {
            log.error("Layanan KD2 tidak dapat dihubungi: {}", e.getMessage());
            throw new ServiceUnavailableException("Layanan Simpan Pinjam (KD2) tidak dapat dihubungi");
        } catch (Exception e) {
            log.error("Gagal memanggil KD2 ringkasan anggota: {}", e.getMessage(), e);
            throw new ServiceUnavailableException("Layanan Simpan Pinjam (KD2) tidak dapat dihubungi");
        }
    }

    @Override
    public Kd5RingkasanAnggotaResponse getKd5RingkasanAnggota(String anggotaId) {
        String url = kd5BaseUrl + "/api/internal/anggota/" + anggotaId + "/ringkasan";
        try {
            String responseBody = restClient.get()
                    .uri(url)
                    .header("X-API-KEY", internalApiKey)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(String.class);

            if (responseBody == null || responseBody.isBlank()) {
                return Kd5RingkasanAnggotaResponse.builder()
                        .jumlahTagihanTerbuka(0L)
                        .totalSisaTagihan(0.0)
                        .jumlahTagihanJatuhTempo(0L)
                        .totalKlaimBelumDitagih(0.0)
                        .build();
            }

            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode data = root.has("data") ? root.get("data") : root;

            if (data == null || data.isNull()) {
                return Kd5RingkasanAnggotaResponse.builder()
                        .jumlahTagihanTerbuka(0L)
                        .totalSisaTagihan(0.0)
                        .jumlahTagihanJatuhTempo(0L)
                        .totalKlaimBelumDitagih(0.0)
                        .build();
            }

            return objectMapper.treeToValue(data, Kd5RingkasanAnggotaResponse.class);

        } catch (HttpClientErrorException.NotFound e) {
            return Kd5RingkasanAnggotaResponse.builder()
                    .jumlahTagihanTerbuka(0L)
                    .totalSisaTagihan(0.0)
                    .jumlahTagihanJatuhTempo(0L)
                    .totalKlaimBelumDitagih(0.0)
                    .build();
        } catch (ResourceAccessException | HttpServerErrorException e) {
            log.error("Layanan KD5 tidak dapat dihubungi: {}", e.getMessage());
            throw new ServiceUnavailableException("Layanan Tagihan & Piutang (KD5) tidak dapat dihubungi");
        } catch (Exception e) {
            log.error("Gagal memanggil KD5 ringkasan anggota: {}", e.getMessage(), e);
            throw new ServiceUnavailableException("Layanan Tagihan & Piutang (KD5) tidak dapat dihubungi");
        }
    }

    @Override
    public void notifyBekukanPlafon(String anggotaId, String alasan) {
        String payload = (alasan != null && !alasan.isBlank()) ? alasan : "Pembekuan status keanggotaan";
        Map<String, String> body = Map.of("alasan", payload);

        // Call KD2
        try {
            restClient.post()
                    .uri(kd2BaseUrl + "/api/internal/anggota/" + anggotaId + "/bekukan-plafon")
                    .header("X-API-KEY", internalApiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
            log.info("Berhasil notifikasi bekukan plafon KD2 untuk anggota {}", anggotaId);
        } catch (Exception e) {
            log.warn("Panggilan ke KD2 bekukan-plafon gagal untuk anggota {}: {}", anggotaId, e.getMessage());
        }

        // Call KD5
        try {
            restClient.post()
                    .uri(kd5BaseUrl + "/api/internal/anggota/" + anggotaId + "/bekukan-plafon")
                    .header("X-API-KEY", internalApiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
            log.info("Berhasil notifikasi bekukan plafon KD5 untuk anggota {}", anggotaId);
        } catch (Exception e) {
            log.warn("Panggilan ke KD5 bekukan-plafon gagal untuk anggota {}: {}", anggotaId, e.getMessage());
        }
    }

    @Override
    public void notifyTutupPlafon(String anggotaId) {
        // Call KD2
        try {
            restClient.post()
                    .uri(kd2BaseUrl + "/api/internal/anggota/" + anggotaId + "/tutup-plafon")
                    .header("X-API-KEY", internalApiKey)
                    .retrieve()
                    .toBodilessEntity();
            log.info("Berhasil notifikasi tutup plafon KD2 untuk anggota {}", anggotaId);
        } catch (Exception e) {
            log.warn("Panggilan ke KD2 tutup-plafon gagal untuk anggota {}: {}", anggotaId, e.getMessage());
        }

        // Call KD5
        try {
            restClient.post()
                    .uri(kd5BaseUrl + "/api/internal/anggota/" + anggotaId + "/tutup-plafon")
                    .header("X-API-KEY", internalApiKey)
                    .retrieve()
                    .toBodilessEntity();
            log.info("Berhasil notifikasi tutup plafon KD5 untuk anggota {}", anggotaId);
        } catch (Exception e) {
            log.warn("Panggilan ke KD5 tutup-plafon gagal untuk anggota {}: {}", anggotaId, e.getMessage());
        }
    }

    @Override
    public Map<String, Long> getKontribusiTransaksi(int tahun, List<String> anggotaIds) {
        if (anggotaIds == null || anggotaIds.isEmpty()) {
            return new HashMap<>();
        }

        Map<String, Long> kd2Data = fetchKontribusiFromService("KD2", kd2BaseUrl, tahun, anggotaIds);
        Map<String, Long> kd3Data = fetchKontribusiFromService("KD3", kd3BaseUrl, tahun, anggotaIds);
        Map<String, Long> kd5Data = fetchKontribusiFromService("KD5", kd5BaseUrl, tahun, anggotaIds);

        Map<String, Long> combined = new HashMap<>();
        for (String id : anggotaIds) {
            long total = kd2Data.getOrDefault(id, 0L)
                    + kd3Data.getOrDefault(id, 0L)
                    + kd5Data.getOrDefault(id, 0L);
            combined.put(id, total);
        }
        return combined;
    }

    private Map<String, Long> fetchKontribusiFromService(String serviceName, String baseUrl, int tahun, List<String> anggotaIds) {
        String url = baseUrl + "/api/internal/kontribusi";
        Map<String, Object> payload = Map.of(
                "tahun", tahun,
                "anggotaIds", anggotaIds
        );

        try {
            String responseBody = restClient.post()
                    .uri(url)
                    .header("X-API-KEY", internalApiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(String.class);

            Map<String, Long> result = new HashMap<>();
            if (responseBody == null || responseBody.isBlank()) {
                return result;
            }

            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode dataNode = root.has("data") ? root.get("data") : root;

            if (dataNode != null && dataNode.isObject()) {
                Iterator<String> fieldNames = dataNode.fieldNames();
                while (fieldNames.hasNext()) {
                    String id = fieldNames.next();
                    JsonNode val = dataNode.get(id);
                    long nominal = 0L;
                    if (val.isNumber()) {
                        nominal = val.asLong();
                    } else if (val.isObject()) {
                        if (val.has("nominal")) nominal = val.get("nominal").asLong();
                        else if (val.has("total")) nominal = val.get("total").asLong();
                        else if (val.has("totalTransaksi")) nominal = val.get("totalTransaksi").asLong();
                        else if (val.has("kontribusi")) nominal = val.get("kontribusi").asLong();
                    }
                    result.put(id, nominal);
                }
            } else if (dataNode != null && dataNode.isArray()) {
                for (JsonNode item : dataNode) {
                    String id = null;
                    if (item.has("anggotaId")) id = item.get("anggotaId").asText();
                    else if (item.has("id")) id = item.get("id").asText();

                    if (id != null) {
                        long nominal = 0L;
                        if (item.has("nominal")) nominal = item.get("nominal").asLong();
                        else if (item.has("total")) nominal = item.get("total").asLong();
                        else if (item.has("totalTransaksi")) nominal = item.get("totalTransaksi").asLong();
                        else if (item.has("kontribusi")) nominal = item.get("kontribusi").asLong();
                        result.put(id, nominal);
                    }
                }
            }
            return result;
        } catch (ResourceAccessException | HttpServerErrorException e) {
            log.error("Gagal menghubungi service {} pada {}: {}", serviceName, url, e.getMessage());
            throw new ServiceUnavailableException("Service " + serviceName + " tidak dapat dihubungi untuk kontribusi transaksi");
        } catch (HttpClientErrorException e) {
            log.error("Client error saat memanggil service {} pada {}: {} - {}", serviceName, url, e.getStatusCode(), e.getResponseBodyAsString());
            throw new ServiceUnavailableException("Service " + serviceName + " merespons error saat mengambil kontribusi transaksi");
        } catch (ServiceUnavailableException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error parsing response kontribusi dari {}: {}", serviceName, e.getMessage());
            throw new ServiceUnavailableException("Service " + serviceName + " tidak dapat dihubungi atau data tidak valid");
        }
    }
}
