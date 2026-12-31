package com.dlocal.pm.infrastructure.adapter.in.rest;

import com.dlocal.pm.application.port.in.CreateSaleUseCase;
import com.dlocal.pm.application.port.in.CreateSaleUseCase.CreateSaleCommand;
import com.dlocal.pm.application.port.in.GetBalanceUseCase;
import com.dlocal.pm.application.port.in.GetTransactionStatusUseCase;
import com.dlocal.pm.domain.model.BalanceSummary;
import com.dlocal.pm.domain.model.DateRange;
import com.dlocal.pm.domain.model.Transaction;
import com.dlocal.pm.domain.model.TransactionId;
import com.dlocal.pm.infrastructure.adapter.in.rest.dto.BalanceResponse;
import com.dlocal.pm.infrastructure.adapter.in.rest.dto.SaleRequest;
import com.dlocal.pm.infrastructure.adapter.in.rest.dto.SaleResponse;
import com.dlocal.pm.infrastructure.adapter.in.rest.dto.StatusResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

@RestController
public class TransactionController {
    private final CreateSaleUseCase createSaleUseCase;
    private final GetTransactionStatusUseCase getStatusUseCase;
    private final GetBalanceUseCase getBalanceUseCase;

    public TransactionController(CreateSaleUseCase createSaleUseCase,
                                 GetTransactionStatusUseCase getStatusUseCase,
                                 GetBalanceUseCase getBalanceUseCase) {
        this.createSaleUseCase = Objects.requireNonNull(createSaleUseCase);
        this.getStatusUseCase = Objects.requireNonNull(getStatusUseCase);
        this.getBalanceUseCase = Objects.requireNonNull(getBalanceUseCase);
    }

    @PostMapping("/sale")
    public SaleResponse sale(@RequestBody SaleRequest request) {
        TransactionId id = createSaleUseCase.createSale(new CreateSaleCommand(
                request.getCurrency(),
                request.getAmount(),
                request.getTransactionId(),
                request.getMerchantId()
        ));
        return new SaleResponse(id.toString());
    }

    @GetMapping("/status/{id}")
    public StatusResponse status(@PathVariable("id") String id) {
        Transaction tx = getStatusUseCase.getById(id);
        return new StatusResponse(
                tx.getId().toString(),
                tx.getCreatedAt().toString(),
                tx.getExternalTransactionId().value(),
                tx.getMerchantId().value(),
                tx.getAmountUsd().amount(),
                tx.getStatus().name()
        );
    }

    @GetMapping("/balance")
    public BalanceResponse balance(@RequestParam("merchant_id") String merchantId,
                                   @RequestParam("from") String from,
                                   @RequestParam("to") String to) {
        DateRange range = DateRangeParser.parse(from, to);
        BalanceSummary summary = getBalanceUseCase.getBalance(merchantId, range);
        return new BalanceResponse(
                summary.getTotalPaid(),
                summary.getTotalPending(),
                summary.getTotalRejected()
        );
    }
}
