package com.dlocal.merchant.infrastructure.adapter.in.rest;

import com.dlocal.merchant.application.port.in.CheckMerchantUseCase;
import com.dlocal.merchant.domain.exception.InvalidMerchantIdException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class MerchantControllerTest {

    @Mock
    private CheckMerchantUseCase checkMerchantUseCase;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new MerchantController(checkMerchantUseCase))
                .setControllerAdvice(new MerchantExceptionHandler())
                .build();
    }

    @Test
    void returnsOkWhenMerchantExists() throws Exception {
        when(checkMerchantUseCase.exists("merchant-1")).thenReturn(true);

        mockMvc.perform(get("/check/merchant-1"))
                .andExpect(status().isOk());
    }

    @Test
    void returnsNotFoundWhenMerchantMissing() throws Exception {
        when(checkMerchantUseCase.exists("missing")).thenReturn(false);

        mockMvc.perform(get("/check/missing"))
                .andExpect(status().isNotFound());
    }

    @Test
    void returnsBadRequestWhenMerchantIdInvalid() throws Exception {
        when(checkMerchantUseCase.exists("bad-id"))
                .thenThrow(new InvalidMerchantIdException("invalid merchant_id"));

        mockMvc.perform(get("/check/bad-id"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid merchant_id"));
    }
}
