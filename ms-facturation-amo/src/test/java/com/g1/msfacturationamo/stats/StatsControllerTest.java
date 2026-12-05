package com.g1.msfacturationamo.stats;

import com.g1.msfacturationamo.config.SecurityConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.ResultSet;
import java.util.List;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(StatsController.class)
@Import({SecurityConfig.class, AmoStatsService.class})
class StatsControllerTest {

    private static final String PATH = "/api/v1/amo/stats";

    @Autowired private MockMvc mvc;
    @MockitoBean private JwtDecoder decoder;
    @MockitoBean private JdbcTemplate jdbc;

    @BeforeEach
    void tokens() {
        when(decoder.decode("invalid")).thenThrow(new BadJwtException("invalid"));
        when(decoder.decode("patient")).thenReturn(token("patient").claim("roles", List.of("PATIENT")).build());
        when(decoder.decode("scope")).thenReturn(token("scope").claim("scope", "openid stats.read").build());
        when(decoder.decode("prefixedScope")).thenReturn(token("prefixedScope")
                .claim("scp", List.of("SCOPE_stats.read")).build());
        when(decoder.decode("admin")).thenReturn(token("admin").claim("roles", List.of("SUPER_ADMIN")).build());
        when(decoder.decode("supervision")).thenReturn(token("supervision")
                .claim("roles", List.of("ROLE_SUPERVISION")).build());
    }

    @Test
    void requiresValidBearerAndPermission() throws Exception {
        mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
        mvc.perform(get(PATH).header("Authorization", "Bearer invalid")).andExpect(status().isUnauthorized());
        mvc.perform(get(PATH).header("Authorization", "Bearer patient")
                .header("X-Actor-Role", "SUPER_ADMIN")).andExpect(status().isForbidden());
        verifyNoInteractions(jdbc);
    }

    @ParameterizedTest
    @ValueSource(strings = {"scope", "prefixedScope", "admin", "supervision"})
    void servesTheCatalogueForAuthorizedTokens(String token) throws Exception {
        ResultSet empty = mock(ResultSet.class);
        when(jdbc.query(anyString(), any(ResultSetExtractor.class))).thenAnswer(call ->
                call.<ResultSetExtractor<?>>getArgument(1).extractData(empty));
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class))).thenReturn(List.of());
        when(jdbc.query(anyString(), any(ResultSetExtractor.class), any(Object[].class))).thenAnswer(call ->
                call.<ResultSetExtractor<?>>getArgument(1).extractData(empty));
        when(jdbc.queryForObject(anyString(), eq(Long.class))).thenReturn(0L);

        mvc.perform(get(PATH).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("amo"))
                .andExpect(jsonPath("$.genere_le", endsWith("Z")))
                .andExpect(jsonPath("$.elements.length()").value(7))
                .andExpect(jsonPath("$.elements[0].libelle").isString())
                .andExpect(jsonPath("$.elements[0].affichage").isString())
                .andExpect(jsonPath("$.elements[0].donnees.categories[4].categorie").value("REJECTED"))
                .andExpect(jsonPath("$.elements[1].donnees.points.length()").value(7))
                .andExpect(jsonPath("$.elements[1].donnees.points[0].pharmacie").value(0))
                .andExpect(jsonPath("$.elements[2].donnees.unite").value("MAD"))
                .andExpect(jsonPath("$.elements[3].donnees.effectif").value(0))
                .andExpect(jsonPath("$.elements[4].donnees.categories[0].categorie").value("PAID"))
                .andExpect(jsonPath("$.elements[5].donnees.valeur").value(nullValue()))
                .andExpect(jsonPath("$.elements[5].donnees.effectif").value(0))
                .andExpect(jsonPath("$.elements[6].code").value("evenements_fse_a_publier"));
    }

    private static Jwt.Builder token(String value) {
        return Jwt.withTokenValue(value).header("alg", "RS256").subject("supervision-test");
    }
}
