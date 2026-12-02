package upc.demo.Config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Servicio ligero de generación y verificación de tokens JWT (HS256)
 * usando únicamente la biblioteca estándar de Java (sin dependencias externas).
 */
@Service
public class JwtService {

    private static final String HEADER_B64 = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));

    private static final Pattern STR_FIELD = Pattern.compile("\"([^\"]+)\":\"([^\"]*)\"");
    private static final Pattern NUM_FIELD = Pattern.compile("\"([^\"]+)\":(-?\\d+)");
    private static final Pattern ARR_CLIENTES = Pattern.compile("\"clientes\":\\[([0-9,]*)\\]");

    private final byte[] secretBytes;
    private final long expiracionSegundos;

    public JwtService(
            @Value("${techcuotas.jwt.secret:TechCuotas-SI642-UPC-2026-SecretKey-CambiarEnProduccion}") String secret,
            @Value("${techcuotas.jwt.expiracion-horas:12}") long expiracionHoras) {
        this.secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        this.expiracionSegundos = Math.max(1, expiracionHoras) * 3600L;
    }

    public String generarToken(Integer idUsuario, String username, String rol,
                               Integer idTienda, List<Integer> idClientes) {
        long exp = Instant.now().getEpochSecond() + expiracionSegundos;
        StringBuilder sb = new StringBuilder();
        sb.append('{');
        sb.append("\"sub\":").append(idUsuario).append(',');
        sb.append("\"username\":\"").append(escapar(username)).append("\",");
        sb.append("\"rol\":\"").append(escapar(rol)).append("\",");
        if (idTienda != null) {
            sb.append("\"idTienda\":").append(idTienda).append(',');
        }
        sb.append("\"clientes\":[");
        if (idClientes != null) {
            for (int i = 0; i < idClientes.size(); i++) {
                if (i > 0) sb.append(',');
                sb.append(idClientes.get(i));
            }
        }
        sb.append("],");
        sb.append("\"exp\":").append(exp);
        sb.append('}');

        String payloadB64 = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(sb.toString().getBytes(StandardCharsets.UTF_8));
        String firma = firmar(HEADER_B64 + "." + payloadB64);
        return HEADER_B64 + "." + payloadB64 + "." + firma;
    }

    public Claims verificarToken(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        String[] partes = token.split("\\.");
        if (partes.length != 3) {
            return null;
        }
        String firmaEsperada = firmar(partes[0] + "." + partes[1]);
        if (!MessageDigest.isEqual(
                firmaEsperada.getBytes(StandardCharsets.UTF_8),
                partes[2].getBytes(StandardCharsets.UTF_8))) {
            return null;
        }

        String json;
        try {
            json = new String(Base64.getUrlDecoder().decode(partes[1]), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return null;
        }

        Integer sub = null;
        Integer idTienda = null;
        Long exp = null;
        String username = null;
        String rol = null;

        Matcher mStr = STR_FIELD.matcher(json);
        while (mStr.find()) {
            String k = mStr.group(1);
            String v = mStr.group(2);
            if ("username".equals(k)) username = v;
            else if ("rol".equals(k)) rol = v;
        }

        Matcher mNum = NUM_FIELD.matcher(json);
        while (mNum.find()) {
            String k = mNum.group(1);
            long v = Long.parseLong(mNum.group(2));
            if ("sub".equals(k)) sub = (int) v;
            else if ("idTienda".equals(k)) idTienda = (int) v;
            else if ("exp".equals(k)) exp = v;
        }

        if (sub == null || rol == null || exp == null || Instant.now().getEpochSecond() > exp) {
            return null;
        }

        List<Integer> clientes = new ArrayList<>();
        Matcher mArr = ARR_CLIENTES.matcher(json);
        if (mArr.find() && !mArr.group(1).isBlank()) {
            for (String item : mArr.group(1).split(",")) {
                if (!item.isBlank()) {
                    clientes.add(Integer.parseInt(item.trim()));
                }
            }
        }

        return new Claims(sub, username, rol, idTienda, clientes, exp);
    }

    private String firmar(String datos) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secretBytes, "HmacSHA256"));
            byte[] raw = mac.doFinal(datos.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo firmar el token JWT", e);
        }
    }

    private static String escapar(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public record Claims(
            Integer idUsuario,
            String username,
            String rol,
            Integer idTienda,
            List<Integer> clientes,
            long exp) {
    }
}
