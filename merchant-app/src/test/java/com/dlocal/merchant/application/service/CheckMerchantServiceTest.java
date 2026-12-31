package com.dlocal.merchant.application.service;

import com.dlocal.merchant.domain.exception.InvalidMerchantIdException;
import com.dlocal.merchant.domain.model.MerchantId;
import com.dlocal.merchant.domain.port.out.MerchantRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckMerchantServiceTest {

    @Mock
    private MerchantRepository merchantRepository;

    @InjectMocks
    private CheckMerchantService service;

    @Test
    void returnsTrueWhenMerchantExists() {
        when(merchantRepository.existsById(MerchantId.of("merchant-1"))).thenReturn(true);
        assertTrue(service.exists("merchant-1"));
        verify(merchantRepository).existsById(MerchantId.of("merchant-1"));
    }

    @Test
    void returnsFalseWhenMerchantDoesNotExist() {
        when(merchantRepository.existsById(MerchantId.of("unknown"))).thenReturn(false);
        assertFalse(service.exists("unknown"));
    }

    @Test
    void rejectsBlankMerchantId() {
        assertThrows(InvalidMerchantIdException.class, () -> service.exists("   "));
        verifyNoInteractions(merchantRepository);
    }
}
