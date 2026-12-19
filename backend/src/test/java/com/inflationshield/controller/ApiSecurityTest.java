package com.inflationshield.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiSecurityTest {

    @Autowired
    private MockMvc mvc;

    private MockHttpSession login(String username) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"demo1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username))
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    @Test
    void unauthenticatedRequestsGet401Json() throws Exception {
        mvc.perform(get("/api/portfolio"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Please log in"));
    }

    @Test
    void badPasswordIsRejected() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"investor\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid username or password"));
    }

    @Test
    void investorGetsPortfolioWithMoneyAsStrings() throws Exception {
        MockHttpSession session = login("investor");
        mvc.perform(get("/api/portfolio").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalValue").isString())
                .andExpect(jsonPath("$.targetAllocation.fdPercent").value("20.00"))
                .andExpect(jsonPath("$.inflationPercent").value("8.00"));
        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(jsonPath("$.role").value("INVESTOR"));
    }

    @Test
    void rolesAreEnforcedPerEndpoint() throws Exception {
        MockHttpSession investor = login("investor");
        mvc.perform(get("/api/admin/accounts").session(investor)).andExpect(status().isForbidden());
        mvc.perform(get("/api/advisor/clients").session(investor)).andExpect(status().isForbidden());

        MockHttpSession broker = login("broker");
        mvc.perform(get("/api/portfolio").session(broker)).andExpect(status().isForbidden());
        mvc.perform(get("/api/work-requests/inbox").session(broker)).andExpect(status().isOk());

        MockHttpSession admin = login("sysadmin");
        mvc.perform(get("/api/admin/accounts").session(admin)).andExpect(status().isOk());
    }

    @Test
    void validationErrorsComeBackAsFieldMessages() throws Exception {
        MockHttpSession investor = login("investor");
        mvc.perform(post("/api/goals").session(investor).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"targetAmount\":\"5\",\"targetDate\":\"2001-01-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.targetAmount").exists())
                .andExpect(jsonPath("$.fieldErrors.targetDate").exists());
        mvc.perform(get("/api/projections?years=0").session(investor))
                .andExpect(status().isBadRequest());
    }

    @Test
    void logoutEndsTheSession() throws Exception {
        MockHttpSession session = login("advisor");
        mvc.perform(post("/api/auth/logout").session(session)).andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isUnauthorized());
    }
}
