package apap.tk.c01.kd1.config.security;

import apap.tk.c01.kd1.model.Akun;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

@Component
public class JwtTokenProvider {

    @Value("${jwt.secret:1hyzTiTQbruPjj5Q1FODEXNuZIjd6bU8EOqV8XPTCKquOx6h}")
    private String jwtSecret;

    public static final Duration TOKEN_EXPIRATION = Duration.ofHours(8);

    public String generateToken(Akun akun) {
        try {
            Instant now = Instant.now();
            JWSSigner signer = new MACSigner(jwtSecret.getBytes(StandardCharsets.UTF_8));

            JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder()
                    .subject(akun.getId())
                    .claim("username", akun.getUsername())
                    .claim("nama", akun.getNama())
                    .claim("role", akun.getRole().name())
                    .issueTime(Date.from(now))
                    .expirationTime(Date.from(now.plus(TOKEN_EXPIRATION)));

            if (akun.getAnggotaId() != null) {
                builder.claim("anggotaId", akun.getAnggotaId());
            }
            if (akun.getGeraiId() != null) {
                builder.claim("geraiId", akun.getGeraiId());
            }
            if (akun.getGudangId() != null) {
                builder.claim("gudangId", akun.getGudangId());
            }

            SignedJWT signedJWT = new SignedJWT(
                    new JWSHeader(JWSAlgorithm.HS256),
                    builder.build()
            );

            signedJWT.sign(signer);
            return signedJWT.serialize();
        } catch (JOSEException e) {
            throw new RuntimeException("Gagal menandatangani token JWT", e);
        }
    }
}
