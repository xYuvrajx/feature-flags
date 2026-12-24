package com.featureflags.server.flag;

import com.featureflags.server.common.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FlagControllerTest {

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new FlagController(mock(FlagService.class)))
            .setControllerAdvice(new GlobalExceptionHandler())
            .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
            .build();

    @Test
    void listInsideValuesRefused() throws Exception {
        saveRules("""
                [{"attribute": "country", "operator": "IN", "values": [["IN", "US"]], "percent": 20}]""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors['rules[0].values[0]']").value("must be text, not blank or a list"));
    }

    @Test
    void listInsideUsersRefused() throws Exception {
        saveRules("""
                [{"percent": 50}, {"users": ["7", ["42", "99"]], "percent": 5}]""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors['rules[1].users[1]']").value("must be text, not blank or a list"));
    }

    private ResultActions saveRules(String rules) throws Exception {
        return mvc.perform(put("/api/projects/1/flags/2/environments/PROD/rules")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rules\": " + rules + "}"));
    }
}
