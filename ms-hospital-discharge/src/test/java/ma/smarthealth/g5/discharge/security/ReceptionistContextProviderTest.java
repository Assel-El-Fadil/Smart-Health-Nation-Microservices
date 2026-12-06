package ma.smarthealth.g5.discharge.security;

import ma.smarthealth.g5.discharge.exception.ApiException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import static org.assertj.core.api.Assertions.*;

class ReceptionistContextProviderTest {
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }
    @Test void forgedHeadersWithoutAuthenticatedPrincipalAreRejected() {
        var request = new MockHttpServletRequest();
        request.addHeader("X-User-Uid", "forged"); request.addHeader("X-User-Roles", "RECEPTIONNISTE");
        request.addHeader("X-Active-Hospital", "HOSP-001");
        assertThatThrownBy(() -> new ReceptionistContextProvider().resolve(request))
                .isInstanceOf(ApiException.class).satisfies(error -> assertThat(((ApiException) error).getStatus().value()).isEqualTo(401));
    }
}
