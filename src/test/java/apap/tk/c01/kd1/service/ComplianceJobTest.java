package apap.tk.c01.kd1.service;

import apap.tk.c01.kd1.model.PemeriksaanKepatuhan;
import apap.tk.c01.kd1.scheduler.ComplianceJob;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ComplianceJobTest {

    @Mock
    private KepatuhanService kepatuhanService;

    @InjectMocks
    private ComplianceJob complianceJob;

    @Test
    @DisplayName("runAutomaticComplianceCheck: Memanggil executeComplianceJob")
    void testRunAutomaticComplianceCheck() {
        PemeriksaanKepatuhan pkp = PemeriksaanKepatuhan.builder()
                .id("PKP0001")
                .jumlahDiperiksa(5)
                .jumlahDinonaktifkan(1)
                .build();
        when(kepatuhanService.executeComplianceJob()).thenReturn(pkp);

        complianceJob.runAutomaticComplianceCheck();
        verify(kepatuhanService, times(1)).executeComplianceJob();
    }

    @Test
    @DisplayName("runAutomaticComplianceCheck: Menangani exception dengan aman")
    void testRunAutomaticComplianceCheck_ExceptionHandled() {
        when(kepatuhanService.executeComplianceJob()).thenThrow(new RuntimeException("DB down"));

        assertDoesNotThrow(() -> complianceJob.runAutomaticComplianceCheck());
        verify(kepatuhanService, times(1)).executeComplianceJob();
    }
}
