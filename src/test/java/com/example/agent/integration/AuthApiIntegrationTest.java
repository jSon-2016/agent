package com.example.agent.integration;



import com.fasterxml.jackson.databind.JsonNode;

import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Tag;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.http.MediaType;

import org.springframework.test.web.servlet.MockMvc;

import org.springframework.test.web.servlet.MvcResult;



import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;



/**

 * 企业级双 Token 集成测试（Testcontainers MySQL + 内存 Refresh 仓库）。

 */

@Tag("integration")

class AuthApiIntegrationTest extends AbstractMySqlIntegrationTest {



    @Autowired

    private MockMvc mockMvc;



    @Autowired

    private ObjectMapper objectMapper;



    @Test

    void login_validCredentials_returnsAccessAndSetsRefreshCookie() throws Exception {

        mockMvc.perform(post("/api/auth/login")

                        .contentType(MediaType.APPLICATION_JSON)

                        .content("""

                                {"userId":"vip01","password":"123456","deviceId":"test-device"}

                                """))

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.accessToken").isNotEmpty())

                .andExpect(jsonPath("$.refreshTokenInCookie").value(true))

                .andExpect(jsonPath("$.expiresInSeconds").value(900))

                .andExpect(jsonPath("$.userId").value("vip01"))

                .andExpect(jsonPath("$.role").value("VIP"))

                .andExpect(cookie().exists("refresh_token"));

    }



    @Test

    void login_wrongPassword_returnsUnauthorized() throws Exception {

        mockMvc.perform(post("/api/auth/login")

                        .contentType(MediaType.APPLICATION_JSON)

                        .content("""

                                {"userId":"vip01","password":"wrong"}

                                """))

                .andExpect(status().isUnauthorized());

    }



    @Test

    void refresh_withCookie_returnsNewAccessToken() throws Exception {

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")

                        .contentType(MediaType.APPLICATION_JSON)

                        .content("""

                                {"userId":"vip01","password":"123456"}

                                """))

                .andExpect(status().isOk())

                .andReturn();



        Cookie refreshCookie = loginResult.getResponse().getCookie("refresh_token");



        mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie))

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.accessToken").isNotEmpty())

                .andExpect(jsonPath("$.refreshTokenInCookie").value(true))

                .andExpect(cookie().exists("refresh_token"));

    }



    @Test

    void me_withBearerToken_returnsUser() throws Exception {

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")

                        .contentType(MediaType.APPLICATION_JSON)

                        .content("""

                                {"userId":"vip01","password":"123456"}

                                """))

                .andExpect(status().isOk())

                .andReturn();



        JsonNode json = objectMapper.readTree(loginResult.getResponse().getContentAsString());

        String token = json.get("accessToken").asText();



        mockMvc.perform(get("/api/auth/me")

                        .header("Authorization", "Bearer " + token))

                .andExpect(status().isOk())

                .andExpect(jsonPath("$.userId").value("vip01"))

                .andExpect(jsonPath("$.role").value("VIP"));

    }

}

