package daw2a.gestioneventos.web;

import daw2a.gestioneventos.dominio.Organizador;
import daw2a.gestioneventos.dominio.Rol;
import daw2a.gestioneventos.dominio.Usuario;
import daw2a.gestioneventos.repo.OrganizadorRepo;
import daw2a.gestioneventos.repo.UsuarioRepo;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.JsonNode;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AuthControladorTest {

    private static final String PASSWORD = "Clave-de-prueba-123";
    private static final SecretKey CLAVE = Jwts.SIG.HS256.key().build();

    @Autowired private MockMvc mvc;
    @Autowired private JsonMapper json;
    @Autowired private UsuarioRepo usuarios;
    @Autowired private OrganizadorRepo organizadores;
    @Autowired private PasswordEncoder encoder;

    @DynamicPropertySource
    static void registrarClave(DynamicPropertyRegistry propiedades) {
        propiedades.add("app.jwt.secret", () -> Base64.getEncoder().encodeToString(CLAVE.getEncoded()));
    }

    @Test
    void registraComoParticipanteYRevocaSoloElTokenDeLaSesionCerrada() throws Exception {
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(
                        Map.of("username", "ana", "password", PASSWORD, "rol", "ORGANIZADOR"))))
                .andExpect(sigueContrato("/auth/register", "post", 201))
                .andExpect(jsonPath("$.rol").value("PARTICIPANTE"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        var usuario = usuarios.findByUsername("ana").orElseThrow();
        assertThat(usuario.getPasswordHash()).isNotEqualTo(PASSWORD);
        assertThat(encoder.matches(PASSWORD, usuario.getPasswordHash())).isTrue();

        String primero = login("ana");
        String segundo = login("ana");
        var claims = Jwts.parser().verifyWith(CLAVE).build().parseSignedClaims(primero).getPayload();
        assertThat(claims.getSubject()).isEqualTo("ana");
        assertThat(claims.get("roles")).isEqualTo(List.of("PARTICIPANTE"));
        assertThat(claims.getExpiration()).isAfter(new Date());
        assertThat(claims.getId()).isNotBlank();

        mvc.perform(get("/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + primero))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("ana"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        mvc.perform(post("/auth/logout").header(HttpHeaders.AUTHORIZATION, "Bearer " + primero))
                .andExpect(sigueContrato("/auth/logout", "post", 204));
        mvc.perform(get("/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + primero))
                .andExpect(sigueContrato("/auth/me", "get", 401))
                .andExpect(jsonPath("$.status").value(401));
        mvc.perform(get("/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + segundo))
                .andExpect(status().isOk());
    }

    @Test
    void crudDeEventosRespetaLosPermisosYElContratoOpenApi() throws Exception {
        usuarios.save(new Usuario("lector", encoder.encode(PASSWORD), Rol.PARTICIPANTE));
        usuarios.save(new Usuario("gestor", encoder.encode(PASSWORD), Rol.ORGANIZADOR));
        var organizador = organizadores.save(Organizador.builder().nombre("Organizador JWT").build());
        String evento = json.writeValueAsString(Map.of("nombre", "Evento protegido", "descripcion", "Prueba de permisos",
                "organizadorId", organizador.getId()));

        mvc.perform(get("/api/v1/eventos"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"));
        String lector = login("lector");
        mvc.perform(get("/api/v1/eventos").header(HttpHeaders.AUTHORIZATION, "Bearer " + lector))
                .andExpect(sigueContrato("/api/v1/eventos", "get", 200));
        mvc.perform(post("/api/v1/eventos").header(HttpHeaders.AUTHORIZATION, "Bearer " + lector)
                        .contentType(MediaType.APPLICATION_JSON).content(evento))
                .andExpect(sigueContrato("/api/v1/eventos", "post", 403))
                .andExpect(jsonPath("$.path").value("/api/v1/eventos"));

        String gestor = login("gestor");
        mvc.perform(post("/api/v1/eventos").header(HttpHeaders.AUTHORIZATION, "Bearer " + gestor)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(
                                Map.of("nombre", "Sin descripción", "organizadorId", organizador.getId()))))
                .andExpect(sigueContrato("/api/v1/eventos", "post", 400));
        mvc.perform(post("/api/v1/eventos").header(HttpHeaders.AUTHORIZATION, "Bearer " + gestor)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(
                                Map.of("nombre", "Sin organizador", "descripcion", "Prueba de error",
                                        "organizadorId", Long.MAX_VALUE))))
                .andExpect(sigueContrato("/api/v1/eventos", "post", 404));
        var creado = mvc.perform(post("/api/v1/eventos").header(HttpHeaders.AUTHORIZATION, "Bearer " + gestor)
                        .contentType(MediaType.APPLICATION_JSON).content(evento))
                .andExpect(sigueContrato("/api/v1/eventos", "post", 201))
                .andExpect(jsonPath("$.nombre").value("Evento protegido"))
                .andReturn();
        long id = json.readTree(creado.getResponse().getContentAsString()).required("id").asLong();

        mvc.perform(get("/api/v1/eventos/id/{id}", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + lector))
                .andExpect(sigueContrato("/api/v1/eventos/id/{id}", "get", 200))
                .andExpect(jsonPath("$.id").value(id));
        mvc.perform(put("/api/v1/eventos/{id}", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + gestor)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(
                                Map.of("nombre", "Evento editado", "organizadorId", organizador.getId()))))
                .andExpect(sigueContrato("/api/v1/eventos/{id}", "put", 200))
                .andExpect(jsonPath("$.nombre").value("Evento editado"));
        mvc.perform(delete("/api/v1/eventos/{id}", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + gestor))
                .andExpect(sigueContrato("/api/v1/eventos/{id}", "delete", 204));
        mvc.perform(get("/api/v1/eventos/id/{id}", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + lector))
                .andExpect(sigueContrato("/api/v1/eventos/id/{id}", "get", 404));
    }

    @Test
    void rechazaTokensCaducadosSinJtiOConFirmaAjena() throws Exception {
        usuarios.save(new Usuario("verificado", encoder.encode(PASSWORD), Rol.PARTICIPANTE));
        Instant ahora = Instant.now();
        String caducado = Jwts.builder().subject("verificado").id(UUID.randomUUID().toString())
                .expiration(Date.from(ahora.minusSeconds(10))).signWith(CLAVE).compact();
        String sinJti = Jwts.builder().subject("verificado")
                .expiration(Date.from(ahora.plusSeconds(60))).signWith(CLAVE).compact();
        String firmaAjena = Jwts.builder().subject("verificado").id(UUID.randomUUID().toString())
                .expiration(Date.from(ahora.plusSeconds(60))).signWith(Jwts.SIG.HS256.key().build()).compact();

        for (String token : List.of(caducado, sinJti, firmaAjena)) {
            mvc.perform(get("/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.status").value(401));
        }
    }

    @Test
    void devuelveErroresJsonParaDatosInvalidosDuplicadosYCredencialesIncorrectas() throws Exception {
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(credenciales("unicode", "é".repeat(37))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        usuarios.save(new Usuario("ocupado", encoder.encode(PASSWORD), Rol.PARTICIPANTE));
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(credenciales("ocupado", PASSWORD)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(credenciales("ocupado", "password-incorrecta")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void admiteElPreflightDeAngularSinTokenYRechazaOtrosOrigenes() throws Exception {
        mvc.perform(options("/api/v1/eventos")
                        .header(HttpHeaders.ORIGIN, "http://localhost:4200")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization, Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:4200"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, containsString("Authorization")))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, containsString("Content-Type")));
        mvc.perform(options("/api/v1/eventos")
                        .header(HttpHeaders.ORIGIN, "http://localhost:4201")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    private String login(String username) throws Exception {
        var resultado = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(credenciales(username, PASSWORD)))
                .andExpect(sigueContrato("/auth/login", "post", 200))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andReturn();
        return json.readTree(resultado.getResponse().getContentAsString()).path("token").asText();
    }

    private String credenciales(String username, String password) {
        return json.writeValueAsString(Map.of("username", username, "password", password));
    }

    private ResultMatcher sigueContrato(String ruta, String metodo, int estado) throws IOException {
        JsonNode contrato;
        try (var yaml = getClass().getResourceAsStream("/static/api-docs/gestioneventos-v1.yaml")) {
            assertThat(yaml).as("contrato OpenAPI versionado").isNotNull();
            Object documento = new Yaml(new SafeConstructor(new LoaderOptions())).load(yaml);
            contrato = json.valueToTree(documento);
        }
        JsonNode operacion = contrato.required("paths").required(ruta).required(metodo);
        JsonNode seguridad = operacion.has("security") ? operacion.required("security") : contrato.required("security");
        if (ruta.equals("/auth/login") || ruta.equals("/auth/register")) {
            assertThat(seguridad.size()).isZero();
        } else {
            assertThat(seguridad.required(0).has("bearerAuth")).isTrue();
        }
        JsonNode respuesta = resolver(contrato, operacion.required("responses").required(Integer.toString(estado)));
        return resultado -> {
            status().is(estado).match(resultado);
            for (var cabecera : respuesta.path("headers").properties()) {
                String valor = cabecera.getValue().required("schema").required("const").asString();
                header().string(cabecera.getKey(), valor).match(resultado);
            }
            if (!respuesta.has("content")) {
                content().string("").match(resultado);
                return;
            }
            content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON).match(resultado);
            JsonNode esquema = resolver(contrato, respuesta.required("content").required("application/json").required("schema"));
            JsonNode cuerpo = json.readTree(resultado.getResponse().getContentAsString());
            for (JsonNode requerido : esquema.required("required")) {
                assertThat(cuerpo.has(requerido.asString())).as("campo requerido %s", requerido.asString()).isTrue();
            }
            if (esquema.path("additionalProperties").isBoolean() && !esquema.path("additionalProperties").asBoolean()) {
                assertThat(cuerpo.propertyNames()).allMatch(esquema.required("properties")::has);
            }
            if (estado >= 400) {
                assertThat(cuerpo.required("status").asInt()).isEqualTo(estado);
            }
        };
    }

    private JsonNode resolver(JsonNode contrato, JsonNode nodo) {
        return nodo.has("$ref") ? contrato.requiredAt(nodo.required("$ref").asString().substring(1)) : nodo;
    }
}
