package apap.tk.c01.kd1;

import apap.tk.c01.kd1.config.security.JwtTokenProvider;
import apap.tk.c01.kd1.model.Akun;
import apap.tk.c01.kd1.model.Role;
import apap.tk.c01.kd1.repository.AkunRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
public class AuthAndSecurityTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private AkunRepository akunRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private String adminToken;
    private String pengurusToken;
    private String anggotaToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        Akun admin = akunRepository.findByUsername("admin").orElseGet(() ->
                akunRepository.save(Akun.builder()
                        .id("AKN9901")
                        .username("admin")
                        .password(passwordEncoder.encode("admin123"))
                        .nama("Admin Test")
                        .role(Role.ADMIN)
                        .isAktif(true)
                        .build())
        );

        Akun pengurus = akunRepository.findByUsername("pengurus").orElseGet(() ->
                akunRepository.save(Akun.builder()
                        .id("AKN9902")
                        .username("pengurus")
                        .password(passwordEncoder.encode("pengurus123"))
                        .nama("Pengurus Test")
                        .role(Role.PENGURUS)
                        .isAktif(true)
                        .build())
        );

        Akun anggota = akunRepository.findByUsername("anggota1").orElseGet(() ->
                akunRepository.save(Akun.builder()
                        .id("AKN9903")
                        .username("anggota1")
                        .password(passwordEncoder.encode("anggota123"))
                        .nama("Anggota Test")
                        .role(Role.ANGGOTA)
                        .anggotaId("ANG0001")
                        .isAktif(true)
                        .build())
        );

        adminToken = jwtTokenProvider.generateToken(admin);
        pengurusToken = jwtTokenProvider.generateToken(pengurus);
        anggotaToken = jwtTokenProvider.generateToken(anggota);
    }

    @Test
    void testLoginSuccess() throws Exception {
        String json = "{\"username\":\"admin\",\"password\":\"admin123\"}";

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is(200)))
                .andExpect(jsonPath("$.data.token", notNullValue()))
                .andExpect(jsonPath("$.data.user.username", is("admin")))
                .andExpect(jsonPath("$.data.user.role", is("ADMIN")));
    }

    @Test
    void testLoginWrongPassword() throws Exception {
        String json = "{\"username\":\"admin\",\"password\":\"salahPassword\"}";

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", is("Username atau password salah")));
    }

    @Test
    void testGetMeAuthenticated() throws Exception {
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is(200)))
                .andExpect(jsonPath("$.data.username", is("admin")));
    }

    @Test
    void testGetMeUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));
    }

    @Test
    void testAdminAccessAkunEndpoint_Success() throws Exception {
        mockMvc.perform(get("/api/akun")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is(200)));
    }

    @Test
    void testPengurusAccessAkunEndpoint_Forbidden() throws Exception {
        mockMvc.perform(get("/api/akun")
                        .header("Authorization", "Bearer " + pengurusToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }

    @Test
    void testAnggotaAccessAkunEndpoint_Forbidden() throws Exception {
        mockMvc.perform(get("/api/akun")
                        .header("Authorization", "Bearer " + anggotaToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }

    @Test
    void testPengurusAccessAnggotaEndpoint_Success() throws Exception {
        mockMvc.perform(get("/api/anggota")
                        .header("Authorization", "Bearer " + pengurusToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is(200)));
    }

    @Test
    void testAnggotaAccessAnggotaEndpoint_Forbidden() throws Exception {
        mockMvc.perform(get("/api/anggota")
                        .header("Authorization", "Bearer " + anggotaToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }

    @Test
    void testAnggotaAccessOwnProfile_Success() throws Exception {
        mockMvc.perform(get("/api/anggota/ANG0001")
                        .header("Authorization", "Bearer " + anggotaToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is(200)));
    }

    @Test
    void testAnggotaAccessOtherProfile_Forbidden() throws Exception {
        mockMvc.perform(get("/api/anggota/ANG0002")
                        .header("Authorization", "Bearer " + anggotaToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)));
    }

    @Test
    void testInternalEndpointWithoutApiKey_Unauthorized() throws Exception {
        mockMvc.perform(get("/api/internal/test"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));
    }

    @Test
    void testInternalEndpointWithWrongApiKey_Unauthorized() throws Exception {
        mockMvc.perform(get("/api/internal/test")
                        .header("X-API-KEY", "wrong-key"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));
    }

    @Test
    void testUpdatePasswordMandiri_Success() throws Exception {
        String updateJson = "{\"passwordLama\":\"admin123\",\"passwordBaru\":\"adminBaru456\"}";

        mockMvc.perform(put("/api/auth/password")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is(200)));
    }
}
