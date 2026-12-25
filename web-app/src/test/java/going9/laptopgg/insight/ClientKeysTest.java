package going9.laptopgg.insight;

import going9.laptopgg.web.ClientKeys;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class ClientKeysTest {
    @Test
    void returnsStablePseudonymPerAddressWithoutExposingTheAddress() {
        MockHttpServletRequest first = new MockHttpServletRequest();
        first.setRemoteAddr("203.0.113.10");
        MockHttpServletRequest same = new MockHttpServletRequest();
        same.setRemoteAddr("203.0.113.10");
        MockHttpServletRequest other = new MockHttpServletRequest();
        other.setRemoteAddr("203.0.113.11");

        String key = ClientKeys.of(first);

        assertThat(key).matches("[0-9a-f]{64}");
        assertThat(key).doesNotContain("203.0.113.10");
        assertThat(ClientKeys.of(same)).isEqualTo(key);
        assertThat(ClientKeys.of(other)).isNotEqualTo(key);
        assertThat(ClientKeys.of(null)).isNotBlank();
    }
}
