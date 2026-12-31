package com.dlocal.pm.infrastructure.adapter.in.rest;

import com.dlocal.pm.application.port.in.CreateSaleUseCase;
import com.dlocal.pm.application.port.in.GetBalanceUseCase;
import com.dlocal.pm.application.port.in.GetTransactionStatusUseCase;
import com.dlocal.pm.domain.exception.MerchantNotFoundException;
import com.dlocal.pm.domain.exception.TransactionNotFoundException;
import com.dlocal.pm.domain.model.BalanceSummary;
import com.dlocal.pm.domain.model.DateRange;
import com.dlocal.pm.domain.model.ExternalTransactionId;
import com.dlocal.pm.domain.model.MerchantId;
import com.dlocal.pm.domain.model.Money;
import com.dlocal.pm.domain.model.Transaction;
import com.dlocal.pm.domain.model.TransactionId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class TransactionControllerTest {

    @Mock
    private CreateSaleUseCase createSaleUseCase;
    @Mock
    private GetTransactionStatusUseCase getStatusUseCase;
    @Mock
    private GetBalanceUseCase getBalanceUseCase;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        TransactionController controller = new TransactionController(
                createSaleUseCase, getStatusUseCase, getBalanceUseCase);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    @Test
    void postSaleReturnsGeneratedId() throws Exception {
        UUID uuid = UUID.fromString("01950000-0000-7000-8000-000000000001");
        when(createSaleUseCase.createSale(any())).thenReturn(TransactionId.of(uuid));

        mockMvc.perform(post("/sale")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currency\":\"EUR\",\"amount\":100.50,\"transaction_id\":\"tx-1\",\"merchant_id\":\"merchant-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(uuid.toString()));
    }

    @Test
    void postSaleReturns422WhenMerchantMissing() throws Exception {
        when(createSaleUseCase.createSale(any())).thenThrow(new MerchantNotFoundException("unknown"));

        mockMvc.perform(post("/sale")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currency\":\"USD\",\"amount\":10,\"transaction_id\":\"tx-1\",\"merchant_id\":\"unknown\"}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void getStatusReturnsTransactionPayload() throws Exception {
        TransactionId id = TransactionId.of(UUID.fromString("01950000-0000-7000-8000-000000000001"));
        Transaction tx = Transaction.createPending(
                id, MerchantId.of("merchant-1"), ExternalTransactionId.of("tx-1"),
                Money.ofPositive(new BigDecimal("110.55")), Instant.parse("2026-12-31T05:00:00Z"));
        when(getStatusUseCase.getById(id.toString())).thenReturn(tx);

        mockMvc.perform(get("/status/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.transaction_id").value("tx-1"))
                .andExpect(jsonPath("$.merchant_id").value("merchant-1"))
                .andExpect(jsonPath("$.amount_usd").value(110.55))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void getStatusReturns404WhenMissing() throws Exception {
        when(getStatusUseCase.getById("missing")).thenThrow(new TransactionNotFoundException("missing"));

        mockMvc.perform(get("/status/missing"))
                .andExpect(status().isNotFound());
    }

    @Test
    void getBalanceReturnsTotals() throws Exception {
        when(getBalanceUseCase.getBalance(eq("merchant-1"), any(DateRange.class)))
                .thenReturn(new BalanceSummary(new BigDecimal("100.00"), new BigDecimal("20.00"), new BigDecimal("5.00")));

        mockMvc.perform(get("/balance")
                        .param("merchant_id", "merchant-1")
                        .param("from", "2026-01-01")
                        .param("to", "2026-12-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total_paid").value(100.00))
                .andExpect(jsonPath("$.total_pending").value(20.00))
                .andExpect(jsonPath("$.total_rejected").value(5.00));
    }

    @Test
    void getBalanceReturns400ForInvalidDateRange() throws Exception {
        mockMvc.perform(get("/balance")
                        .param("merchant_id", "merchant-1")
                        .param("from", "2026-12-31")
                        .param("to", "2026-01-01"))
                .andExpect(status().isBadRequest());
    }
}
